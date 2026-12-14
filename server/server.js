/* ============================================================
   DocMind Kyvora — Zero-Knowledge Relay (RAM-ONLY)
   ------------------------------------------------------------
   • Hicbir veri diske yazilmaz. Sadece process RAM'i.
   • Sunucu mesaj icerigini GOREMEZ (AES-256-GCM, anahtar istemcide).
   • Sunucu 24 karakterlik oda kodunu GORMEZ; sadece koddan
     turetilmis SHA-256 "oda kimligi"ni (roomId) gorur.
   • Kullanici adlari da sifreli gelir (sealed name).
   ============================================================ */

'use strict';

const http = require('http');
const crypto = require('crypto');
const { WebSocketServer } = require('ws');

const PORT = Number(process.env.PORT || 8787);
const HOST   = process.env.HOST || '0.0.0.0';

const CFG = {
  ROOM_IDLE_TTL_MS: 60_000,     // tum uyeler cikti -> oda 60 sn sonra RAM'den silinir
  HOST_SILENCE_MS: 60_000,      // host 60 sn sessizse hostluk devredilir
  HOST_CHECK_MS: 5_000,
  PRESENCE_GRACE_MS: 20_000,    // baglantisi kopan uye 20 sn icinde donebilir
  MAX_PAYLOAD: 6 * 1024 * 1024, // WebSocket mesaj limiti (fotograf icin)
  MAX_ROOMS: 5_000,
  MAX_MEMBERS: 64,
  MAX_NAME_BYTES: 2_048,        // sifreli isim zarfı ust siniri
  MAX_CONNS: 2_000,             // es zamanli toplam baglanti
  MAX_CONNS_PER_IP: 120,
  RATE_BURST: 80,               // baglanti basina mesaj jetonu
  RATE_REFILL_MS: 150,          // jeton yenilenme suresi (~6,6 mesaj/sn)
  RATE_MAX_DROPS: 300,          // bu kadar art arda dusurme -> baglanti kapatilir
  CREATE_BURST: 20,             // sunucu genelinde oda acma jetonu
  CREATE_REFILL_MS: 2_000,
  KNOCK_MIN_MS: 800,            // onay bekleyen uyenin host'a istek tekrari araligi
};

/** roomId -> Room  (TAMAMEN RAM'DE) */
const rooms = new Map();

/* ------------------------- yardimcilar ------------------------- */

const rid = () => crypto.randomBytes(16).toString('base64url');
const now = () => Date.now();

function makeRoom(roomId) {
  return {
    id: roomId,
    createdAt: now(),
    seq: 0,                 // uye katilim sayaci / host siralama
    msgSeq: 0,
    hostId: null,           // aktif host (memberId)
    hostReason: 'creator',
    hostSince: now(),
    lastHostActivity: now(),
    members: new Map(),     // memberId -> member (onaylanmis uyeler)
    pending: new Map(),     // memberId -> member (host onayini bekleyenler)
    approve: false,         // host onayli katilim istiyor mu?
    closed: false,
    emptySince: null,
  };
}

function memberIdx(room) {
  return [...room.members.values()].sort((a, b) => a.joinSeq - b.joinSeq);
}

function publicMembers(room) {
  return memberIdx(room).map((m) => ({
    id: m.id,
    name: m.sealedName,          // sifreli, sunucu okuyamaz
    joinSeq: m.joinSeq,
    connected: !!m.ws && m.ws.readyState === 1,
    isHost: m.id === room.hostId,
    since: m.joinedAt,
  }));
}

function roster(room) {
  return {
    t: 'members',
    members: publicMembers(room),
    hostId: room.hostId,
    hostReason: room.hostReason,
    hostSince: room.hostSince,
    ts: now(),
  };
}

function send(ws, obj) {
  if (ws && ws.readyState === 1) {
    try { ws.send(JSON.stringify(obj)); } catch (_) {}
  }
}

function broadcast(room, obj, exceptWs) {
  const raw = JSON.stringify(obj);
  for (const m of room.members.values()) {
    if (m.ws && m.ws !== exceptWs && m.ws.readyState === 1) {
      try { m.ws.send(raw); } catch (_) {}
    }
  }
}

function pushRoster(room) {
  broadcast(room, roster(room));
}

/** token bucket (anahtar basina) — spam / suistimal sinirlama */
function take(bucket, cap, refillMs) {
  const t = now();
  bucket.n = Math.min(cap, bucket.n + (t - bucket.t) / refillMs);
  bucket.t = t;
  if (bucket.n < 1) return false;
  bucket.n -= 1;
  return true;
}
const createBucket = { t: now(), n: CFG.CREATE_BURST };

/** gecerli ve makul boyutta sifreli isim zarfı */
function validName(name) {
  if (!name || typeof name !== 'object') return false;
  if (typeof name.iv !== 'string' || typeof name.ct !== 'string') return false;
  return name.iv.length + name.ct.length <= CFG.MAX_NAME_BYTES;
}
function normDev(dev) {
  return (typeof dev === 'string' && dev.length > 0 && dev.length <= 64) ? dev : null;
}
function validMid(mid) {
  return typeof mid === 'string' && mid.length > 0 && mid.length <= 128;
}
function validPayload(p) {
  return !!p && typeof p === 'object'
    && typeof p.iv === 'string' && p.iv.length > 0 && p.iv.length <= 64
    && typeof p.ct === 'string' && p.ct.length > 0 && p.ct.length <= CFG.MAX_PAYLOAD;
}
const CALL_KINDS = new Set(['offer-req', 'accept', 'deny', 'busy', 'offer', 'answer', 'ice', 'bye']);
function validCall(m, room) {
  if (!CALL_KINDS.has(m.kind)) return false;
  if (m.to !== undefined && m.to !== null) {
    if (typeof m.to !== 'string' || !room.members.has(m.to)) return false;
  }
  if (m.sdp !== undefined && m.sdp !== null) {
    if (!m.sdp || typeof m.sdp !== 'object') return false;
    if ((m.sdp.type !== 'offer' && m.sdp.type !== 'answer')
        || typeof m.sdp.sdp !== 'string' || m.sdp.sdp.length > 524_288) return false;
  }
  if (m.cand !== undefined && m.cand !== null) {
    if (!m.cand || typeof m.cand !== 'object'
        || typeof m.cand.candidate !== 'string' || m.cand.candidate.length > 8_192) return false;
  }
  return true;
}
function touchHost(room, member) {
  if (room && member && member.id === room.hostId) room.lastHostActivity = now();
}

/** odadaki (veya onay bekleyen) uyeler arasinda ayni cihaz etiketi */
function findByDev(room, dev, exceptId) {
  if (!dev) return null;
  let hostHit = null;
  for (const x of room.members.values()) {
    if (!x.dev || x.dev !== dev || x.id === exceptId) continue;
    if (x.id === room.hostId) { hostHit = x; continue; }   // cihaz host: misafir oturumuna izin
    return x;                                              // onceki misafir oturumu: devralinir
  }
  for (const x of room.pending.values()) if (x.dev && x.dev === dev && x.id !== exceptId) return x;
  return hostHit;
}

/** uyeyi odadan tamamen cikar (kicked bildirimi + soket kapatma) */
function evict(room, member, dup) {
  room.members.delete(member.id);
  room.pending.delete(member.id);
  if (member.graceTimer) { clearTimeout(member.graceTimer); member.graceTimer = null; }
  const w = member.ws;
  member.ws = null;
  if (w) {
    if (w.meta && w.meta.memberId === member.id) w.meta = null;
    try { if (w.readyState === 1) w.send(JSON.stringify({ t: 'kicked', by: room.hostId, dup: dup ? 1 : 0, ts: now() })); } catch (_) {}
    try { w.close(4001, 'kicked'); } catch (_) {}
  }
  if (room.hostId === member.id) { room.hostId = null; electHost(room, 'disconnect'); }
  broadcast(room, { t: 'sys', kind: 'left', memberId: member.id, ts: now() });
}

/* --------------------- host devir mantigi --------------------- */

/**
 * Aktif host'u belirler.
 * Kural: baglantisi acik uyeler katilim sirasina (joinSeq) gore siralanir.
 *  -> oda acan (creator) en dusuk joinSeq'e sahiptir, ilk host odur.
 *  -> host cikarsa / sessiz kalirsa siradaki (2., 3., ...) gecici host olur.
 */
function electHost(room, reason) {
  const candidates = memberIdx(room).filter((m) => m.ws && m.ws.readyState === 1);
  if (!candidates.length) { room.hostId = null; return; }
  const next = candidates[0].id;
  if (next !== room.hostId) {
    room.hostId = next;
    room.hostReason = reason;
    room.hostSince = now();
    room.lastHostActivity = now();
    pushRoster(room);
    broadcast(room, {
      t: 'host',
      hostId: room.hostId,
      reason,
      msg:
        reason === 'creator'   ? 'Oda acildi, host oda sahibi.'
      : reason === 'timeout'   ? 'Host 1 dakika yanit vermedi, hostluk devredildi.'
      : reason === 'disconnect'? 'Host ayrildi, hostluk siradaki uyeye gecti.'
      : 'Hostluk devredildi.',
      ts: now(),
    });
    /* onay bekleyenler varsa yeni host'a yeniden bildir */
    for (const p of room.pending.values()) notifyHostKnock(room, p);
  }
}

function ensureHost(room, reason = 'disconnect') {
  const host = room.hostId ? room.members.get(room.hostId) : null;
  const hostAlive = host && host.ws && host.ws.readyState === 1;
  if (!hostAlive) electHost(room, reason);
}

/** Host 60 sn boyunca hicbir etkinlik gondermezse hostluk devredilir. */
setInterval(() => {
  const t = now();
  for (const room of rooms.values()) {
    if (!room.hostId) { ensureHost(room, 'disconnect'); continue; }
    const host = room.members.get(room.hostId);
    if (!host || !host.ws || host.ws.readyState !== 1) { ensureHost(room); continue; }
    if (t - room.lastHostActivity > CFG.HOST_SILENCE_MS) {
      // sessiz host'u sira sonuna at, hostluk siradakine gecsin
      host.joinSeq = ++room.seq;
      electHost(room, 'timeout');
    }
    // bos oda temizligi
    const anyOnline = [...room.members.values()].some((m) => m.ws && m.ws.readyState === 1);
    if (!anyOnline) {
      room.emptySince = room.emptySince || t;
      if (t - room.emptySince > CFG.ROOM_IDLE_TTL_MS) {
        rooms.delete(room.id);
        console.log(`[RAM] oda silindi (bos)  kalan oda: ${rooms.size}`);
      }
    } else {
      room.emptySince = null;
    }
  }
}, CFG.HOST_CHECK_MS).unref?.();

/* --------------------------- HTTP --------------------------- */

const server = http.createServer((req, res) => {
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Cache-Control', 'no-store');
  if (req.url === '/health' || req.url === '/') {
    const body = JSON.stringify({
      ok: true,
      name: 'DocMind Kyvora Relay',
      mode: 'RAM-ONLY',
      e2ee: 'AES-256-GCM (anahtar sunucuda yok)',
      rooms: rooms.size,
      uptime: Math.round(process.uptime()),
      ts: now(),
    });
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
    return res.end(body);
  }
  res.writeHead(404, { 'Content-Type': 'application/json' });
  res.end('{"ok":false,"error":"not_found"}');
});

/* ------------------------- WebSocket ------------------------- */

const wss = new WebSocketServer({ server, maxPayload: CFG.MAX_PAYLOAD });
const conns = { total: 0, byIp: new Map() };

function clientIp(req) {
  let ip = (req && req.socket && req.socket.remoteAddress) || '?';
  /* yalnizca guvenilir ters vekil arkasinda (Caddy/nginx) gercek IP'ye bak */
  if (process.env.TRUST_PROXY === '1' && req && req.headers && req.headers['x-forwarded-for']) {
    const first = String(req.headers['x-forwarded-for']).split(',')[0].trim();
    if (first) ip = first;
  }
  return ip;
}

function isLoopback(ip) {
  return ip === '127.0.0.1' || ip === '::1' || ip === '::ffff:127.0.0.1';
}

wss.on('connection', (ws, req) => {
  const ip = clientIp(req);
  const perIp = conns.byIp.get(ip) || 0;
  /* IP basina sinir; yerel vekil (Caddy/nginx) arkasinda IP'ye bakilmaz —
     yoksa tum baglantilar 127.0.0.1 sayilip sunucu 60 baglantiyla sinirlanirdi. */
  const ipLimited = process.env.TRUST_PROXY === '1' || !isLoopback(ip);
  if (conns.total >= CFG.MAX_CONNS || (ipLimited && perIp >= CFG.MAX_CONNS_PER_IP)) {
    try { ws.close(1013, 'busy'); } catch (_) {}
    return;
  }
  conns.total += 1;
  conns.byIp.set(ip, perIp + 1);

  ws.isAlive = true;
  ws.meta = null; // { roomId, memberId }
  ws._rl = { t: now(), n: CFG.RATE_BURST };
  ws._drops = 0;
  ws.on('pong', () => { ws.isAlive = true; });

  ws.on('message', (buf) => {
    /* baglanti basina hiz siniri: asiri mesajlar dusurulur */
    if (!take(ws._rl, CFG.RATE_BURST, CFG.RATE_REFILL_MS)) {
      if (++ws._drops > CFG.RATE_MAX_DROPS) { try { ws.close(1008, 'rate'); } catch (_) {} }
      return;
    }
    ws._drops = 0;
    let m;
    try { m = JSON.parse(buf.toString('utf8')); } catch { return; }
    if (!m || typeof m.t !== 'string') return;
    try { handle(ws, m); } catch (e) { console.error('handler', e.message); }
  });

  ws.on('close', () => {
    conns.total = Math.max(0, conns.total - 1);
    const left = (conns.byIp.get(ip) || 1) - 1;
    if (left <= 0) conns.byIp.delete(ip); else conns.byIp.set(ip, left);
    onGone(ws);
  });
  ws.on('error', () => {});
});

function handle(ws, m) {
  switch (m.t) {
    case 'create': return onCreate(ws, m);
    case 'join':   return onJoin(ws, m);
    case 'msg':    return onMsg(ws, m);
    case 'typing': return onTyping(ws, m);
    case 'call':   return onCall(ws, m);
    case 'knock':  return onKnock(ws, m);
    case 'knockres': return onKnockRes(ws, m);
    case 'settings': return onSettings(ws, m);
    case 'kick':   return onKick(ws, m);
    case 'del':    return onDel(ws, m);
    case 'act':    return onActivity(ws);
    case 'leave':  return onLeave(ws);
    case 'close':  return onClose(ws);
    case 'ping':   return send(ws, { t: 'pong', ts: now() });
    default:       return send(ws, { t: 'error', code: 'bad_type' });
  }
}

function validRoomId(id) {
  return typeof id === 'string' && /^[A-Za-z0-9_-]{16,64}$/.test(id);
}

function attach(ws, room, member) {
  // ayni uye baska bir cihazdan bagliysa eski baglantiyi dusur
  if (member.ws && member.ws !== ws) {
    const old = member.ws;
    old.meta = null;                 // eski soketin kapanisi yeni kaydi bozmasin
    try { old.close(); } catch (_) {}
  }
  member.ws = ws;
  member.disconnectedAt = null;
  if (member.graceTimer) { clearTimeout(member.graceTimer); member.graceTimer = null; }
  ws.meta = { roomId: room.id, memberId: member.id };
  room.emptySince = null;
}

/** odadaki ONAYLANMIS uye baglami (onay bekleyen veya odada olmayan -> null) */
function ctxMember(ws) {
  const room = ws.meta && rooms.get(ws.meta.roomId);
  if (!room) return null;
  const me = room.members.get(ws.meta.memberId);
  if (!me) return null;
  return { room, me };
}
function ctxRoom(ws) {
  return ws.meta ? rooms.get(ws.meta.roomId) : null;
}

function notifyHostKnock(room, member) {
  const host = room.hostId ? room.members.get(room.hostId) : null;
  if (!host || !host.ws || host.ws.readyState !== 1) return;
  member.lastKnock = now();
  send(host.ws, { t: 'knock', from: member.id, name: member.sealedName, ts: now() });
}

function onCreate(ws, m) {
  if (ws.meta) return send(ws, { t: 'error', code: 'already_in_room' });
  if (!validRoomId(m.room)) return send(ws, { t: 'error', code: 'bad_room' });
  if (!validName(m.name)) return send(ws, { t: 'error', code: 'bad_name' });
  if (rooms.size >= CFG.MAX_ROOMS) return send(ws, { t: 'error', code: 'busy' });

  let room = rooms.get(m.room);
  const occupied = room && [...room.members.values(), ...room.pending.values()]
    .some((x) => x.ws && x.ws.readyState === 1);
  if (occupied) {
    return send(ws, { t: 'error', code: 'exists', msg: 'Bu oda zaten acik.' });
  }
  /* Bos/eski oda yeniden aciliyorsa onceki grace timer ve roster'i ASLA devralma. */
  if (room) {
    for (const x of [...room.members.values(), ...room.pending.values()]) {
      if (x.graceTimer) clearTimeout(x.graceTimer);
    }
    rooms.delete(room.id);
    room = null;
  }
  if (!take(createBucket, CFG.CREATE_BURST, CFG.CREATE_REFILL_MS)) {
    return send(ws, { t: 'error', code: 'busy', msg: 'Cok fazla oda acma denemesi.' });
  }
  room = makeRoom(m.room); rooms.set(room.id, room);
  room.approve = !!m.approve;

  const member = {
    id: rid(),
    sealedName: m.name,      // sifreli kullanici adi
    dev: normDev(m.dev),     // cihaz etiketi (tek oturum kontrolu)
    joinSeq: ++room.seq,
    joinedAt: now(),
    ws: null,
    graceTimer: null,
    disconnectedAt: null,
    pending: false,
    lastKnock: 0,
  };
  room.members.set(member.id, member);
  attach(ws, room, member);
  room.hostId = member.id;
  room.hostReason = 'creator';
  room.hostSince = now();
  room.lastHostActivity = now();

  send(ws, {
    t: 'created',
    room: room.id,
    memberId: member.id,
    joinSeq: member.joinSeq,
    hostId: room.hostId,
    members: publicMembers(room),
    hostReason: room.hostReason,
    hostSince: room.hostSince,
    ts: now(),
  });
  console.log(`[+] oda acildi  uye=${room.members.size}`);
}

function onJoin(ws, m) {
  if (ws.meta) return send(ws, { t: 'error', code: 'already_in_room' });
  if (!validRoomId(m.room)) return send(ws, { t: 'error', code: 'bad_room' });
  const room = rooms.get(m.room);
  if (!room || room.closed) return send(ws, { t: 'error', code: 'noroom', msg: 'Oda bulunamadi veya kapatildi.' });
  if (room.members.size + room.pending.size >= CFG.MAX_MEMBERS) return send(ws, { t: 'error', code: 'full' });
  const dev = normDev(m.dev);

  let member = null;
  let wasPending = false;
  // ayni cihaz geri donuyorsa kimligini koru (host sirasi bozulmasin).
  // Kimlik YALNIZCA ayni cihaz etiketiyle geri gelen baglantiya verilir; aksi halde
  // baska bir uye, baskasinin memberId'siyle onun oturumunu devralabilirdi.
  const sameDevice = (x) => !x.dev || x.dev === dev;
  if (m.memberId && room.members.has(m.memberId) && sameDevice(room.members.get(m.memberId))) {
    member = room.members.get(m.memberId);
  } else if (m.memberId && room.pending.has(m.memberId) && sameDevice(room.pending.get(m.memberId))) {
    member = room.pending.get(m.memberId);
    wasPending = true;
  }
  if (member) {
    if (m.name) { if (!validName(m.name)) return send(ws, { t: 'error', code: 'bad_name' }); member.sealedName = m.name; }
    if (dev) member.dev = dev;
  } else {
    if (!validName(m.name)) return send(ws, { t: 'error', code: 'bad_name' });
    /* AYNI CIHAZDAN IKINCI MISAFIR OTURUMU: eski oturum kapatilir (cihaz basina tek
       misafir uye). Cihaz odanin host'u ise host'a dokunulmaz (iki sekmeli kullanim). */
    const old = findByDev(room, dev, null);
    if (old && old.id !== room.hostId) {
      evict(room, old, true);
      pushRoster(room);
    }
    member = {
      id: rid(),
      sealedName: m.name,
      dev,
      joinSeq: ++room.seq,
      joinedAt: now(),
      ws: null,
      graceTimer: null,
      disconnectedAt: null,
      pending: false,
      lastKnock: 0,
    };
  }

  /* ONAYLI KATILIM: host onaylayana kadar uye bekletilir; bu sirada mesaj
     gonderemez ve roster'da gorunmez. */
  const isHost = room.members.has(member.id) && member.id === room.hostId;
  if (room.approve && !isHost && !room.members.has(member.id)) {
    room.pending.set(member.id, member);
    member.pending = true;
    attach(ws, room, member);
    send(ws, {
      t: 'joined',
      room: room.id,
      memberId: member.id,
      joinSeq: member.joinSeq,
      hostId: room.hostId,
      members: publicMembers(room),
      hostReason: room.hostReason,
      hostSince: room.hostSince,
      pending: 1,
      ts: now(),
    });
    notifyHostKnock(room, member);
    console.log(`[+] katilma istegi (onay bekliyor)  bekleyen=${room.pending.size}`);
    return;
  }

  if (wasPending) { room.pending.delete(member.id); member.pending = false; }
  if (!room.members.has(member.id)) room.members.set(member.id, member);
  attach(ws, room, member);

  send(ws, {
    t: 'joined',
    room: room.id,
    memberId: member.id,
    joinSeq: member.joinSeq,
    hostId: room.hostId,
    members: publicMembers(room),
    hostReason: room.hostReason,
    hostSince: room.hostSince,
    ts: now(),
  });
  ensureHost(room, 'disconnect');
  pushRoster(room);
  broadcast(room, { t: 'sys', kind: 'join', memberId: member.id, ts: now() }, ws);
  console.log(`[+] uye katildi  uye=${room.members.size}`);
}

function onMsg(ws, m) {
  const c = ctxMember(ws);
  if (!c) {
    if (ctxRoom(ws)) return;            // onay bekleyen uye: sessizce yoksay
    return send(ws, { t: 'error', code: 'not_in_room' });
  }
  const { room, me } = c;
  if (!validPayload(m.payload)) return;
  touchHost(room, me);
  const env = {
    t: 'msg',
    seq: ++room.msgSeq,
    from: me.id,
    payload: m.payload,       // {iv, ct} — sunucu sadece sifreli kutuyu tasir
    mid: validMid(m.mid) ? m.mid : `${me.id}-${room.msgSeq}`,
    ts: now(),
  };
  broadcast(room, env, ws);
  send(ws, Object.assign({}, env, { mine: true }));
}

function onTyping(ws, m) {
  const c = ctxMember(ws);
  if (!c) return;
  const { room, me } = c;
  touchHost(room, me);
  broadcast(room, { t: 'typing', from: me.id, on: m.on === true, ts: now() }, ws);
}

/* WebRTC arama sinyalleri (offer/answer/ice/accept/deny/bye/busy).
   Sunucu yalnizca tasir; SDP icerigi de sifreli degilse de sunucu saklamaz.
   video bayragi tasinir: goruntulu arama / sesli arama ayrimi icin. */
function onCall(ws, m) {
  const c = ctxMember(ws);
  if (!c) return;
  const { room, me } = c;
  if (!validCall(m, room)) return;
  touchHost(room, me);
  broadcast(room, {
    t: 'call',
    kind: m.kind,
    from: me.id,
    name: me.sealedName,
    sdp: m.sdp || null,
    cand: m.cand || null,
    to: m.to || null,
    video: m.video ? 1 : 0,
    ts: now(),
  }, ws);
}

/* Onayli katilim istegi: yalnizca host'a gosterilir. */
function onKnock(ws, m) {
  const room = ctxRoom(ws);
  if (!room) return;
  const me = room.members.get(ws.meta.memberId);
  if (!me) {
    /* onay bekleyen uye: istegi host'a ilet (tekrarlar sinirli) */
    const p = room.pending.get(ws.meta.memberId);
    if (!p) return;
    const t = now();
    if (p.lastKnock && t - p.lastKnock < CFG.KNOCK_MIN_MS) return;
    p.lastKnock = t;
    notifyHostKnock(room, p);
    return;
  }
  touchHost(room, me);
  broadcast(room, { t: 'knock', from: me.id, name: me.sealedName, tag: m.tag || null, ts: now() }, ws);
}

/* Onay cevabi: yalnizca host; hedef onay bekliyor olmalidir. */
function onKnockRes(ws, m) {
  const c = ctxMember(ws);
  if (!c) return;
  const { room, me } = c;
  if (me.id !== room.hostId) return;          // host disindan onay yok
  const target = m.to ? room.pending.get(m.to) : null;
  if (!target) return;
  touchHost(room, me);
  if (m.ok) {
    room.pending.delete(target.id);
    target.pending = false;
    room.members.set(target.id, target);
    send(target.ws, { t: 'knockres', from: me.id, to: target.id, ok: true, ts: now() });
    ensureHost(room, 'disconnect');
    pushRoster(room);
    broadcast(room, { t: 'sys', kind: 'join', memberId: target.id, ts: now() }, target.ws);
    console.log(`[+] uye katildi (onaylandi)  uye=${room.members.size}`);
  } else {
    room.pending.delete(target.id);
    send(target.ws, { t: 'knockres', from: me.id, to: target.id, ok: false, ts: now() });
    const w = target.ws;
    target.ws = null;
    if (w) {
      if (w.meta && w.meta.memberId === target.id) w.meta = null;
      setTimeout(() => { try { w.close(4002, 'denied'); } catch (_) {} }, 500);
    }
    console.log('[x] katilma istegi reddedildi');
  }
}

/* Host oda ayarini bildirir: onayli katilim acik/kapali. */
function onSettings(ws, m) {
  const c = ctxMember(ws);
  if (!c) return;
  const { room, me } = c;
  if (me.id !== room.hostId) return;
  touchHost(room, me);
  const on = !!m.approve;
  if (room.approve === on) return;
  room.approve = on;
  /* onay kapatildiysa bekleyen herkesi odaya al (kimse askida kalmasin) */
  if (!on && room.pending.size) {
    for (const p of [...room.pending.values()]) {
      room.pending.delete(p.id);
      p.pending = false;
      room.members.set(p.id, p);
      send(p.ws, { t: 'knockres', from: me.id, to: p.id, ok: true, ts: now() });
      broadcast(room, { t: 'sys', kind: 'join', memberId: p.id, ts: now() }, p.ws);
    }
    pushRoster(room);
    console.log(`[+] onay kapatildi: bekleyenler odaya alindi  uye=${room.members.size}`);
  }
}

/* Uye atma: yalnizca host. Hedefe 'kicked', listeye guncelleme gider. */
function onKick(ws, m) {
  const c = ctxMember(ws);
  if (!c) return;
  const { room, me } = c;
  if (me.id !== room.hostId) return;
  if (typeof m.target !== 'string' || m.target === me.id) return;
  const target = room.members.get(m.target);
  if (!target) return;
  touchHost(room, me);
  evict(room, target, false);
  pushRoster(room);
}

/* Mesaj silme: herkesten kaldir. */
function onDel(ws, m) {
  const c = ctxMember(ws);
  if (!c) return;
  const { room, me } = c;
  if (!validMid(m.mid)) return;
  touchHost(room, me);
  broadcast(room, { t: 'del', from: me.id, mid: m.mid, ts: now() }, ws);
}

function onActivity(ws) {
  const c = ctxMember(ws);
  if (!c) return;
  touchHost(c.room, c.me);
  send(ws, { t: 'act_ok', ts: now() });
}

function onLeave(ws) {
  const room = ctxRoom(ws);
  if (!room) return;
  const id = ws.meta.memberId;
  if (room.pending.has(id)) {
    const p = room.pending.get(id);
    room.pending.delete(id);
    if (p.graceTimer) { clearTimeout(p.graceTimer); p.graceTimer = null; }
    if (p.ws === ws) p.ws = null;
    ws.meta = null;
    return;
  }
  const me = room.members.get(id);
  if (!me) return;
  if (me.ws && me.ws !== ws) return;       // eski soket: guncel kayda dokunma
  room.members.delete(me.id);
  if (me.graceTimer) { clearTimeout(me.graceTimer); me.graceTimer = null; }
  ws.meta = null;
  if (me.id === room.hostId) { room.hostId = null; electHost(room, 'disconnect'); }
  pushRoster(room);
  broadcast(room, { t: 'sys', kind: 'left', memberId: me.id, ts: now() });
  if (![...room.members.values()].some((x) => x.ws && x.ws.readyState === 1)) {
    room.emptySince = now();
  }
}

function onClose(ws) {
  const c = ctxMember(ws);
  if (!c) return;
  const { room, me } = c;
  // guvenlik: odayi SADECE aktif host kapatabilir
  if (me.id !== room.hostId) {
    return send(ws, {
      t: 'error', code: 'not_host',
      msg: 'Odayi yalnizca host kapatabilir. Cikmak icin "ayril" kullan.',
    });
  }
  room.members.delete(me.id);   // host kapatti -> oda kapanir
  room.closed = true;
  broadcast(room, { t: 'closed', reason: 'host', msg: 'Oda host tarafindan kapatildi. Tum veriler RAM’den silindi.', ts: now() });
  for (const x of room.members.values()) {
    if (x.graceTimer) clearTimeout(x.graceTimer);
    if (x.ws) { try { x.ws.close(); } catch (_) {} }
  }
  for (const p of room.pending.values()) {
    if (p.ws) { try { p.ws.close(); } catch (_) {} }
  }
  room.pending.clear();
  rooms.delete(room.id);
  console.log('[x] oda kapatildi');
}

function onGone(ws) {
  const room = ctxRoom(ws);
  if (!room) return;
  const id = ws.meta.memberId;
  const p = room.pending.get(id);
  if (p) {
    if (p.ws && p.ws !== ws) return;       // baska bir soket devralmis
    room.pending.delete(id);
    console.log('[x] katilma istegi iptal (baglanti koptu)');
    return;
  }
  const me = room.members.get(id);
  if (!me) return;
  if (me.ws && me.ws !== ws) return;       // eski soket: guncel kayda dokunma
  me.ws = null;
  me.disconnectedAt = now();
  if (me.id === room.hostId) { room.hostId = null; electHost(room, 'disconnect'); }
  pushRoster(room);
  broadcast(room, { t: 'sys', kind: 'offline', memberId: me.id, ts: now() });

  me.graceTimer = setTimeout(() => {
    if (!rooms.has(room.id)) return;
    if (me.ws) return; // geri dondu
    room.members.delete(me.id);
    pushRoster(room);
    if (![...room.members.values()].some((x) => x.ws && x.ws.readyState === 1)) {
      room.emptySince = now();
    }
  }, CFG.PRESENCE_GRACE_MS);
  me.graceTimer.unref?.();
}

/* ------------- olu baglanti temizligi (ping/pong) ------------- */
setInterval(() => {
  for (const ws of wss.clients) {
    if (ws.isAlive === false) { try { ws.terminate(); } catch (_) {} continue; }
    ws.isAlive = false;
    try { ws.ping(); } catch (_) {}
  }
}, 25_000).unref?.();

server.listen(PORT, HOST, () => {
  console.log('┌───────────────────────────────────────────────┐');
  console.log('│  DocMind Kyvora — Zero-Knowledge Relay         │');
  console.log('│  Mod: RAM-ONLY · E2EE: AES-256-GCM             │');
  console.log(`│  Dinleniyor: http://${HOST}:${PORT}            │`);
  console.log('└───────────────────────────────────────────────┘');
});
