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
    members: new Map(),     // memberId -> member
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
        console.log(`[RAM] oda silindi (bos) ${room.id.slice(0, 8)}…  kalan oda: ${rooms.size}`);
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

wss.on('connection', (ws) => {
  ws.isAlive = true;
  ws.meta = null; // { roomId, memberId }
  ws.on('pong', () => { ws.isAlive = true; });

  ws.on('message', (buf) => {
    let m;
    try { m = JSON.parse(buf.toString('utf8')); } catch { return; }
    if (!m || typeof m.t !== 'string') return;
    try { handle(ws, m); } catch (e) { console.error('handler', e.message); }
  });

  ws.on('close', () => onGone(ws));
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
  if (member.ws && member.ws !== ws) { try { member.ws.close(); } catch (_) {} }
  member.ws = ws;
  member.disconnectedAt = null;
  if (member.graceTimer) { clearTimeout(member.graceTimer); member.graceTimer = null; }
  ws.meta = { roomId: room.id, memberId: member.id };
  room.emptySince = null;
}

function onCreate(ws, m) {
  if (!validRoomId(m.room)) return send(ws, { t: 'error', code: 'bad_room' });
  if (!m.name) return send(ws, { t: 'error', code: 'bad_name' });
  if (rooms.size >= CFG.MAX_ROOMS) return send(ws, { t: 'error', code: 'busy' });

  let room = rooms.get(m.room);
  if (room && [...room.members.values()].some((x) => x.ws && x.ws.readyState === 1)) {
    return send(ws, { t: 'error', code: 'exists', msg: 'Bu oda zaten acik.' });
  }
  if (!room) { room = makeRoom(m.room); rooms.set(room.id, room); }

  const member = {
    id: rid(),
    sealedName: m.name,      // sifreli kullanici adi
    joinSeq: ++room.seq,
    joinedAt: now(),
    ws: null,
    graceTimer: null,
    disconnectedAt: null,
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
  console.log(`[+] oda acildi ${room.id.slice(0, 8)}…  uye=${room.members.size}`);
}

function onJoin(ws, m) {
  if (!validRoomId(m.room)) return send(ws, { t: 'error', code: 'bad_room' });
  const room = rooms.get(m.room);
  if (!room || room.closed) return send(ws, { t: 'error', code: 'noroom', msg: 'Oda bulunamadi veya kapatildi.' });
  if (room.members.size >= CFG.MAX_MEMBERS) return send(ws, { t: 'error', code: 'full' });

  let member;
  // ayni cihaz geri donuyorsa kimligini koru (host sirasi bozulmasin)
  if (m.memberId && room.members.has(m.memberId)) {
    member = room.members.get(m.memberId);
    if (m.name) member.sealedName = m.name;
  } else {
    if (!m.name) return send(ws, { t: 'error', code: 'bad_name' });
    member = {
      id: rid(),
      sealedName: m.name,
      joinSeq: ++room.seq,
      joinedAt: now(),
      ws: null,
      graceTimer: null,
      disconnectedAt: null,
    };
    room.members.set(member.id, member);
  }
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
  console.log(`[+] uye katildi ${room.id.slice(0, 8)}…  uye=${room.members.size}`);
}

function onMsg(ws, m) {
  const ctx = ws.meta && rooms.get(ws.meta.roomId);
  if (!ctx) return send(ws, { t: 'error', code: 'not_in_room' });
  const me = ctx.members.get(ws.meta.memberId);
  if (!me) return;
  ctx.lastHostActivity = now();
  const env = {
    t: 'msg',
    seq: ++ctx.msgSeq,
    from: me.id,
    payload: m.payload,       // {iv, ct} — sunucu sadece sifreli kutuyu tasir
    ts: now(),
  };
  broadcast(ctx, env, ws);
  send(ws, Object.assign({}, env, { mine: true }));
}

function onTyping(ws, m) {
  const room = ws.meta && rooms.get(ws.meta.roomId);
  if (!room) return;
  const me = room.members.get(ws.meta.memberId);
  if (!me) return;
  room.lastHostActivity = now();
  broadcast(room, { t: 'typing', from: me.id, on: !!m.on, ts: now() }, ws);
}

/* WebRTC arama sinyalleri (offer/answer/ice/accept/deny/bye/busy).
   Sunucu yalnizca tasir; SDP icerigi de sifreli degilse de sunucu saklamaz.
   video bayragi tasinir: goruntulu arama / sesli arama ayrimi icin. */
function onCall(ws, m) {
  const room = ws.meta && rooms.get(ws.meta.roomId);
  if (!room) return;
  const me = room.members.get(ws.meta.memberId);
  if (!me) return;
  room.lastHostActivity = now();
  broadcast(room, {
    t: 'call',
    kind: m.kind,
    from: me.id,
    name: m.name,
    sdp: m.sdp || null,
    cand: m.cand || null,
    to: m.to || null,
    video: m.video || 0,
    ts: now(),
  }, ws);
}

/* Onayli katilim istegi: host'a gosterilir, digerleri yok sayar. */
function onKnock(ws, m) {
  const room = ws.meta && rooms.get(ws.meta.roomId);
  if (!room) return;
  const me = room.members.get(ws.meta.memberId);
  if (!me) return;
  room.lastHostActivity = now();
  broadcast(room, { t: 'knock', from: me.id, name: m.name, tag: m.tag || null, ts: now() }, ws);
}

/* Onay cevabi: yalnizca host onaylar; hedefe gider. */
function onKnockRes(ws, m) {
  const room = ws.meta && rooms.get(ws.meta.roomId);
  if (!room) return;
  const me = room.members.get(ws.meta.memberId);
  if (!me) return;
  if (me.id !== room.hostId && !m.banned) return;   // host disindan onay yok
  broadcast(room, {
    t: 'knockres', from: me.id, to: m.to || null,
    ok: !!m.ok, banned: m.banned || 0, tag: m.tag || null, ts: now(),
  }, ws);
}

/* Uye atma: yalnizca host. Hedefe 'kicked', listeye guncelleme gider. */
function onKick(ws, m) {
  const room = ws.meta && rooms.get(ws.meta.roomId);
  if (!room) return;
  const me = room.members.get(ws.meta.memberId);
  if (!me || me.id !== room.hostId) return;
  const target = room.members.get(m.target);
  if (!target) return;
  try { if (target.ws && target.ws.readyState === 1) target.ws.send(JSON.stringify({ t: 'kicked', by: me.id, ts: now() })); } catch (_) {}
  room.members.delete(target.id);
  broadcast(room, { t: 'sys', kind: 'left', memberId: target.id, ts: now() });
  broadcast(room, roster(room));
}

/* Mesaj silme: herkesten kaldir. */
function onDel(ws, m) {
  const room = ws.meta && rooms.get(ws.meta.roomId);
  if (!room) return;
  const me = room.members.get(ws.meta.memberId);
  if (!me) return;
  broadcast(room, { t: 'del', from: me.id, mid: m.mid, ts: now() }, ws);
}

function onActivity(ws) {
  const room = ws.meta && rooms.get(ws.meta.roomId);
  if (!room) return;
  room.lastHostActivity = now();
  send(ws, { t: 'act_ok', ts: now() });
}

function onLeave(ws) {
  const room = ws.meta && rooms.get(ws.meta.roomId);
  if (!room) return;
  const me = room.members.get(ws.meta.memberId);
  if (!me) return;
  room.members.delete(me.id);
  ws.meta = null;
  if (me.id === room.hostId) { room.hostId = null; electHost(room, 'disconnect'); }
  pushRoster(room);
  broadcast(room, { t: 'sys', kind: 'left', memberId: me.id, ts: now() });
  if (![...room.members.values()].some((x) => x.ws && x.ws.readyState === 1)) {
    room.emptySince = now();
  }
}

function onClose(ws) {
  const room = ws.meta && rooms.get(ws.meta.roomId);
  if (!room) return;
  const me = room.members.get(ws.meta.memberId);
  if (!me) return;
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
  rooms.delete(room.id);
  console.log(`[x] oda kapatildi ${room.id.slice(0, 8)}…`);
}

function onGone(ws) {
  const room = ws.meta && rooms.get(ws.meta.roomId);
  if (!room) return;
  const me = room.members.get(ws.meta.memberId);
  if (!me) return;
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
