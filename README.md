# DocMind Kyvora

**End-to-end encrypted · no accounts · RAM-only messenger**
_16 languages · auto-detected from your device · English by default_

**APK:** [`apk/DocMind-Kyvora.apk`](apk/DocMind-Kyvora.apk) · 366 KB · Android 5.0+ · imzalı (v1+v2+v3)
Sürüm **1.1** (versionCode 15) · `com.docmind.kyvora` · **16 dil**

**Slogan:** _Nothing to leak. Nothing to hand over._ — Sızdıracak bir şey yok. Teslim edecek bir şey yok.
_Powered by **DocMind**_

---

## ⭐ Sıfır kurulum: çalışır durumda gelir

Kullanıcı **hiçbir sunucu adresi girmez**. Uygulama varsayılan olarak **Auto** modundadır:

```
Cihaz A ──┐                       ┌── Cihaz B
          ├── genel WSS broker ───┤
Cihaz C ──┘   (sadece şifreli kutu taşır, içeriği göremez)
```

- Sunucu kurmak / adres girmek **gerekmez** — uygulamayı aç, oda aç, kodu paylaş.
- Yedekli broker listesi (EMQX → Mosquitto → HiveMQ), biri düşerse diğerine geçer.
- Mesajlar yine **AES-256-GCM** ile uçtan uca şifreli; broker anahtarı asla görmez.
- İstersen **Settings → My own server** ile kendi relay'ine geçebilirsin (daha fazla kontrol).

> Auto modda meta veri (oda kimliği türevi + paket boyutu) broker'dan geçer.
> Tam gizlilik istiyorsan `server/` klasöründeki kendi relay'ini kur ve "My own server" seç.

---

## Özellikler

| | |
|---|---|
| Giriş | Tek tuş, hesap/e-posta/numara yok |
| Oda | 24 karakterlik kod, tamamı şifreleme anahtarının kaynağı |
| Sohbet | Şifreli metin, fotoğraf, "typing…", üye listesi, güvenlik parmak izi |
| Host | Odayı açan host; çıkarsa/1 dk sessiz kalırsa sıradaki geçici host (otomatik devir) |
| Kapatma | Odayı yalnızca host kapatır — herkes çıkar, RAM temizlenir |
| Ekran koruması | Oda açıkken **ekran görüntüsü / ekran kaydı / ekran paylaşımı engelli** (Android `FLAG_SECURE`); son kullanılan uygulamalar önizlemesi de gizlenir |
| Onaylı katılım | Açıksa odaya girmek isteyen herkes host'un onayından geçer ("X katılmak istiyor" → İzin ver / Reddet) |
| Silme | Uzun bas → **Herkesten sil**: mesaj tüm cihazlardan aynı anda silinir. **Odayı sil** host tarafından tek dokunuşla (herkes çıkar) |
| Sesli mesaj | Basılı tut → kaydet → bırak → gönder. Karşı taraf dinler, ilerleme çubuğu ile |
| Tek kullanımlık | Fotoğraf/ses gönderirken 1× seçeneği: bir kez açılır, sonra kalıcı olarak silinir |
| Arama | WebRTC sesli arama, peer-to-peer. Herkes başlatabilir; aynı anda tek arama + 15 sn spam kilidi, red/iptal sonrası bekleme |
| Diller | **16 dil:** English, Türkçe, Español, Deutsch, Français, Italiano, Português, Nederlands, Polski, Русский, العربية (RTL), हिन्दी, 中文, 日本語, 한국어, Bahasa Indonesia. Dil, cihaz diline göre otomatik seçilir; listeden değiştirilebilir |
| Tek kullanımlık onayı | Fotoğraf ve ses gönderirken uygulama **"Tek kullanımlık gönderilsin mi?"** diye sorar. Metin ve diğer mesajlarda soru çıkmaz |
| RAM-only | Sunucu tarafında disk yok, log yok; uygulama geçmiş saklamaz |

### Host devri süreleri
- Host **bağlantısı koparsa** → ~26 saniye içinde sıradaki devralır
- Host **bağlı ama yanıt vermezse** → 60 saniyede devralır (sessiz kalan sıranın sonuna düşer)

---

## Şifreleme

```
24 karakterlik kod → PBKDF2-SHA256 (120.000 tur) → HKDF → 3 alt anahtar
   ├─ msgKey  : AES-256-GCM (mesaj + fotoğraf)
   ├─ nameKey : AES-256-GCM (kullanıcı adları)
   └─ roomId  : sunucunun/broker'ın görebildiği tek şey
```

---

## Kendi relay'ini kurmak (opsiyonel)

`server/` klasörü:
- **Render:** repo → New → Blueprint (`render.yaml`)
- **Docker:** `docker build -t kyvora-relay . && docker run -d -p 8787:8787 kyvora-relay`
- **VPS:** `caddy run --config Caddyfile` (otomatik HTTPS/wss)
> Sunucuya disk/volume **bağlama** — her şey RAM'de kalmalı.

Sonra uygulamada: **Settings → My own server** → adresi gir → Save → "server verified".

APK'yı kendi adresinle önceden derlemek için:
```bash
./build.sh "https://senin-relay-adresin"
```

---

## Dosyalar
```
DocMind-Kyvora.apk              ← kurulacak dosya
docmind-kyvora/
├── apk/DocMind-Kyvora.apk      ← aynı dosya
├── build.sh                    ← aapt2 + javac + R8/d8 + apksigner
├── app/index.template.html     ← UI + kriptografi + Auto (P2P) motoru
├── app/vendor/mqtt.min.js      ← gömülü taşıma katmanı
├── android/AOSP/               ← manifest, Java, res, assets
├── server/                     ← opsiyonel kendi relay'in
├── screenshots/                ← ekran görüntüleri
└── index.html                  ← görsel kurulum rehberi
```

## Sınırlar (dürüst)
- Sonradan giren önceki mesajları görmez (canlı akış)
- Auto modda genel broker kullanılır; kendi relay'in tam kontrol verir
- Kod kaybolursa kurtarılamaz
- Kendi kendine imzalı sertifika; Play Store için kendi keystore'un gerekir

## v1.7 — Uygulamadan atılmıyor, zil sesi güçlü

### "Alta kaydırınca odadan attı" sorunu — kök neden ve çözüm
Sorunun kaynağı: uygulama arka plana geçtiğinde Android, JS zamanlayıcılarını ve ağ
uyandırmalarını kısıyor; karşı taraf bu sessizliği "ayrıldı" sanıp üyeyi düşürüyordu.

Yeni davranış:
- **Otomatik düşürme 10 dakikaya çıktı** (`LEFT_MS = 600000`). 90 saniye sessizlik
  yalnızca "çevrimdışı" noktası gösterir — kimse odadan çıkarılmaz (`OFF_MS = 90000`).
- **Gelen her trafik üyeyi canlı işaretler** (`markAlive`): mesaj, yazıyor göstergesi,
  durum ve heartbeat sinyalleri karşı tarafı "canlı" yapar ve `left` bayrağını siler.
- **Kalp atışı kendini diriltiyor** (`aHeartbeat(force)`): cihaz kendi kaydını düşmüş
  görürse `A.mySealed` ile aynı kimlikle geri döner.
- **Görünürlük dönüşünde tam senkron**: uygulamaya dönüldüğünde zorunlu heartbeat +
  `aFullSync()`, üye listesi iki yönde tazelenir (25 s'de bir tam senkron).
- Host devri eşiği 3 dakika (`HOST_SILENCE_MS = 180000`).

Doğrulama: arama açıkken uygulama **5 dakika** arka planda tutuldu; üye sayısı 2 kaldı,
"ayrıldı" satırı oluşmadı, dönüşte bağlantı ve arama ekranı yerindeydi, mesaj gönderildi.

### Zil sesi daha bass ve daha yüksek
- WebAudio zincirine `DynamicsCompressor` (threshold −16 dB, ratio 5) + master gain eklendi.
- Tonların seviyesi 3–4 katına çıkarıldı, oktav harmonik ve alt pedal tonları
  (261.63 / 392 Hz) eklendi; melodi triangle dalgasıyla, döngü 1.8–2.4 s.
- **Ayarlar → Zil sesi** kaydırıcısı: %20–%160 (`kyvora_ringvol` tercihine yazılır),
  yanında "Zil sesini dene" düğmesi.
- Titreşim deseni: gelen aramada tekrarlı desen, arayan tarafta kısa çift darbe
  (native `vibratePattern` köprüsü eklendi).

Ölçüm: gelen aramada tepe genlik **0.70** (eski sürüm ~0.05), AudioContext `running`.

### Diğer düzeltmeler
- Kaybolan anahtar tamamlandı: `memberDropped`, `ringTest`, `weakSignalNote`,
  `reconnectingNow` → 16 dilde 211 anahtar.
- `STR` tablosu 16 dilde yeniden dengelendi; eksik/boş metin yok.

**APK:** `DocMind-Kyvora.apk` — 312.846 bayt, versionCode **7**, versionName **1.7**,
imza v1+v2+v3 doğrulandı, paket `com.docmind.kyvora`.

## v1.8 — Arama arka planda kesilmiyor (ses sorunu çözüldü)

### Şikâyet
"Aramadayken uygulamayı aşağıya atınca ses komple gidiyor."

### Kök neden
Android, **önalanda olmayan** bir uygulamanın mikrofonuna ve ağ bağlantısına erişimini
kısıtlar. Uygulamada arama için hiçbir foreground service yoktu; bu yüzden arka plana
inildiği anda hem karşı tarafın sesi kesiliyor hem de kendi sesimiz gitmiyordu.
Ayrıca WebView arka planda JS zamanlayıcılarını yavaşlatıyor, bu da ses motorunun
kendini toparlamasını engelliyordu.

### Yapılanlar
**Android tarafı**
- **`CallService`** (yeni sınıf): arama boyunca çalışan, `microphone` türünde foreground
  service + kalıcı bildirim + `PARTIAL_WAKE_LOCK`. Bildirimde kiminle konuşulduğu yazar.
- Manifest: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE`, `WAKE_LOCK`,
  `POST_NOTIFICATIONS` izinleri; servis `stopWithTask=false` (görevden kaydırsan bile sürer).
- **Ses odağı** (`requestAudioFocus`, `STREAM_VOICE_CALL`): başka uygulama sussa bile
  arama sesi kesilmez; odak kaybında yeniden talep edilir.
- **Native pompa**: arama sırasında her 1.5 s'de `window.__kyvCallPump()` çağrılır —
  arka planda zamanlayıcılar kısılsa da ses motoru ayakta kalır.
- Android 13+ için bildirim izni istenir.

**Web tarafı**
- Gelen ses hem `<audio>` hem **WebAudio** (`MediaStreamSource → Compressor → Gain`)
  üzerinden çalınır: `<audio>` duraklatılsa bile ses akmaya devam eder.
- `keepCallAudioAlive()`: 1.5 s'de bir AudioContext'i `resume` eder, duraklatılan sesi
  yeniden başlatır, mikrofon izini canlı tutar.
- `reviveMic()`: mikrofon izi düşerse yeniden alır; `replaceTrack` ile bağlantıya
  geri takar, gerekirse ICE yeniden başlatır.
- `endCall` tüm WebAudio düğümlerini ve zamanlayıcıları temizler.

**Arama ekranına iki düğme**
- **Hoparlör** (varsayılan kapalı): `AudioManager.setSpeakerphoneOn` üzerinden.
- **Mikrofonu kapat** (sessiz): karşı taraf duymaz, geri açılabilir.

### Doğrulama (gerçek ölçüm)
Playwright + iki sekme, WebRTC istatistikleriyle ölçüldü. Karşı taraf 160 saniye
**gizli/arka planda** tutuldu; her 20 saniyede bir:

| Süre | Alınan ses | Gönderilen ses | ICE |
|---|---|---|---|
| +20 s | +21 056 bayt ✓ | +21 059 bayt ✓ | connected |
| +80 s | +19 784 bayt ✓ | +19 784 bayt ✓ | connected |
| +160 s | +19 181 bayt ✓ | +19 181 bayt ✓ | connected |

Ses **her iki yönde kesintisiz** aktı, paket kaybı 0, arama kapanmadı, kimse odadan
atılmadı. Ayrıca 3 dakikalık ayrı testte AudioContext `running`, mikrofon izi `live`,
`<audio>` hiç duraklamadı.

**APK:** 316.942 bayt, versionCode **8**, versionName **1.8**, imza v1+v2+v3.

## v1.9 — Oda ayarları yalnızca host + host değişiklikleri anında yansıyor

### Şikâyet
1. "Oda ayarlarını host dışında hiç kimse görmesin, erişemesin."
2. "Host'un yaptığı değişiklikler — kayıt alma, onaylı katılım vb. — yansımıyor, çalışmıyor."

### Sorun neydi (ölçülerek doğrulandı)
- Menüdeki **"Oda Ayarları" düğmesi her üyeye** görünüyordu ve panel herkes tarafından
  açılabiliyordu. Ekranda *Room Settings* yazıyordu, panel açılıyordu.
- Ayar yayılımı **tek seferlik `mhb` paketine** bağlıydı. MQTT'de (QoS 0) paket kaybolursa
  ya da host ayarı değiştirdiğinde karşı taraf o paketi almadıysa ayar hiç yansımıyordu.
- **Katılım onayı yarış koşulu**: yeni üye, host'un ayarını taşıyan paket gelmeden kendi
  varsayılanıyla karar veriyordu → onay açık olsa bile odaya **doğrudan giriyordu**.
- Onay ver/reddet mesajları yalnız WebSocket yoluyla gidiyordu; MQTT modunda hiç ulaşmıyordu.

### Yapılanlar
**Oda ayarları yalnızca host**
- Yeni `iAmHost()` kontrolü; düğme host olmayanlarda `display:none`, panel açılmıyor.
- Savunma katmanı: `turnOnSecure` / `turnOnApprove` / oda silme host değilse reddeder
  ("host değilsin" uyarısı verir). Host değişince arayüz otomatik tazelenir
  (`refreshHostUI` roster her güncellendiğinde).
- Onay (knock) ekranını **yalnızca host** görür; host olmayanlar isteği sessizce yayar.

**Ayarlar artık anında ve güvenilir yayılıyor**
- Yeni `msettings` mesajı: `approve` + `secure` birlikte taşınır.
- Ayar değişince **3 kez** gönderilir (0 / 0,7 sn / 2,2 sn) — paket kaybına karşı.
- Yeni `msettingsreq`: yeni katılan host'a açıkça sorar; host hem `mhb` hem `mstate`
  içinde ayarları gönderir.
- **Yarış koşulu kapatıldı**: katılan taraf, karar vermeden önce host'un güncel ayarını
  toplar (en fazla 2,2 sn bekler), sonra onay ister.
- Knock isteği 4 saniyede bir tekrarlanır, 90 saniye sürer; istek kaybolmaz.
  Onay/ret `aNetSend` ile MQTT üzerinden de gider.

### Doğrulama
| Senaryo | Sonuç |
|---|---|
| Host menüde "Oda Ayarları" | ✓ görünür |
| Üye menüde "Oda Ayarları" | ✓ gizli, panel açılmıyor |
| Üye zorla `turnOnApprove` çağırır | ✓ engellendi |
| Host onayı açar → üyeye yansır | ✓ anında |
| Yeni üye onay açıkken katılır | ✓ onay bekliyor, host'a bildirim düşüyor |
| Host onaylar → üye içeri girer | ✓ |
| Host onayı kapatır → yeni üye | ✓ doğrudan girer |
| Host gizlilik kilidini aç/kapat | ✓ iki yönde de yansıyor |

Regresyon (çağrı, atma, tek kullanımlık medya, geri tuşu, 16 dil) temiz; JS hatası yok.

**APK:** 321.038 bayt, versionCode **9**, versionName **1.9**, imza v1+v2+v3.

## v2.0 — Hızlı cevaplanan aramada ses bozulması giderildi

### Şikâyet
"Arayan kişinin telefonunu çok hızlı açınca ses gitmiyor, bozuluyor."

### Kök neden (yeniden üretildi)
Cevaplayan taraf önce **`accept`** gönderiyor, **sonra** mikrofonu açıyordu. Mikrofon
açılışı (izin + donanım) 1–3 saniye sürebiliyor. Bu arada arayan taraf teklifini (SDP
offer) gönderiyor ve cevaplayanın `RTCPeerConnection` nesnesi henüz hazır olmadığı için
teklif **sessizce düşüyordu**. Sonuç: arama "aktif" görünüyor ama ICE `new` durumunda
kalıyor, ses hiç akmıyor.

Laboratuvarda birebir üretildi (mikrofon açılışı 2,6 sn'ye yavaşlatıldı, anında cevap):
`aktif=true` ama `A(al=false,go=false) B(al=false,go=false) ice=new/new` → **ses yok**.

### Yapılanlar
- **Cevap sırası düzeltildi**: önce mikrofon açılır (`makePC`), **sonra** `accept`
  gönderilir. Teklif artık boşluğa düşemez.
- **Erken gelen teklif saklanır** (`earlyOffer`): `pc` hazır değilse teklif atılmaz,
  bağlantı kurulunca uygulanır.
- **Sinyal kuyruğu** (`queueCallSignal`): offer/answer/ice mesajları sırayla işlenir;
  iki async işlem aynı bağlantıya aynı anda dokunmaz (yarış koşulu kapanır).
- **Teklif/cevap tekrarı**: teklif 2,5 sn'de bir (5 kez), cevap aynı şekilde yeniden
  gönderilir — paket kaybolsa bile arama kurulur.
- **SDP çakışması (glare) çözümü**: iki taraf da teklif gönderirse deterministik kural
  (`callImPolite`) ile biri geri çekilir; sonsuz çakışma olmaz.

### Doğrulama
| Senaryo | Önce | Sonra |
|---|---|---|
| Mikrofon 2,6 sn'de açılıyor + anında cevap | ✗ ses yok (ice=new) | ✓ iki yönde ses |
| Mikrofon 4,5 sn + anında cevap | ✗ | ✓ |
| İki taraf da 2,5 sn yavaş + anında cevap | ✗ | ✓ |
| 0 / 120 / 400 ms gecikmeli cevap | ✓ | ✓ |
| Yavaş mikrofon + anında cevap, 90 saniye ölçüm | ✗ | **✓ her 10 sn'de iki yönde bayt artışı, ICE connected, mic live** |

### Ek düzeltme: onaylı katılımın gecikmesi
Host'un onay çubuğu bazen 9 saniyeye kadar gecikiyordu. Katılan taraf artık oda
yoklaması bitmeden onay isteğini paralel gönderiyor ve 3 saniyede bir tekrarlıyor.
Ölçüm: 5/5 denemede çubuk **1–2 saniyede** düştü, onay verilince üye içeri girdi.

**APK:** 321.038 bayt, versionCode **10**, versionName **2.0**, imza v1+v2+v3.

## Sürüm numarası 1.0.0 olarak ayarlandı

Kullanıcı isteğiyle sürüm adı **1.0.0** (versionCode **11**) yapıldı. Önceki
geliştirme sürümleri (1.3 → 2.0) tek bir ilk sürümde toplandı; içerik ve düzeltmeler
aynı, yalnızca sürüm etiketi değişti.

**APK:** 321.038 bayt, versionCode 11, versionName **1.0.0**, imza v1+v2+v3,
paket `com.docmind.kyvora`.

## v1.0.1 — Klonlar, bekletme, titreme ve ayarlar kökten düzeltildi

### Şikâyetler
1. "Odaya girerken çok bekletiyor."
2. "Bizi sokmadığı hâlde odaya kullanıcı atıyor / listede beliriyor."
3. "Tuşa spam atınca birden fazla aynı adlı kullanıcı giriyor (klonlanma)."
4. "Titreme devam ediyor."
5. "Ayarlar çalışmıyor."

### Kök nedenler (hepsi ölçümlerle doğrulandı)
1. **Yoklama hayaletleri:** `mjoin probe:1` paketleri alıcılarda **gerçek üye kaydı
   oluşturuyordu.** Başarısız her katılma denemesi (otomatik 5 tekrar dâhil) aynı
   isimden yeni bir hayalet bırakıyordu → hem host hem katılıncı 3-4 kopya "aynı
   isim" görüyordu. Spam tıklama = her denemede yeni `memberId` = yeni klon.
2. **Onay paketi kaybı = 95 saniye takılma:** `mknockres` (QoS 0) kaybolunca
   `waitForKnock` **95 sn** boyunca asılıyordu; ardından 5 deneme × 12 sn yoklama
   turları → "odaya girerken bekletiyor". Ayrıca yoklama hayaleti host listesinde
   görününce host siliyor, katılıncı daha girmeden "atıldın" ekranı görüyordu.
3. **Titreme:** her kalp atışında (5 sn) `applyMembers → renderSheet +
   refreshBubbleNames + renderWhoBar + updateRoomSub` **tüm DOM'u yeniden
   yazıyordu.** Ölçüm: 12 saniyede **6.487 DOM mutasyonu** (boş beklemede!).
4. **Ayarlar:** (a) `turnOnSecure/turnOnApprove` host kontrolü oda dışındayken de
   çalışıyordu → başarısız katılıma denemesinden sonra `S.memberId` boş kalmadığı
   için "Odayı Aç" ekranındaki anahtarlar **"Only the host" diyerek kapanıyordu**;
   (b) tercih anahtarları önce yazılıyor, sonra hata ile geri dönülüyordu (düğme
   açık, ayar kapalı); (c) `btnSettings`'e **iki kez onclick** bağlanmıştı — son
   bağlama kazandığı için "Sunucu" düğmesi yanlış paneli açıyordu.

### Çözümler
- **Yoklama artık üye oluşturmaz.** `probe` paketleri yalnızca "oda burada" cevabı
  üretir (1,5 sn'de bir rate-limit'li `mhb`+`mstate`). Katılma ancak son `mjoin`
  ile görünür olur.
- **Katılma oturumunda tek kimlik:** başarısız denemeler yeni `memberId` üretmez;
  kimlik ancak odaya tam girip çıkınca yenilenir. Spam tıklama artık klon yapamaz.
- **Hayalet temizliği:** aynı isim etiketinden 90 sn sessiz eski kayıt gelirse
  yenisiyle değiştirilir (çökme sonrası klon onarımı). Canlı aynı isimli ikinci
  kişiye dokunulmaz.
- **AkillI onay bekleme:** host'un `appr` bayrağı biliniyorsa — onay kapalıysa
  en fazla **2,5 sn**, açıksa 60 sn. Bayrak bilinmiyorsa 32 sn tavan + roster
  doğrulaması. **95 saniyelik takılma tamamen bitti.** Açık onay (`mknockres ok`)
  roster'dan bağımsız kabul edilir.
- **Red/engel KESİN hata:** tekrar denenmez, net mesaj 1 saniyeden kısa sürede
  görünür. Genel tekrar sayısı 5 → 3.
- **Katılma sırasında `mkick`:** "atıldın" ekranı yerine onay reddi sayılır.
- **Titreme — kirli kontrollü render:** `renderWhoBar`, `refreshBubbleNames`,
  `refreshSysNames`, `updateRoomSub`, `renderSheet` içerik **değişmedikçe DOM'a
  dokunmaz**; `renderSheet` yalnızca panel açıkken çizilir. Ölçüm: 12 saniyede
  **6.487 → 0** mutasyon.
- **Ayarlar:** host kilidi yalnızca oda açıkken aranır; tercih anahtarları her
  zaman çalışır ("yeni odalar için varsayilan" + host isen canlı uygulama);
  `btnSettings` tek bağlamalı — "Ayarlar" merkezi açılır, içinden "Sunucu"
  satırıyla bağlantı ayarlarına gidilir; açılışta anahtarlar doğru durumda çizilir.

### Doğrulama (yerel broker + 4 sekme, Playwright)
| Test | Önce | Sonra |
|---|---|---|
| Başarısız yoklamaların hayaleti (host listesi) | 3 hayalet "Veli" | **0** |
| Katılanın kendi listesinde klon | 4 × "Veli" | **1** |
| Katılma süresi (mutlu yol) | 1,69 sn | 1,45 sn |
| Onay paketi kaybında giriş | 20 sn+ takılma (95 sn) | **3,6 sn** |
| Katılma başarısızken ayar anahtarları | "Only the host" | **çalışıyor** |
| Sunucu ayarlarına erişim | yanlış panel | **Ayarlar → Sunucu ✓** |
| Boş beklemede DOM mutasyonu (12 sn) | 6.487 | **0** |
| Misafir tercih anahtarı | hata toast'u | **çalışıyor** |

Regresyon: mesajlaşma iki yönlü ✓ · yazıyor göstergesi ✓ · onaylı katılım
(onayla/ret) ✓ · host atması ✓ · çıkış + taze kimlikle giriş ✓ · JS hatası yok ✓

**APK:** 345.614 bayt, versionCode **12**, versionName **1.0.1**, imza v1+v2+v3.

---

## v1.0.2 — Görüntülü arama geldi 🎥

### Ne eklendi
- **Görüntülü arama:** sohbetteki yeni 📹 düğmesiyle arama başlat; gelen arama
  "Görüntülü arama" olarak işaretli gelir, istersen sesli olarak da cevaplayabilirsin.
- **Kamera aç/kapat:** arama sırasında kendi görüntünü istediğin an kapat/aç
  (karşı taraf "Kamera kapalı" rozetini görür).
- **Ön/arka kamera:** tek dokunuşla kamera değiştirme — arama kesilmeden.
- **İki yönlü video:** karşı tarafın görüntüsü tam ekran; kendi görüntün köşede
  küçük pencerede (ayna görünümü, selfie için doğal).
- **Güvenli düşüş:** kamera yoksa veya izin verilmezse arama **sesli olarak devam
  eder** — hiçbir koşulda arama yarıda kalmaz; "Kamera kapalı" bilgisi gösterilir.
- **Tam temizlik:** arama bitince video akışları kapanır, ekran uyku moduna döner.
- **Android:** arka planda kamera+mikrofon servis izni (`foregroundServiceType
  "microphone|camera"`), arama sürerken ekranı açık tutma.

### Altyapı düzeltmeleri (görüntülü arama turunda bulundu)
- **Kabul edilmiş arama kendini öldürüyordu:** "cevapsız" zamanlayıcısı (35 sn)
  kabul geldiğinde iptal edilmiyordu; yavaş açılan kamerada arama kabul
  edilmişken kapanıyordu. Artık kabul anında iptal ediliyor.
- **Katılma (join) hataları:**
  - Onaylı odalarda kullanıcı **host izin vermeden** "odaya katıldı" görüyordu
  (33 sn'lik erken-tavan kaldırıldı; karar gelene kadar beklenir).
  - Ağ yavaşken "Yeniden deneniyor…" döngüsüyle giriş yapılamıyordu: yoklama
  penceresi 12 sn → 25 sn, tekrar aralığı 2,5 sn → 1,5 sn; her yeniden denemede
  yarım kalmış bağlantılar temizlenip gerçekten yeni bağlantı kuruluyor.
- **Tek kullanımlık medya gerçekten siliniyor:** açılıp bakılan görsel/ ses
  artık sohbetten de kalkıyor ve karşı tarafta da siliniyor (önceki hata:
  "silindi" dese de küçük önizleme kalıyor ve tekrar açılabiliyordu).
- **İzinler:** mikrofon/kamera izni verilmemişse arama başlat/kabul et anında
  **sistem izin penceresi açılıyor** ve izin verilene kadar kısa aralıklarla
  tekrar soruluyor; izin verilirse arama kaldığı yerden sürüyor.
- **Video bayrağı sinyal katmanında kayboluyordu:** `video` işareti artık tüm
  yönlendirme noktalarında (auto mod fan-out, sunucu modu, relay) eksiksiz taşınıyor.
- **Sunucu modunda arama sinyalleri hiç çalışmıyordu:** relay `server.js`'e
  `call` kanalı eklendi; `knock`/`knockres`/`kick`/`del` paketleri de artık relay'den
  geçiyor. Kendi relay'ini kuranlar için sunucu modu aramaları tam çalışır.
- **16 dil × 6 yeni anahtar:** `callVideo`, `videoIncoming`, `camOn`, `camOff`,
  `camSwitch`, `camDenied` — tüm dillere eksiksiz çevrildi.

Test: v1.0.1 regresyon takımı (16 test) bu sürümde de yeşil; görüntülü arama
akışı uçtan uca doğrulandı (arama kurulumu, video işareti, temizlik, JS hatası
yok) ve test aracı olarak tüm WebRTC boru hattı gerçek protokollerle çalıştırıldı.

**APK:** 349.710 bayt, versionCode **13**, versionName **1.0.2**, imza v1+v2+v3.

---


## v1.0.1 (önceki derleme) — Odaya giriş hatası, çoklu oturum/spam ve güvenlik düzeltmeleri

### Odaya giriş başarısız oluyordu (kök neden)
Host telefonda Wi-Fi varsa LAN köprüsü (`LanHub`, port 8791) otomatik açılıyor ve host'un
gönderdiği **her mesaj yalnızca LAN köprüsüne** gidiyordu; internet (MQTT) yoluna hiç yayın
yapılmıyordu. İnternetten katılmak isteyen kimse host'tan cevap alamıyor, 25 sn × 3 deneme
sonunda "Bu kodla oda yok" hatası alıyordu.
- Artık her mesaj **hem internet yoluna hem LAN köprüsüne** gider (LAN yalnızca hızlandırıcı);
  LAN adresi yazan katılımcıda da internet yolu paralel denenir.
- LAN köprüsü odadan çıkınca durur ve mesaj listesi temizlenir; bellek ve eş zamanlı istek sınırı eklendi.

### Aynı kullanıcının çoklu sekmeyle odaya sızması / spam
- **Kimlik doğrulama:** ağa çıkan her zarf, oda kodundan türeyen ayrı bir anahtarla
  HMAC-SHA-256 ile imzalanır; imzası geçersiz paket yok sayılır. Oda kodunu bilmeyen kimse
  odaya katılamaz, mesaj / ayrılma / oda kapatma / atma paketi uyduramaz.
- **Tek oturum:** aynı cihaz aynı odada yalnızca **tek misafir oturumu** açabilir; ikinci
  sekme katılırsa eski misafir oturumu kapanır (çoklu sekmeyle üye çoğaltma engellenir).
  Cihaz aynı zamanda odanın host'u ise host oturumuna dokunulmaz (iki sekmeli kullanım/test çalışır).
- **Spam sınırı:** katılım, onay isteği, mesaj, yazıyor, arama ve kontrol paketleri gönderen
  başına hız sınırına (token bucket) tabidir; oda başına üye sınırı 64.
- Onaylı odada host aynı kişiye ikinci kez sorulmaz; yoklama sırasında gelen onay kaybolmaz.

### Diğer düzeltmeler
- Oda ayarlarını yalnızca host değiştirebilir (üye ayar paketi uyduramaz).
- Yasak (atılan) listesi artık karşı tarafa ulaşıyor; atılan isim yeni sekmeden geri giremez.
- Katılım ve arama isteklerinde açık ad gönderilmiyor (şifreli isim kullanılıyor).
- Sunucu modu: onaylı katılım artık gerçekten uygulanıyor (host onaylayana kadar üye bekletilir);
  relay'de bağlantı / mesaj / oda açma hız sınırları, cihaz başına tek oturum ve eski soket hatası düzeltildi.
- Tanımsız `pushRoomSettingsToAuth` çağrısı, `arguments.callee` (strict mode) hatası, titreşim deseni,
  boş host satırı, geri tuşunda eski splash ekranı ve zil sesi kaydı düzeltildi.
- 16 dilde eksik `kickSure` anahtarı eklendi.

**APK:** 357.902 bayt, versionCode **14**, versionName **1.0.1**, imza v1+v2+v3.

> **Not:** ağ protokolü değişti (imzalı zarflar). Yeni sürüm eski sürümle aynı odada çalışmaz;
> odadaki tüm cihazlar güncellenmelidir.

## v1.1 — Güvenlik, arka plan hostluğu ve roster senkronu

- Bir üye atıldığında/ayrıldığında o üyeye ait `typing…` durumu anında silinir. Kayıp
  `typing:false` paketleri için üye başına 4 saniyelik emniyet zaman aşımı vardır.
- Arama taraflarından biri atılırsa WebRTC bağlantısı, mikrofon/kamera izleri, WebAudio,
  Android arama modu ve foreground service beklemeden kapanır. Geç tamamlanan izin/kamera
  işlemleri `epoch` kontrolüyle eski aramayı yeniden diriltemez.
- Relay roster'ından silinen veya `left` olayı alınan arama tarafı da aynı merkezi temizlik
  akışından geçer. Gelen `bye` artık yeni bir `bye` üretmez.
- Auto mod zarfları oda HMAC'ine ek olarak oturuma özel **ECDSA P-256** anahtarıyla
  imzalanır; üye kimliği açık anahtar özetidir. Bir oda üyesi başka bir üyeyi/host'u taklit
  ederek `kick`, `close` veya `settings` paketi üretemez. MQTT konusu `kyvora/2` oldu.
- Host roster'ı yetkilidir; host olmayan üyelerin sahte tam liste dayatması ve canlı host
  varken sahte host devri engellendi.
- Relay; mesaj, çağrı, hedef ve silme alanlarını boyut/tür açısından doğrular. Host sessizlik
  sayacını yalnızca gerçek host etkinliği yeniler; boş odanın eski roster'ı yeni odaya taşınmaz.
- Android WebView yalnızca `https://appassets.kyvora` originine mikrofon/kamera izni verir;
  Safe Browsing açık, gereksiz `file://` erişimi kapalıdır.

- Android'de oda açıkken `RoomService` foreground service ve partial wake lock devrededir.
  Native JS pompası heartbeat'i 10 saniye, tam roster senkronunu 20 saniye aralıkla dürter;
  host başka bir uygulamadayken Auto/relay bağlantısı ve yeni katılım akışı canlı kalır.
- Onaylı odaya katılım isteği geldiğinde arka plandaki host yüksek öncelikli Android
  bildirimi ve titreşim alır; bildirim uygulamayı mevcut onay çubuğuna geri açar.
- Auto katılım artık herhangi bir yabancı paketi oda kanıtı saymaz. Aktif, imzalı host yanıtı
  aranır; olumlu `mknockres` yalnızca yetkilendirmedir ve tek başına katılımı tamamlamaz.
- Katılım ancak hostun imzalı tam roster'ında hem host hem katılan kimliği görüldüğünde
  tamamlanır. Hedefli `mjoinack` ve host `mstate` yedeklidir; ACK gelmezse oda ekranı açılmaz
  ve yarım üyelik temizlenir.
- Onaylı odada doğrudan `mjoin` göndererek host onayını atlama yolu kapatıldı. Yeni üyeyi
  yalnız aktif host roster'a ekleyebilir; diğer üyeler host roster'ını izler.
- Host bulunamaz veya iki yönlü roster senkronu tamamlanamazsa 16 dilde, yanlış kod mesajı
  yerine host tarafının erişilemediğini açıklayan hata gösterilir.

> Protokol `kyvora/2` olduğu için Auto modda odadaki bütün cihazlar v1.1'e güncellenmelidir.

## 🛠 Geliştirmeye devam etmek (sıfırdan derleme)

Repo **eksiksiz**: temiz bir `git clone` alıp aşağıdaki adımlarla APK üretebilirsin.
Doğrulandı — temiz kaynak ağacında `./build.sh` çalıştırıldı, **366.094 baytlık imzalı APK** üretildi.

### Nerede ne var

| Yol | İçerik |
|---|---|
| `app/index.template.html` | **Uygulamanın tamamı** — arayüz, şifreleme, WebRTC arama, 16 dil tablosu (`STR`). Değişikliklerin %90'ı burada. |
| `app/vendor/mqtt.min.js` | MQTT istemci kütüphanesi (relay taşıması) |
| `android/AOSP/` | Derlemede kullanılan gerçek Android kaynakları: `MainActivity.java`, `CallService.java`, `RoomService.java`, `AndroidManifest.xml`, `res/` (ikonlar, tema) |
| `android/` (kök) | apktool ile açılmış inceleme kopyası — derlemede **kullanılmaz**, referans içindir |
| `build.sh` | Derleme zinciri: `aapt2 → javac → R8/d8 → zipalign → apksigner` |
| `keystore/kyvora.jks` | Eski kurulumlarla güncelleme uyumluluğu için tutulan **açık/legacy** anahtar; üretim sırrı sayılmaz |
| `server/` | Opsiyonel kendi relay'in (Node.js, RAM-only, sıfır kayıt) + `Dockerfile`, `Caddyfile`, systemd servisi |
| `render.yaml` | Relay'i Render.com'a tek tıkla kurma yapılandırması |
| `apk/` | Derlenmiş imzalı APK |
| `screenshots/` | 40 ekran görüntüsü |
| `index.html` (kök) | Repo sayfası için kısa tanıtım sayfası |

### Ön koşullar

```bash
# JDK 11+ (17 veya 21 önerilir)
sudo apt install openjdk-21-jdk

# Android komut satırı araçları: build-tools 34.0.0 + platform android-34
export ANDROID_SDK=$HOME/Android/Sdk    # kendi yolunu yaz
# sdkmanager "build-tools;34.0.0" "platforms;android-34"

# R8 (d8 yerine kullanılıyor, JDK 21 uyumlu)
curl -sSL -o /tmp/kt/r8.jar \
  https://maven.google.com/com/android/tools/r8/8.3.37/r8-8.3.37.jar
```

`build.sh` varsayılan olarak SDK'yı `/tmp/kt/android-sdk` içinde arar; başka yerdeyse:

```bash
ANDROID_SDK=$HOME/Android/Sdk R8_JAR=/yol/r8.jar ./build.sh
```

### Derleme

```bash
git clone https://github.com/Emir1738/kyvora.git
cd kyvora
./build.sh                 # relay adresi gömülmez (uygulama içinden ayarlanır)
./build.sh "https://benim-relay.example.com"   # kendi relay'ini gömerek derle
```

Çıktı: `apk/DocMind-Kyvora.apk` (+ üst klasöre bir kopya).

**Kritik imza uyarısı:** Repoda daha önce yayımlanmış `keystore/kyvora.jks` ve parolası
herkese açıktır; bu anahtar güvenli bir üretim sırrı değildir. Mevcut kurulumların üzerine
güncelleme yapılabilmesi için varsayılan derleme hâlâ bu legacy anahtarı kullanır. Yeni ve
güvenli bir dağıtım hattında anahtar ile parolaları repoya koymadan ver:

```bash
KYVORA_KEYSTORE=/gizli/release.jks \
KYVORA_KEY_ALIAS=release \
KYVORA_STOREPASS='...' \
KYVORA_KEYPASS='...' \
./build.sh
```

Yeni anahtarla imzalanan APK eski imzanın üzerine doğrudan kurulamaz. Paket/imza geçişi ve
mevcut kullanıcıların güncelleme yolu yayınlanmadan önce ayrıca planlanmalıdır.

### Sürüm numarasını yükseltmek

`build.sh` içindeki iki satırı değiştir, sonra derle:

```bash
--version-code 15 --version-name 1.1
```

`version-code` her yayında **artmalı** (Android güncellemeyi buna göre kabul eder).

### Sık yapılan değişiklikler

- **Metin / çeviri:** `app/index.template.html` içindeki `STR = { en: {...}, tr: {...}, ... }`
  tablosu. 16 dil × 242 anahtar; yeni anahtar eklerken **hepsine** ekle, yoksa ekranda boş görünür.
- **Arayüz rengi / tema:** aynı dosyada `THEMES` nesnesi ve CSS değişkenleri (`--accent` vb.).
- **Arama davranışı:** `handleCallSignal`, `makePC`, `keepCallAudioAlive` fonksiyonları.
- **Arka plan / servis:** `android/AOSP/java/com/docmind/kyvora/CallService.java` (arama) ve `RoomService.java` (oda hostluğu).
- **Test etmeden yayınlama:** değişikliği `app/index.template.html` içinde yap, derlemeden önce
  tarayıcıda aç (dosya tek başına çalışır) — sunucu gerekmez, iki sekme ile iki kullanıcı olursun.

### Relay (opsiyonel kendi sunucun)

```bash
cd server && npm ci && npm start          # varsayılan port 8787
```

Uygulama varsayılan olarak **Auto** modunda genel broker'ları kullanır; kendi relay'ini
Ayarlar'dan veya derlemeye gömerken adres vererek kullanabilirsin. Detay: aşağıdaki
"Kendi relay'ini kurmak" bölümü.

## Üyelik açıkları kapatıldı (sürüm 1.0.0 güncellemesi)

### Bildirilen sorun
"Kullanıcı odadan ayrıldı ve tekrar girdi; eski çıktığı isim ve hesap kalıyor,
böylece odaya spam atabiliyor."

### Kök neden (ölçülerek doğrulandı)
1. **Ayrılma mesajı kayboluyordu.** `btnLeave` MQTT paketini gönderdikten hemen
   sonra bağlantıyı kapatıyordu; QoS 0 olduğu için paket genelde hiç çıkmıyordu ya
   da kayboluyordu. Odada **hayalet kayıt** kalıyordu.
2. **Roster senkronizasyonu tek yönlüydü.** `mstate` (tam liste) yalnızca *ekleme*
   yapıyordu; bir üyenin listeden silindiği asla yayılmıyordu.
3. **Kimlik yeniden kullanılabiliyordu.** `S.memberId` yalnızca ilk açılışta
   üretiliyordu; aynı sekmede tekrar girince **eski kimlik** geri geliyordu.
4. **Eski kimlik hâlâ mesaj atabiliyordu.** Mesaj alıcısı göndereni odada olup
   olmadığını kontrol etmiyordu → odadan çıkan kişi eski kimliğiyle **spam** atabiliyordu.

Ölçüm (önce): B ayrıldı → A'da üye sayısı 2 kaldı (hayalet) · tekrar girişte yeni kimlik
ama eski kayıt silinmedi · eski kimlikle 20 mesaj → hepsi A'ya ulaştı.

### Yapılanlar
- **Ayrılma/atılma mesajı 3 kez gönderiliyor**, bağlantı 650 ms sonra kapatılıyor.
- **`forgetMember()`**: tek noktadan tam temizlik — roster, isim önbelleği, yazıyor
  göstergesi, o üyeye ait sohbet balonları, bekleyen onay isteği.
- **Tam senkron artık iki yönlü**: host'un listesinde olmayan üye herkeste siliniyor.
- **Her girişte yeni kimlik** üretiliyor; **`A.gone`** listesi ayrılan kimliğin geri
  dönmesini engelliyor (yeni sekme/kopya dahil).
- **Mesaj / yazıyor / arama sinyalleri** artık yalnızca odada kaydı olan kimliklerden
  kabul ediliyor → yabancı veya ayrılmış kimlik spam atamıyor.
- **Kalıcı atma**: atılan kişinin ismi SHA-256 ile etiketlenip (`nameTag`) yasaklanıyor;
  aynı isimle **yeni hesapla** gelse bile odaya alınmıyor, sessizce reddediliyor.
- **Tek dokunuşla atma**: onay penceresi kaldırıldı. İlk dokunuş düğmeyi "AT"
  durumuna geçirir, 2,6 saniye içindeki ikinci dokunuş atar (yanlış basmaya karşı).
- **Onaylı katılım akışı yeniden yazıldı**: onay KAPALIyken host otomatik izin verir,
  AÇIKken onay ekranı düşer. Katılan taraf artık ayar paketini beklemek zorunda değil
  (yarış koşulu kökten kalktı).

### Doğrulama
| Test | Sonuç |
|---|---|
| 5 kez çık–gir döngüsü | ✓ her çıkışta üye 2→1, hayalet yok |
| Ayrılan kimlikle mesaj (saldırı) | ✓ engellendi, balon oluşmadı |
| Odaya hiç girmemiş kimlikle mesaj | ✓ engellendi, roster'e eklenmedi |
| Normal üye mesajı (kontrol) | ✓ geçiyor (filtre fazla katı değil) |
| 20 spam mesaj | ✓ tek üye kaydı, şeritte tekrar yok |
| Atılan kişi aynı isimle yeni hesapla | ✓ engellendi, sessiz ret |
| Atma düğmesi (2 dokunuş) | ✓ atıldı, oturum kapandı, A'da 1 üye |
| Onaylı katılım / oda ayarları / arama / dil | ✓ regresyon temiz |

**APK:** 325.134 bayt · versionCode 11 · versionName **1.0.0** · imza v1+v2+v3.

## Ekran görüntüsü / kayıt engeli düzeltildi

### Bildirilen sorun
"Ekran kaydedici ve ekran görüntüsü almayı kapattık ama ne normal çalışıyor ne de odada."

### Kök neden — üç ayrı hata
1. **Ana ekranda kilit hiç açılmıyordu.** `setSecure(false)` yalnızca oda terk
   edilirken çağrılıyordu; uygulama açılışında ekran kilidi **kapalı** başlıyordu (yanlış)
   ve `onPause` her seferinde `FLAG_SECURE` ekliyordu. Sonuç: ana ekranda ekran
   görüntüsü alınamıyor.
2. **Odada kilit bazen uygulanmıyordu.** `applySecure()` sohbet ekranı henüz
   `active` olmadan çağrılıyordu.
3. **Ayar kalıcı değildi.** `boot()` içinde `ROOM_SET.secure = PREF.secure` yazıldığı
   için kullanıcı kilidi kapatsa bile **her açılışta geri açılıyordu**. Yani ayar
   "kapatıldı" görünse de uygulanmıyordu.

### Yapılanlar
**JS**
- `nativeSetSecure` artık kilidi **yalnızca sohbet ekranı görünürken** uygular
  (`roomVisible()`); ekran gizliyken pencere ayarına hiç dokunulmaz.
- `applySecure()` ekran hazır değilse bir sonraki karede yeniden dener; odaya girişte
  60 ms sonra bir kez daha uygulanır.
- `reapplySecure()` görünürlük değişiminde kilidi tazeler.
- **Ayar kalıcı**: `kyvora_room_secure` / `kyvora_room_approve` anahtarları eklendi.
  Kapatılan kilit uygulama yeniden açıldığında **kapalı kalır**.
- Uygulama açılışında ve oda terk edilirken kilidin kapalı olduğu native tarafa
  açıkça bildirilir.

**Android**
- `secureWanted` alanı: `onPause` artık kilidi **körlemesine eklemiyor**, yalnızca
  oda ekranı açıkken uyguluyor.
- `onResume`: istenen durumu yeniden uygular (ekran dönüşünde bayrak kaybolmaz).
- `setSecure` sonrası `WebView.invalidate()` → pencere bayrağı anında etkili olur.
- Yeni köprü metodu `secureActive()`: JS gerçekten kilitli mi diye sorabiliyor.

### Doğrulama (native köprü taklit edilerek ölçüldü)
| Adım | Beklenen | Sonuç |
|---|---|---|
| Ana ekran | kilit açık (görüntü alınabilir) | ✓ `setSecure(false)` |
| Odaya giriş | kilit kapalı (görüntü engelli) | ✓ `setSecure(true)`, ekran oda |
| Odada ayarı kapat | kilit derhal kalkar | ✓ `false` |
| Uygulamayı kapat–aç | kapalı kalır | ✓ kayıtlı değer `false` |
| Kilidi açıp odaya giriş | kilit aktif | ✓ |
| Odadan çıkış | kilit kalkar | ✓ ana ekran |

**APK:** 325.134 bayt · versionCode 11 · versionName **1.0.0** · imza v1+v2+v3.

## Açılış sağlamlaştırıldı (startup hardening)

### Bildirilen sorun
"Açtığımızda çalışmıyor."

### Bulunan gerçek sorunlar
1. **Splash ekranında takılma riski** — disclaimer kabulünden sonra uygulama
   `screenSplash` ekranına geçiyordu ve orada bekleniyordu. Yavaş cihazda/düşük
   bellekte bu ekran kalıcı hale gelebiliyordu (hiçbir şey yapılamayan ekran).
2. **Sessiz hata** — `boot()` içinde bir hata olursa hiçbir şey gösterilmiyordu;
   kullanıcı boş/bozuk ekranla kalıyordu, sebebi görünmüyordu.
3. **Sonsuz spinner** — internet yokken "Oda Aç" sonsuza kadar dönüyordu,
   ne hata ne sonuç geliyordu.
4. **Oda kurma 12 saniye sürüyordu** — ilk açılışta tüm broker bağlantıları
   bekleniyordu; kullanıcı bunu "dondu" olarak görüyordu.
5. **Eski WebView'da sessiz bozulma** — Chrome < 55 (async/await desteklemez)
   cihazlarda uygulama hiç açılmıyordu ve sebep yazmıyordu.

### Yapılanlar
- **Splash kaldırıldı**: disclaimer → doğrudan ana ekran. Takılma riski sıfır.
- **Açılış koruması**: `boot()` hata verse bile ekranda kırmızı hata metni +
  "Reload" düğmesi görünür. Beyaz/boş ekran artık imkânsız.
- `window.onerror` ve `unhandledrejection` konsola yazılıyor (sessiz bozulma yok).
- **Oda kurma hızlandı**: bağlantı yoksa en fazla 6 sn beklenir, sonra net hata.
  Ölçüm: **12 sn → 4-6 sn**.
- **Katılma**: en fazla 8 sn, sonra "No internet connection" hatası (16 dilde).
- **Eski WebView kontrolü**: Chrome < 55 ise "Android System WebView'ı güncelle"
  uyarısı gösterilir.

### Zorlu koşul testleri
| Koşul | Sonuç |
|---|---|
| Taze kurulum, gerçek dokunuşlar | ✓ disclaimer → ana ekran → oda |
| Yavaş 3G (300 ms gecikme) | ✓ oda 8 sn'de kuruldu (takılma yok) |
| İnternet yok | ✓ "No internet connection" hatası |
| crypto.subtle yok (eski WebView) | ✓ anlaşılır hata mesajı |
| Yeniden açılış | ✓ disclaimer tekrar çıkmıyor, ana ekran hazır |

### Uçtan uca test: 16/16 geçti
ana ekran · boot hatası yok · oda kurma (6 sn) · oda ekranı · kilit durumu ·
B katıldı · 2 üye · mesaj gitti · atma düğmesi · B atıldı · 1 üye ·
atılan aynı isimle giremiyor · arama + ses akıyor · üye oda ayarlarını göremiyor ·
host görüyor · çıkışta kilit açılıyor.

**APK:** 325.134 bayt · versionCode 11 · versionName **1.0.0** · imza v1+v2+v3.

## Ekran görüntüsü/kayıt kilidi: kök neden ve gerçek çözüm

### Kullanıcı bildirimi
"Kayıt ve ekran görüntüsü almaya devam edebiliyorum."

### Neden hâlâ çalışıyordu (3 ayrı hata)
1. **`setSecure` sessizce kayboluyordu.** Köprü çağrısı bir kez yapılıyordu;
   pencere o an hazır değilse veya OEM cihaz bayrağı düşürüyorsa hiçbir şey
   olmuyordu ve **hiçbir yerde hata görünmüyordu**.
2. **`screen()` ekran değişiminde kilidi kaldırmıyordu.** Oda ekranından
   çıkıldığında bayrak kalabiliyordu (ana ekranda da kilit = "hem normal hem
   odada çalışmıyor" şikâyeti).
3. **`visNow()` tek bir bayrağa güveniyordu.** `__kyvoraVisible` yanlış kaldıysa
   kilit hiç uygulanmıyordu.

### Çözüm (savunma katmanlı)
- **`applySecureNow()`** — tek uygulama yolu: bayrağı ekler, **gerçekten oturduğunu
  `getAttributes().flags` ile doğrular**, oturmadıysa `setAttributes` ile zorlar.
  Ayrıca 120 ms ve 500 ms sonra yeniden dener.
- **JS doğrulama döngüsü** — `nativeSetSecure()` uygulandıktan sonra
  `secureActive()` köprüsüyle gerçek durum okunur; oturmadıysa 6 kez yeniden denenir.
- **`SecureWebView`** (yeni sınıf) — kilit açıkken `draw()`/`onDraw()` içerik
  çizmez. Pencere bayrağını atlayan kayıt uygulamalarına karşı ikinci kat.
  Kilit açıkken katman `LAYER_TYPE_SOFTWARE`'a alınır (Surface'e yazılmaz).
- **`screen()`** — oda ekranından her çıkışta kilit **anında** kaldırılır, yani
  ana ekranda görüntü almak her zaman serbest.
- **`visNow()`** — artık `document.hidden` / `visibilityState` esas alınır.
- **Görünür durum göstergesi** — oda ayarlarında canlı yazı:
  🔒 "Ekran görüntüsü/kayıt ENGELLİ" · ⚠️ "ENGELLİ DEĞİL".
  Kilit gerçekten oturmazsa uygulama **yalan söylemez**, açıkça uyarır.

### Doğrulama (native köprü taklidi ile, gerçek zamanlı bayrak)
| Durum | Beklenen | Sonuç |
|---|---|---|
| Ana ekran | serbest | ✓ `false` |
| Oda ekranı | kilitli | ✓ `true` (gerçek durum okundu) |
| Odada kapat | anında serbest | ✓ `false` + gösterge "ENGELLİ DEĞİL" |
| Odada aç | kilitli | ✓ `true` |
| Odadan çık | serbest | ✓ `false` |
| Yeniden açılış | serbest | ✓ `false` |
| Cihaz kilidi uygulamıyor | dürüst uyarı | ✓ "ENGELLİ DEĞİL" |
| Uygulama değil (tarayıcı) | uyarı | ✓ "Kyvora uygulamasında aç" |

## Atılan kişinin geri girişi (yan hata)
Test sırasında bulundu: atılan kişi **host'un listesine girmiyordu ama kendi
ekranında odaya girmiş gibi görünüyordu** (sessiz ret + host cevabı yok).
- Host artık atılmış isme **açık red** gönderir (`mknockres ok:false banned:1`).
- Katılan taraf host'un kendisini **gerçekten gördüğünü** doğrular; görmüyorsa
  odaya girmez, "Host seni odaya almadı" mesajı görür (16 dilde).
- Atılanlar listesi artık roster ile taşınır (yeniden bağlanan cihaz unutmaz).

## ODA AÇMA: 6 saniye → 0,1 saniye

### Kök neden
Oda açma **hiçbir zaman ağ beklemiyordu** ama ağ bekletiliyordu: uygulama üç
halka açık MQTT sunucusuna bağlanmayı deniyor ve **üçünün hepsi** cevap verene
kadar bekliyordu. Bu sunucular Türkiye'den sık sık yavaş/erişilemez olduğu için
"Oda Aç" ekranı saniyelerce dönüyor, bazen hiç açılmıyordu.

### Çözüm
- **Oda açma artık ağı beklemiyor.** Oda kodu ve şifreleme (21 ms) yerelde
  hesaplanır, oda **anında** hazır olur; ağ bağlantısı arkada kurulur.
  Bağlantı gelince oda otomatik olarak yeniden duyurulur (kimse kaçırmaz).
- **İlk başarılı sunucu yeterli.** Önceden üçü de bekleniyordu; artık biri
  bağlanınca devam edilir. Bağlantı yolu 3'ten **5'e** çıkarıldı
  (emqx 8084 + 8083, hivemq, mosquitto, eclipse).
- **Son çalışan sunucu hatırlanır** (`kyvora_broker`): sonraki açılışlar daha hızlı.
- **Oda içinde bağlantı uyarısı:** bağlantı yoksa kırmızı şerit çıkar
  ("Bağlantı yok — mesajlar gitmiyor") ve **Tekrar dene** düğmesi tek dokunuşla
  yeniden bağlanır. Eskiden bu durum sessizdi; kullanıcı "her şey bozuk" görüyordu.
- **Katılma** bağlantı olmadan denenmez: bağlantı yoksa ya da kod yanlışsa
  ~10 sn içinde net hata verir ("İnternet yok" / "Bu kodla oda yok").

### Ölçüm (APK içindeki dosyayla)
| İşlem | Önce | Sonra |
|---|---|---|
| Oda açma | 6 000 ms | **108 ms** |
| Katılma (geçerli kod) | 8-16 s | ~4 s |
| Katılma (yanlış kod) | belirsiz | 12,4 s + net hata |
| Katılma (internet yok) | belirsiz | 10,1 s + net hata |

## Bağlantı: internet üzerinden çalışır (aynı Wi-Fi ŞART DEĞİL)

**Önemli düzeltme:** Önceki sürümde LAN (aynı Wi-Fi) yolu ana yol gibi
sunulmuştu — bu yanlıştı. Artık:

- **Ana yol: internet.** İki kişi farklı şehirlerde, farklı ağlarda olsa da
  oda koduyla bağlanır. Oda açma ağı beklemez (anında), katılma internet
  üzerinden ~1 saniyede olur.
- **Bağlantı yolları 8'e çıkarıldı** (hem `wss` hem `ws`, 4 farklı sağlayıcı):
  ilk cevap veren yeterli. Zaman aşımı 10 sn → **6 sn**.
- **LAN artık yalnızca isteğe bağlı hızlandırıcı.** Aynı Wi-Fi'daysanız oda
  ekranında doğrudan adres görünür ve katılırken "Wi-Fi" bağlantısına
  dokunarak yazabilirsiniz. **Zorunlu değil, varsayılan kapalı.**

### LAN (isteğe bağlı, aynı ağdaysanız)

### Nasıl çalışır
1. **Oda Aç** → telefon aynı Wi-Fi ağında küçük bir köprü açar
   (`LanHub.java`, port **8791**). Hiçbir dış sunucuya bağlanılmaz.
2. Ekranda **Wi-Fi adresi** görünür: `192.168.1.34:8791`
   (kart başlığı: "Aynı Wi-Fi (sunucu yok)").
3. Katılan kişi **oda kodunu** ve (isteğe bağlı) **Wi-Fi adresini** yazar →
   doğrudan host telefonuna bağlanır. **İnternet gerekmez.**
4. Mesajlar uçtan uca şifreli kalır (anahtar yalnızca oda kodundan türetilir);
   köprü yalnızca şifreli metni taşır, okuyamaz.

### Yedek yollar (otomatik)
- LAN yoksa (Wi-Fi kapalı / farklı ağ) oda yine **anında** açılır ve
  internet köprüsü (5 sunucu) arkada denenir.
- Oda içinde bağlantı yoksa kırmızı şerit: **"Bağlantı yok — mesajlar gitmiyor"**
  + **Tekrar dene**; ayrıca kendi kendine 5 sn'de bir yeniden bağlanmayı dener.
- Şeride dokununca **Bağlantı durumu** penceresi açılır: hangi sunucu kaç ms'de
  cevap verdi, hangisi neden başarısız oldu, WebView sürümü.

### Ölçüm — internet TAMAMEN kapalıyken (LAN)
| Adım | Sonuç |
|---|---|
| Oda açma | **75 ms** |
| Katılma (LAN adresiyle) | **1,0 s** |
| A→B mesaj | ✓ |
| B→A mesaj | ✓ |
| Üye sayısı | ✓ 2 |

## SİYAH EKRAN düzeltmesi ("Enter Room'a basıyorum, siyah ekran")

### Kök neden (3 ayrı hata — hepsi native tarafta)
1. **`SecureWebView.draw()` içerik çizmiyordu.** Kilit açıkken siyah dikdörtgen
   çiziyordu. Kilit odaya girince devreye girdiği için "Enter Room"a basınca
   ekran **dümdüz siyah** oluyordu. WebView'in kendi çizimini engellemek zaten
   yanlış bir yöntemdi: kaldırıldı.
2. **`LAYER_TYPE_SOFTWARE`** katmanı odaya girince zorla açılıyordu. Bazı
   cihazlarda yazılım katmanı + WebView = siyah ekran. Tamamen kaldırıldı;
   donanım hızlandırma hep açık.
3. **`FLAG_SECURE` eklendiği anda** bazı OEM cihazlarda WebView siyah kalıyor.
   Artık bayrak değiştikten sonra WebView bir kare görünmez yapılıp geri
   açılıyor (`refreshWebView()`), cizim geri geliyor.

### Ek güvenceler
- **Siyah ekran bekçisi:** uygulama açıldıktan 2,5 sn sonra hâlâ hiç çizim
  olmadıysa katman otomatik değiştirilip yeniden çizilir.
- **Render çökmesi** (`onRenderProcessGone`): artık siyah ekran değil,
  "The app's renderer crashed. Reopening…" mesajı + otomatik yeniden yükleme.
- **Sayfa yüklenemezse** okunur hata + **Reload** düğmesi.

### Doğrulama — her ekran gerçekten görünüyor mu?
| Ekran | Boyut | Opaklık | Metin | Öğe |
|---|---|---|---|---|
| Ana ekran | 390×844 | 1 | 520 | 3 |
| **Enter Room → Odaya Gir** | 390×844 | 1 | 111 | 5 |
| Oda Aç | 390×844 | 1 | 319 | 4 |
| Oda kodu | 390×844 | 1 | 161 | 4 |
| **Oda (sohbet)** | 390×844 | 1 | 252 | 7 |

Uçtan uca 16/16 · ekran kilidi 3/3 · 16 dil ✓ · JS hatası yok.

## Titreme / kararma düzeltmesi ("yazılar gidip geliyor, siyah oluyor")

### Kök neden (4 ayrı hata)
1. **`refreshWebView()`** — kilit uygulanınca WebView'i 60 ms **görünmez**
   yapıp geri açıyordum. Ekranın bir kare kaybolması = gözle görülen titreme.
   Tamamen kaldırıldı.
2. **Siyah ekran bekçisi** — 2,5 sn sonra `LAYER_TYPE_SOFTWARE`'a geçip 1,2 sn
   sonra geri dönüyordu. Her geçiş tüm WebView'in yeniden çizilmesi demek.
   Kaldırıldı (donanım hızlandırma sabit).
3. **Ekran geçiş animasyonu** (`animation:in .22s`) — her ekran açılışında
   **tüm sayfa** yeniden çiziliyor, opaklık 0→1 oynuyordu. Ölçümde 60 karede
   2 bozuk kare yakalandı. Kaldırıldı. Mesaj balonu animasyonu da kaldırıldı.
4. **Gereksiz `setSecure` çağrıları** — odaya girerken 4 ayrı zamanlayıcı
   (60/400/900/2000 ms) ve 6 tekrarlı doğrulama döngüsü pencereye sürekli
   dokunuyordu. Artık: **2 çağrı**, biri girişte biri doğrulama için.
   `applySecureNow()` ayrıca bayrak **zaten istenen durumdaysa pencereye hiç
   dokunmuyor**.

### Ölçüm — 60 ms'de bir örnekleme
| Ekran | Bozuk kare | Metin sıçraması |
|---|---|---|
| Ana ekran (1,5 sn) | **0** | 0 |
| Odaya Gir (1,5 sn) | **0** | 0 |
| Oda kodu (1,5 sn) | **0** | 0 |
| **Oda ekranı (8 sn)** | **0** | 0 |
| Mesaj sonrası (3 sn) | **0** | 0 |
| Ayarlar açık (1,5 sn) | **0** | 0 |
| Kilit kapatıldı (3 sn) | **0** | 0 |
| Kilit açıldı (3 sn) | **0** | 0 |

Toplam native çağrı: **10** (önce: her girişte 4+ tekrar).

## Üye düşmesi / "odaya sokmuyor" düzeltmesi

### Kök neden
1. **Sessizlik = atılma.** 90 sn kalp atışı gelmezse üye "çevrimdışı" sayılıyor,
   **10 dakika** sonra listeden **tamamen siliniyordu**. Telefon kısa süre uykuya
   girince / ağ değiştirince kişi "atıldı" gibi görünüyordu.
2. **Kendini geri koyma yoktu.** Kişi kendi listesinden düşmüşse bir daha
   eklemiyordu → "beni içeri sokmuyor".
3. **Host devri 12 saniyeydi.** İki kişi aynı anda kendini host ilan edip
   listeyi birbirine karıştırabiliyordu.
4. **Katılma tek denemeydi.** Ağ bir saniye aksarsa kullanıcı tekrar tekrar
   "Katıl"a basmak zorunda kalıyordu.

### Düzeltmeler
- **Kimse sessizlik yüzünden atılmaz.** Üye yalnızca **kendisi ayrılırsa** veya
  **host atarsa** çıkar. 10 dakika sessizlik → yalnızca "çevrimdışı" (gri).
  Listedeki "silinme" süresi 10 dk → **1 saat**.
- **Kendini onarma:** kişi kendi listesinde yoksa **sessizce geri ekler** ve
  `mjoin(rejoin)` yayınlar — "atılmış" görüntüsü oluşmaz.
- **Host devri 12 sn → 45 sn.** İki kişi aynı anda host olup listeyi bozamaz.
- **Katılma otomatik tekrar:** 5 deneme, aralarda "Yeniden deneniyor (2/5)…"
  yazar. Kullanıcı basmaya devam etmek zorunda kalmaz.

### Doğrulama
| Test | Sonuç |
|---|---|
| 4 kişi odaya girdi, 20 sn izlendi | ✓ kimse düşmedi, üye=4 sabit |
| **10 dakika sessiz üye** (telefon uyudu) | ✓ listede kaldı, çevrimiçi, atılmadı |
| Aynı anda 2 kişi katılma (yarış) | ✓ ikisi de girdi, üye=3 |
| Aynı isimle 2 kişi | ✓ ikisi de girdi (karışmadı) |
| Çıkıp tekrar girme (2 tur) | ✓ her turda girdi |
| Uçtan uca 16 test | ✓ 16/16 |
| Titreme (60 ms örnekleme) | ✓ bozuk kare 0 |
| 16 dil × 242 anahtar | ✓ |
