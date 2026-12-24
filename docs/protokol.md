# Feyluno Ekran Yansıtma Protokolü — v1.1.1

Durum: **v1.0 YAYIMLANDI** (9 Aralık 2026, proje sahibinin FAZ 3 kapı onayıyla). Bölüm 8'deki 4 açık
sorunun hepsi karara bağlandı. Bundan sonraki değişiklikler sürüm notuyla yapılır (bölüm 9).
Kodlanan ve gerçek cihazda denenen: bölüm 4 (hello ile rol bildiren iki bağlantı), 5 (kontrol mesajları),
6 (medya çerçevesi, Opus ses), 7 (gecikme ölçümü), TLS 1.3 + parmak izi, iki oynatma modu — telefon →
Grundig Google TV (docs/test-sonuclari/2026-12-09-faz3-google-tv.md). FAZ 4'te eklenen ve cihazda denenen:
keşif (bölüm 2), tek port + oturum belirteci, eşleşmiş cihaz listesi (3.5), PIN eşleşmesi (3.3,
docs/test-sonuclari/2026-12-12-faz4-adim5-pin-eslesmesi.md). QR eşleşmesi (3.2) yalnız `protocol-spec`te birim testli; uygulamalarda henüz yok.
Bu belge gönderici (`android-sender`) ile alıcının (`tv-receiver`) nasıl konuştuğunu tanımlar.
Değişiklikler önce burada yapılır, sonra koda yansıtılır.

## 1. Genel bakış

```
Gönderici (telefon/tablet)                     Alıcı (TV / tablet)
        |  1. Keşif: mDNS _feyluno._tcp  <-------- yayınlar
        |  2. Kontrol bağlantısı (TLS 1.3) ----------> eşleşme + oturum ayarları
        |  3. Medya bağlantısı  (TLS 1.3) ----------> H.264 görüntü + Opus ses
```

- İki cihaz aynı yerel ağda olmalı. Arada sunucu yok; görüntü internete çıkmaz.
- Tüm bağlantılar TLS 1.3 ile şifreli. Eşleşmemiş bir göndericiden hiçbir medya kabul edilmez.
- Tüm çok baytlı sayılar **big-endian** (ağ bayt sırası).
- Protokol sürümü: `1`. Sürümler uyuşmazsa bağlantı `error` ile kapatılır.

## 2. Keşif (mDNS / DNS-SD)

Alıcı, Android `NsdManager` ile şu servisi yayınlar:

| Alan | Değer |
|---|---|
| Servis tipi | `_feyluno._tcp` |
| Servis adı | Cihaz adı + kimliğin ilk 4 karakteri, örn. `Salon TV (3bfa)` (benzersiz olsun diye; aşağıya bakın) |
| Port | Alıcının dinlediği TCP portu. Gönderici portu buradan alır, sabit varsaymaz (alıcı şu an 47801 kullanıyor) |
| TXT `v` | Protokol sürümü, örn. `1` |
| TXT `id` | Alıcının kalıcı kimliği (UUID, ilk açılışta üretilir) |
| TXT `n` | Kullanıcının göreceği cihaz adı, örn. `Salon TV` (UTF-8, en fazla 63 bayt; v1.0.2) |
| TXT `ss` | İsteğe bağlı (v1.1.1). Yalnız `1` değeriyle ve yalnız TV ekran koruyucudayken yayınlanır. Alan yoksa veya değeri başkaysa: ekran koruyucuda değil ya da bilinmiyor |

Gönderici listede `n`'yi gösterir; `n` yoksa veya boşsa servis adını gösterir. Servis adı bilerek
benzersizdir: Android 14 aynı cihazdaki iki servisin adı aynıysa, türleri farklı olsa da kaydı sessizce
askıda bırakıyor (Grundig Google TV'de ölçüldü: TV'nin kumanda servisi `_androidtvremote2._tcp` cihaz
adıyla yayında). Gönderici servis adının biçimine güvenmez, yalnızca gösterim için kullanır.

**Ekran koruyucu ipucu (`ss`, v1.1.1):** alıcı, ekran koruyucu açılınca ve kapanınca kaydı silip yeni TXT ile
yeniden kaydeder (Grundig Google TV'de ölçüldü: gönderici değişikliği ~1–2 sn'de görür, "kayboldu" olayı gelmez).
Gönderici `ss=1` görürse "Yansıt"tan önce "TV ekran koruyucuda: kumandada Tamam (OK) tuşuna basın." uyarısını
gösterir. **Bilgi bayat kalabilir ve yalnız ipucudur:** ekran koruyucudayken alıcı süreci sistemce dondurulabilir;
ekran koruyucudan alıcı uygulamaya değil başka bir ekrana çıkılırsa (ölçüldü: ekran koruyucunun kendi ayar paneli)
süreç donmuş kalır, yayını sistem servisi sürdürdüğü için `ss=1` olarak kalır. Tersi de olabilir: alıcı kaydı
yenileyemeden dondurulursa `ss` hiç yayınlanmaz. Bu yüzden gönderici `ss`'ye göre hiçbir şeyi engellemez ("Yansıt"
her durumda etkin kalır); kesin durum bağlantıda `hello_ack.screensaver` ile, alıcı yanıt vermiyorsa el sıkışma
zaman aşımıyla anlaşılır.

Keşif yalnızca "kim var" bilgisini verir; güven kurmaz. Güven eşleşmeyle kurulur (bölüm 3).

## 3. Kimlik ve eşleşme

### 3.1 Cihaz kimliği
Her cihaz ilk açılışta bir **ECDSA P-256 anahtar çifti** ve kendinden imzalı sertifika üretir,
özel anahtarı Android Keystore'da saklar.
Sertifika adı `CN=Feyluno-Gonderici` / `CN=Feyluno-Alici` (yalnız bilgi; güven parmak izinden gelir). Cihazın parmak izi = sertifikanın SHA-256 özeti.

### 3.2 QR ile eşleşme (birincil yol)
Alıcı ekranında bir QR gösterilir. İçeriği:

```
feyluno://pair?v=1&id=<alıcı-id>&h=<ipv4>&p=<port>&fp=<alıcı-parmak-izi>&k=<tek-kullanımlık-anahtar>&n=<ad>
```

- `v`: protokol sürümü; farklıysa gönderici "uygulamayı güncelleyin" der. `id`: alıcı kimliği (bölüm 2).
  `h`: alıcının ondalık IPv4 adresi (DNS adı kabul edilmez). `p`: TLS portu. `fp`: alıcının parmak izi
  (64 küçük onaltılık). `n` (v1.0.4, isteğe bağlı): görünen ad, URL kodlu; gönderici eşleşmeyi bu adla kaydeder.
- `k`: 32 baytlık rastgele değer (base64url, dolgusuz). **Tek kullanımlık**, 5 dakika geçerli. Alıcıda yalnızca
  bellekte tutulur. Kullanılınca veya süresi dolunca alıcı ekrana yeni QR koyar. Yanlış kanıt anahtarı
  geçersiz kılmaz (256 bit tahminle bulunamaz; eski bir QR'ı okutan biri ekrandaki geçerli QR'ı bozmamalı).
- Gönderici QR'ı okur, `h:p`'ye bağlanır ve TLS'te **yalnızca** `fp` parmak izli sertifikayı kabul eder
  (sahte alıcıya karşı koruma; `k` yalnızca gerçek alıcıya gider).
- Akış: `hello(pairing=true)`, `hello_ack(paired=false)`, G→A `pair_request(method=qr, proof)`, A→G `pair_result`.
  Gönderici `pairing=true` gönderir (v1.0.9): alıcı bu cihazı zaten tanısa bile oturum açmaz, QR'ı denetler ve
  tüketir; böylece kullanılmış veya süresi dolmuş QR tanınan cihazda da reddedilir (PIN yoluyla aynı).
  `proof` = HMAC-SHA256(`k`, "Feyluno QR eslesme v1|" ‖ gönderici parmak izi ‖ "|" ‖ alıcı parmak izi),
  base64. Parmak izleri her tarafın TLS'te gördüğü değerlerdir. Kanıt tutmazsa (süresi dolmuş, kullanılmış
  veya başka QR) `pair_result(ok=false, reason=qr_invalid)`; `proof` eksik/bozuksa `reason=invalid`.
- Başarılı olursa alıcı göndericiyi kaydeder, ardından `pair_result(ok=true)` gönderir; gönderici de alıcıyı
  kaydeder (bölüm 3.5). Alıcı bağlantıyı kapatır, gönderici bölüm 3.4'teki gibi yeniden bağlanır.
- QR telefonun kendi kamera uygulamasıyla da okunabilir (v1.0.5). Bu durumda sistem göndericiyi
  `feyluno://pair?...` bağlantısıyla açar. Gönderici eşleşmeyi **kendiliğinden başlatmaz**: önce
  "[TV adı] ile eşleşilsin mi?" diye sorar; onaydan sonra eşleşir, yansıtmayı kendiliğinden başlatmaz.
  Bağlantı metni anahtar içerir, loglanmaz. Lansmandan önce doğrulanmış https bağlantısına (Android App Link)
  taşınacak (docs/yapilacaklar.md).
- Ekrandaki QR, süresi dolmadan 15 sn önce yenilenir; eski anahtar kendi 5 dakikası dolana kadar geçerli ve
  tek kullanımlık kalır (v1.0.5). Böylece kullanıcı tararken QR'ın süresi dolmaz.
- QR'daki içerik kameradan gelir ve güvenilmez: bizim biçimimize uymayan, alanı eksik veya bozuk QR reddedilir.
  Kod: `protocol-spec/.../pairing/QrPayload.kt` (biçim) ve `QrPairing.kt` (anahtar, kanıt, mesaj sırası).
- Kamera izni yalnızca kullanıcı göndericide "QR tara"ya bastığında istenir. İzin reddedilirse veya
  kamera yoksa PIN yolu (3.3) kullanılır; PIN yolu kamera izninden bağımsız çalışmak zorundadır.

### 3.3 PIN ile eşleşme (yedek yol — kamera yoksa veya kamera izni verilmediyse)
Alıcı 6 haneli PIN gösterir, kullanıcı göndericiye yazar.

> **Güvenlik notu:** 6 haneli PIN yalnızca 1.000.000 olasılık demektir. PIN'i doğrudan göndermek
> veya özetini göndermek, araya giren birinin PIN'i çevrimdışı tahmin etmesine izin verir.
> Bu yüzden PIN yolu bir **PAKE** (parola ile doğrulanmış anahtar değişimi) ile yapılır.
> Ek olarak: PIN başına en fazla 3 deneme, sonra yeni PIN ve artan bekleme süresi (v1.0.10).

Akış (kontrol bağlantısının TLS'i içinde; o anda karşı tarafın parmak izi henüz "eşleşmiş" değildir).
Eşleşme bağlantısında gönderici alıcının sertifikasını henüz bilmez, TLS'te her sertifikayı kabul eder.
Güven 4. adımdaki onaydan gelir: iki taraf da TLS'te gördüğü parmak izlerini onaya katar.

0. G→A `hello(pairing=true)`, A→G `hello_ack(paired=false)` (alıcı bu cihazı zaten tanısa bile; v1.0.8). Gönderici eşleşmek istiyorsa G→A `pair_request(method=pin)`
   gönderir, `proof` yoktur. PIN yolu kilitliyse (aşağıda, v1.0.10) alıcı PIN göstermeden
   `pair_result(ok=false, reason=locked, retryAfterSec=n)` gönderir. Başka bir eşleşme sürüyorsa `pair_result(ok=false, reason=busy)`
   gönderir. Değilse PIN'i ekranda gösterir ve kullanıcının PIN'i yazmasını bekler (en fazla 2 dk).
1. G→A `pake(round=1)`, A→G `pake(round=1)`: J-PAKE 1. tur.
2. G→A `pake(round=2)`, A→G `pake(round=2)`: J-PAKE 2. tur.
3. G→A `pake_confirm`: gönderici onayı. Alıcı doğrular. Yanlışsa deneme sayacı artar ve alıcı
   `pair_result(ok=false, reason=wrong_pin, attemptsLeft=n)` ya da 3. yanlışta `reason=pin_renewed, retryAfterSec=n` gönderir.
4. A→G `pake_confirm`: alıcı onayı. Alıcı göndericiyi kaydeder, ardından `pair_result(ok=true)` gönderir.
   Gönderici alıcının onayını doğrularsa alıcının parmak izini kaydeder.
5. Alıcı bağlantıyı kapatır. Gönderici yeni (artık sabitlenmiş parmak izli) bir bağlantıyla bölüm 3.4'teki
   gibi bağlanır.

Bozuk J-PAKE verisi `reason=invalid` ile reddedilir ve deneme sayılmaz, çünkü PIN tahmini içermez.
Her bağlantıda tek deneme yapılır. Kod: `protocol-spec/.../pairing/PinExchange.kt` (mesaj sırası) ve
`PinGate.kt` (PIN, deneme sayacı).

- **PIN:** Alıcıda yalnızca bellekte tutulur. İlk istendiğinde üretilir ve 5 dakika geçerlidir.
  3 yanlış denemeden sonra yeni PIN üretilir; doğru denemeden sonra silinir. Ekranda yalnızca bir
  gönderici PIN beklerken görünür.

- **Artan bekleme (v1.0.10; lansman öncesi şart, proje sahibinin 12 Aralık 2026 kararı):** deneme hakkı her
  bittiğinde PIN yolu kilitlenir: 1. kez 30 sn, 2. kez 1 dk, sonraki her seferde 5 dk. Kilitliyken PIN gösterilmez
  ve denenemez (`reason=locked`); TV ekranında "Çok fazla yanlış PIN denemesi" ve kalan süre görünür. Doğru PIN'de
  veya 1 saat yanlış deneme olmazsa sayaç sıfırlanır. Kilit herkes için ortaktır, böylece saldırgan kimlik
  değiştirerek kilidi aşamaz. Bunun bedeli: saldırı sürerken gerçek kullanıcı da PIN'le bekler. QR yolu kilitten
  etkilenmez (256 bitlik tek kullanımlık anahtar, ekranı görmek gerekir). Sonuç: kilitler dolunca 5 dakikada 3
  tahmin; 10⁶ olasılığın yarısını denemek ~1,6 yıl sürer.

- **J-PAKE taraf kimlikleri:** `feyluno-sender`, `feyluno-receiver`.
- **PAKE:** J-PAKE (RFC 8236), NIST 3072 bit asal mertebeli grup, SHA-256; Bouncy Castle
  (`org.bouncycastle:bcprov-jdk18on`). Kod: `protocol-spec/.../pairing/PinPairing.kt`.
- **Anahtar:** SHA-256("Feyluno PIN eslesme v1" ‖ 0 ‖ J-PAKE anahtar malzemesi (384 bayt)
  ‖ gönderici parmak izi ‖ "|" ‖ alıcı parmak izi). Onay = HMAC-SHA256(anahtar, "confirm:<rol kimliği>").
- **Ortadaki adam:** parmak izleri her tarafın TLS'te GÖRDÜĞÜ değerlerdir. Araya giren biri J-PAKE
  mesajlarını olduğu gibi aktarsa bile iki taraf farklı parmak izleri gördüğü için onaylar tutmaz.

### 3.4 Sonraki bağlantılar
Eşleşmiş cihazlar karşılıklı TLS (mTLS) ile bağlanır; her iki taraf da karşının parmak izini
kayıtlı listede arar. Listede yoksa bağlantı reddedilir.

### 3.5 Yerel kayıt (proje sahibinin 9 Aralık 2026 kararı)
- **Gizli anahtarlar yalnızca Android Keystore'da:** cihazın TLS özel anahtarı (3.1) Keystore'dan
  hiç çıkmaz. QR'daki tek kullanımlık `k` ve PIN yalnızca bellekte tutulur, diske yazılmaz.
- **DataStore'da yalnızca gizli olmayan bilgiler:** eşleşmiş cihazın adı, sertifika parmak izi (SHA-256),
  eşleşme tarihi ve son bağlantı anı. Parmak izi gizli değildir (TLS'te zaten açıkça görünür); güven,
  karşı tarafın bu sertifikanın özel anahtarına sahip olduğunun TLS'te kanıtlanmasından gelir.
- Gönderici, eşleştiği TV'nin cihaz kimliğini (mDNS TXT `id`, bölüm 2) de kaydedebilir. Kimlik zaten
  yayında açıkça görünür, gizli değildir; keşifte bulunan TV'yi kayıtla eşlemek için kullanılır.
- **Bağlantı geçmişi en fazla 50 kayıt:** yeni kayıt eklenince en eskisi silinir. Kayıt: karşı tarafın adı,
  parmak izi, bağlantı anı. Yalnızca başarılı (eşleşmiş) bağlantılar yazılır.
- Biçim: uygulama verisinde `files/datastore/eslesmeler.json` (DataStore), içerik `PairingRecords`
  (`protocol-spec/.../pairing/PairingRecords.kt`). Dosya bozuksa boş kayıtla değiştirilir: kimse eşleşmiş
  sayılmaz, yeniden eşleşme gerekir. Elle eklenmiş geçersiz parmak izleri okunurken ayıklanır.
- Analitik yok; kayıtlar cihazdan çıkmaz. Uygulama verisi silinince eşleşmeler de silinir (yeniden eşleşme gerekir).

**Ekran koruyucu ve PIN (v1.1.0):** TV ekran koruyucudayken PIN görünmez. `hello_ack.screensaver=true` ise gönderici
PIN penceresinde uyarı gösterir; uyarı açıkken 2 sn'de bir yalnız `hello(pairing=true)` / `hello_ack` ile durumu
sorar (`pair_request` göndermez, bağlantıyı kapatır).

## 4. Bağlantılar

Alıcı tek bir TCP portunda dinler. Her yeni TLS bağlantısının ilk mesajı `hello`'dur ve bağlantının
rolünü (`control` veya `media`) belirtir.

| Bağlantı | Ne taşır | Biçim |
|---|---|---|
| Kontrol | Eşleşme, oturum ayarları, ping, anahtar kare isteği | Uzunluk önekli JSON (bölüm 5) |
| Medya | Görüntü ve ses paketleri | İkili çerçeveler (bölüm 6) |

Kontrol ve medyanın ayrı bağlantılarda olmasının nedeni: büyük bir görüntü karesi gönderilirken
"dur" veya "anahtar kare gönder" gibi komutların beklememesi.

**Oturum belirteci (v1.0.6):** `start_ack`'teki `session` medya bağlantısını kontrol bağlantısına bağlar.
- Medya `hello`'su yalnızca açık kontrol oturumunun belirteciyle ve kontrol bağlantısıyla **aynı TLS
  parmak iziyle** kabul edilir.
- Belirteç **tek kullanımlıktır**: medya bağlanınca tüketilir, aynı belirteçle ikinci medya bağlantısı
  reddedilir.
- Belirteç **10 sn** içinde kullanılmazsa geçersiz olur; kontrol bağlantısı kapanınca veya yerine
  yenisi gelince de geçersiz olur.

**Yeniden bağlanma (v1.0.6):** bağlantılardan biri koparsa gönderici ikisini de kapatır ve baştan başlar:
- yeni TCP + TLS el sıkışması yapılır; alıcının parmak izi her seferinde yeniden doğrulanır;
- yeni `hello` gönderilir ve yeni belirteç alınır. Eski belirteç hiçbir zaman yeniden kullanılmaz.

Zamanlama:
- Denemeler arası en fazla 1 sn beklenir. Yerel ağ (Wi-Fi) yeniden gelirse hemen denenir.
- Wi-Fi yokken deneme yapılmaz; bağlantı mobil veriye kaydırılmaz.
- Alıcı saniyede bir `ping` gönderdiğinden, gönderici kontrol bağlantısında 4 sn hiçbir mesaj
  almazsa bağlantıyı kopmuş sayar.
- Eşleşmesi olmayan veya sürümü uyuşmayan alıcıya yeniden denenmez.

**Aynı anda tek gönderici (v1.0.7; proje sahibinin 12 Aralık 2026 kararı: son bağlanan kazanır).**
- Kontrol `hello`'sunda `takeover` alanı var. Yalnızca kullanıcının başlattığı bağlantıda ("Yakalamayı başlat", "Yeniden bağlan") `true` olur; ilk oturum açılınca gönderici bunu `false` yapar.
- Alıcıda başka bir cihaz yansıtırken:
  - `takeover=true` gelirse yeni cihaz devralır; eski cihaza `replaced(by=yeni cihazın adı)` gönderilir;
  - `takeover=false` gelirse (otomatik yeniden deneme) yeni bağlantıya `hello_ack`'ten sonra `replaced(by=etkin cihazın adı)` gönderilir ve bağlantı kapatılır.
- `replaced` alan gönderici kendiliğinden yeniden bağlanmaz ve ekranı yakalamayı durdurur. Yalnızca kullanıcı yeniden başlatabilir.
- Aynı cihazın (aynı parmak izi) yeni bağlantısı, `takeover` ne olursa olsun, eskisinin yerini sessizce alır (kendi yeniden bağlanması).
- Alıcı göndericiden 4 sn hiç mesaj (`pong`) almazsa kontrol bağlantısını kapatır. Haber vermeden kaybolan cihaz alıcıyı meşgul tutmaz.
- `replaced` gönderilen bağlantı hemen kapatılmaz: karşı taraf kapatana dek, en fazla 2 sn beklenir. Hemen kapatmak, okunmamış veri yüzünden RST gönderip mesajı yok edebilir.

Böylece otomatik denemeler başka bir cihazı hiçbir zaman düşüremez; iki cihazın birbirini sürekli düşürdüğü döngü oluşamaz.

## 5. Kontrol kanalı

### 5.1 Çerçeve biçimi
```
[uzunluk: u32][JSON gövdesi: UTF-8, `uzunluk` bayt]
```
En fazla 64 KiB. Her mesajda `"t"` (tip) alanı bulunur.

### 5.2 Mesajlar

| `t` | Yön | Alanlar | Açıklama |
|---|---|---|---|
| `hello` | G→A | `v`, `role`, `deviceName`, `session` (medya için) | İlk mesaj |
| `hello_ack` | A→G | `v`, `paired` (bool), `screensaver` (bool, v1.1.0; yoksa `false`) | Eşleşmiş mi? TV ekran koruyucuda mı? |
| `pair_request` | G→A | `method` (`qr`/`pin`), `proof` (yalnız QR) | QR yolunda `proof` (bölüm 3.2); PIN yolunda yok (bölüm 3.3) |
| `pake` | iki yön | `round` (1/2), `data` (base64) | PIN eşleşmesi J-PAKE turu (bölüm 3.3) |
| `pake_confirm` | iki yön | `tag` (base64, 32 bayt) | PIN eşleşmesi anahtar onayı; önce gönderici |
| `pair_result` | A→G | `ok`, `reason`, `attemptsLeft`, `retryAfterSec` | `reason`: `wrong_pin`, `pin_renewed`, `locked`, `busy`, `invalid`, `qr_invalid`; `attemptsLeft` yalnız `wrong_pin`'de; `retryAfterSec` (v1.0.10) `pin_renewed` ve `locked`'da. Ardından alıcı bağlantıyı kapatır |
| `start` | G→A | `width`, `height`, `fps`, `bitrate`, `audio` (bool) | Oturum başlat; A yanıtında `session` token döner |
| `start_ack` | A→G | `session` | Medya bağlantısı bu token ile açılır |
| `stop` | iki yön | `reason` | Oturumu kapat |
| `replaced` | A→G | `by` (cihaz adı) | Yansıtmayı başka cihaz devraldı (veya alıcı onunla meşgul); gönderici yeniden denemez (v1.0.7) |
| `keyframe` | A→G | — | Alıcı kod çözmeyi kaybetti, anahtar kare iste |
| `screensaver` | A→G | `active` (bool) | TV ekran koruyucuya girdi/çıktı; oturum sürerken (v1.1.0). Gönderici "kumandada bir tuşa basın" uyarısını gösterir veya kaldırır |
| `playback_mode` | G→A | `mode`: `film` \| `low_latency` | Oynatma modu (bölüm 8, soru 3). Kontrol bağlantısı kurulunca ve kullanıcı değiştirince gönderilir; gelmezse alıcı `film` uygular |
| `ping` | iki yön | `id`, `t0` (gönderenin gönderme anı, µs) | Gidiş-dönüş süresi ve saat farkı ölçümü |
| `pong` | iki yön | `id`, `t0` (ping'den aynen), `t1` (ping'i alma anı), `t2` (pong'u gönderme anı) | `t1`/`t2` yanıtlayanın saatinde, µs |
| `bitrate` | G→A | `bitrate` | Bilgi amaçlı; ağ kötüleşince düşürüldü |
| `error` | iki yön | `code`, `message` | Ardından bağlantı kapanır |

## 6. Medya kanalı

### 6.1 Çerçeve başlığı (16 bayt)
```
[tip: u8][bayraklar: u8][ayrılmış: u16][pts: i64, µs][uzunluk: u32][veri: `uzunluk` bayt]
```

| `tip` | Anlam | Veri |
|---|---|---|
| 1 | Görüntü yapılandırması | H.264 SPS + PPS (Annex-B) |
| 2 | Görüntü karesi | H.264 erişim birimi (Annex-B) |
| 3 | Ses yapılandırması | Opus kodlayıcısının yapılandırma tamponu (`BUFFER_FLAG_CODEC_CONFIG`, OpusHead) |
| 4 | Ses karesi | Ham Opus paketi (20 ms) |

- Bayrak bit 0: anahtar kare (yalnızca tip 2).
- `pts`: göndericinin monotonik saatinde yakalama anı (µs). Gecikme ölçümünde kullanılır.
- Tek çerçeve en fazla 8 MiB; aşılırsa bağlantı hatalı sayılır ve kapanır.
- Ayrılmış alan `0` gönderilir, alıcı yok sayar (ileride kullanım için).

### 6.2 Akış kuralları
- Gönderici önce tip 1 (ve ses açıksa tip 3), sonra ilk anahtar kareyi gönderir.
- Çözünürlük değişirse (ör. ekran döndü) yeni tip 1 + anahtar kare gönderilir.
- Alıcı yapılandırma gelmeden gelen kareleri atar.

### 6.3 Ses (v1'de sabit biçim)
- Opus, 48 kHz, stereo, 128 kbit/sn, 20 ms paket. Alıcı biçimi yapılandırmadan değil bu sabitten kurar.
- Kaynak: Android `AudioPlaybackCapture` (Android 10+). Yalnızca medya/oyun/tanımsız kullanımlı sesler;
  yakalamayı reddeden uygulamaların sesi gelmez (söz verilmez). Mikrofon kullanılmaz.
- Ses `pts`'si: o örneğin `AudioRecord.getTimestamp` ile hesaplanan yakalama anı (`System.nanoTime`
  saatinde, görüntüyle aynı saat). Kodlayıcının kendi çıkış pts'si kullanılmaz: `c2.android.opus.encoder`
  onu ilk girdinin pts'si + örnek sayısı olarak üretiyor ve gerçek zamandan ~100 ms saptığı ölçüldü.
- Gönderici 150 ms'den eski ses paketini sessizce atar. Alıcı çalma tamponunda 80 ms'den fazla ses
  birikirse yeni paketi atar (ağ takılmasından sonra gecikme kalıcı olarak büyümesin).
- Gönderici tarafında yakalanan parça ATILMAZ (kodlayıcının örnek sayacı kayar).
- **Alıcı, kod çözücünün çıkış pts'sini de kullanmaz.** `c2.android.opus.decoder` zamanı örnek sayarak üretiyor; atılan
  her paket 20 ms kaymaya yol açar. Alıcı, giren paketlerin pts'sini sırayla saklayıp çıkışa eşler.

## 7. Gecikme ölçümü (FAZ 3 kapısı için)

"Düşük gecikme" iddiası ancak ölçümle yapılır. Yöntem:
1. Kontrol kanalında `ping`/`pong` ile gidiş-dönüş süresi (RTT) ve iki cihaz saatleri arasındaki
   fark tahmin edilir (NTP'ye benzer: fark ≈ ((t1−t0)+(t2−t3))/2, RTT = (t3−t0)−(t2−t1);
   t3 = pong'un alındığı an). Birkaç örnekten en kısa RTT'li olan kullanılır. Ağ asimetrikse
   fark tahmininin hatası en fazla RTT/2'dir; sonuçlarla birlikte bu sınır da raporlanır.
2. Alıcı her kareyi ekrana verdiği anda `pts`'yi kendi saatine çevirir; fark = uçtan uca gecikme.
3. Sonuçlar `docs/test-sonuclari/` altına cihaz adı, ağ koşulu ve dağılımla (medyan, p95) yazılır.

Uygulama ayrıntıları (FAZ 3):
- Ping'i **alıcı** gönderir (önce 10 hızlı, sonra saniyede bir); son 10 örnekten en kısa RTT'li seçilir.
- Zaman damgaları her iki tarafta `System.nanoTime()` (CLOCK_MONOTONIC); kodlayıcının pts'si de bu saatte.
- Alıcı üç bölüm raporlar: toplam (gösterim − yakalama), ağ (alındı − yakalama), çözme (teslim − alındı).
- Gösterim anı kod çözücünün `OnFrameRenderedListener` bildiriminden alınır. Bazı kod çözücüler
  (ölçülen: `c2.mtk.avc.decoder`) geçersiz zaman bildirir; o zaman bildirimin geldiği an kullanılır ve
  sonuç "tahmini gösterim" olarak işaretlenir (alt sınır kabul edilir).
- Gönderici, yakalamadan 150 ms'den eski kareleri göndermeden atar ve anahtar kare ister
  (gecikme birikmesine karşı; TCP gönderme tamponunda 10 sn birikme ölçüldü).

Bu yöntem kodlama + ağ + çözme süresini ölçer; ekranın kendi gecikmesini ölçmez. Gerektiğinde
kamera ile "ekrandan ekrana" ölçümle doğrulanır.

## 8. Açık sorular

> Bu 4 sorunun hepsi karara bağlanıp belgeye işlenmeden protokol v1.0 olmaz ve FAZ 3 kapanmaz
> (proje sahibinin 9 Aralık 2026 kararı).

1. PIN yolu için PAKE kütüphanesi (SPAKE2 vb.) — seçilmedi.
   **Karar (9 Aralık):** Bouncy Castle 1.87 (`bcprov-jdk18on`) içindeki J-PAKE (RFC 8236), NIST 3072
   grubu, SHA-256; TLS parmak izlerine bağlı anahtar onayı (bölüm 3.3).
   Gerekçe: bakımı süren, yaygın, MIT benzeri lisanslı bir kütüphanede hazır PAKE. Değerlendirilip
   elenenler: Java SPAKE2 kütüphaneleri (küçük, denetlenmemiş projeler; bazıları GPL/LGPL — ticari
   uygulama için risk), CPace (JVM uygulaması yok; kendimiz yazmak "kendi kriptonu yazma" ilkesine
   aykırı), Bouncy Castle'ın eliptik eğri J-PAKE'i (sıfır bilgi kanıtı sınıfının kurucusu paket dışına
   kapalı, ağdan gelen mesaj kurulamıyor), "iki ekranda kod karşılaştırma" (6 hanede saldırgan TLS
   anahtar payını değiştirerek çevrimdışı eşleşme arayabilir), PIN'in HMAC'ini gönderme (çevrimdışı
   kaba kuvvetle bulunur).
   Doğrulama: JVM'de 9 test — aynı PIN, yanlış PIN, araya giren TLS ucu, yansıtılan/bozuk/eksik mesaj.
   **Kalan:** uygulamalara entegrasyon ve cihazda süre ölçümü (FAZ 4); 3 deneme sınırı alıcının eşleşme
   durumunda uygulanacak; kütüphane release'te R8 ile küçültülür (adım 10).
2. TLS 1.3 + kendinden imzalı sertifika + parmak izi doğrulaması için Android'de özel
   `TrustManager` gerekecek; FAZ 3'te prototiplenecek.
   **Karar (9 Aralık, prototiple doğrulandı):** TLS 1.3 yalnız; Android Keystore'da ECDSA P-256 anahtar
   ve Keystore'un ürettiği kendinden imzalı sertifika; `PinnedTrustManager` karşı tarafı yalnızca
   sertifikanın SHA-256 parmak iziyle doğrular (zincir, tarih, ana makine adı bilerek kontrol edilmez);
   alıcıda istemci sertifikası zorunlu (mTLS). Kod: `protocol-spec/.../tls/Tls.kt`.
   Doğrulama: JVM'de gerçek el sıkışmayla 5 test; telefon ↔ emülatör arasında görüntü akışı, yanlış
   parmak izinin reddi (docs/test-sonuclari/2026-12-09-faz3-tls-prototipi.md).
   **Gerçek cihazda doğrulandı (9 Aralık, Grundig Google TV, 5 GHz):** TLS'li görüntü gecikmesi medyan
   62,2 ms / p95 75,2 ms, şifresiz 60,1 / 81,7 ms — belirgin maliyet yok (emülatördeki +25–35 ms emülatör
   kaynaklıydı). TV'de sunucu tarafı TLS el sıkışması 88–134 ms.
3. Ses/görüntü senkronu: başlangıçta yalnızca `pts` ile; kayma ölçülürse ayar eklenecek.
   **Ölçüm (9 Aralık, tablet alıcı — TV değil):** ses, görüntüden belirgin şekilde geride.
   Uçtan uca ses (test sinyali bipi, pts'den bağımsız) medyan ~214 ms; görüntü medyan ~49 ms →
   ses ~165 ms geç. Bunun ~70–90 ms'si Android'in yakalama hattında (uygulamanın elinde değil),
   ~50–60 ms'si alıcının çalma tamponu + ses donanımı. ITU-R BT.1359'a göre sesin ~125 ms'den fazla
   geride kalması fark edilir (~185 ms kabul sınırı). Ayrıntı:
   docs/test-sonuclari/2026-12-09-faz3-ses-tablet-wifi.md.
   **Karar (9 Aralık, proje sahibi):** iki oynatma modu; gönderici seçer, `playback_mode` mesajıyla
   (bölüm 5.2) alıcıya bildirir, yansıtma sırasında değiştirilebilir.
   - **Film** (varsayılan): alıcı her ses parçasını yakalama + hedef sürede çalar (titreşim tamponu:
     hedef = ses varış gecikmesi p95 + cihazın ses donanımı gecikmesi + 20 ms parça + 15 ms pay;
     erken parçanın önüne sessizlik, 30 ms'den fazla geç parçanın başı kırpılır). Görüntü kareleri
     kod çözücüye verilmeden önce, sıkıştırılmış haldeyken aynı hedefe göre bekletilir.
   - **Oyun / sunum:** görüntü beklemeden gösterilir; ses aynı titreşim tamponuyla çalar ve geride kalır.
   Ölçüm (Grundig Google TV, 5 GHz): Film modunda görüntü ~279 ms, pts'ye göre ses−görüntü farkı
   3–27 ms; Oyun modunda görüntü ~62 ms, ses ~240 ms geride. Bip ölçümü sesi pts'nin gösterdiğinden
   ~35 ms daha geç buluyor (yakalama hattının zaman damgası); panelin görüntü gecikmesi ölçülmedi.
   Ayrıntı: docs/test-sonuclari/2026-12-09-faz3-google-tv.md.
   **Dinleme onayı (9 Aralık, proje sahibi, Grundig Google TV):** Film modu sorun yok; Oyun / sunum
   modu sorun yok, sesin görüntüden geride olduğu beklendiği gibi fark ediliyor.
4. Zayıf Wi-Fi'de TCP yetersiz kalırsa UDP/RTP'ye geçiş (CLAUDE.md'deki karar) — FAZ 8 testleri.
   İlk veri (9 Aralık, tablet alıcı): normal koşulda TCP yeterli (medyan ~78 ms), ancak ağ birkaç
   saniye durduğunda TCP eski veriyi yine teslim ettiği için tekil ~7 sn takılma görüldü.
   **Karar (9 Aralık, proje sahibi onayladı):** v1'de TCP kalır. FAZ 8'deki zayıf Wi-Fi testinde,
   Oyun / sunum modunda, her koşul için 10 dakikalık oturumda aşağıdakilerden **biri** görülürse
   UDP/RTP'ye geçilir:

   | # | Ölçüt | Eşik | İyi ağda TV değeri (9 Aralık) |
   |---|---|---|---|
   | 1 | Gecikme | Ağın kendi ping p95'i < 100 ms iken görüntü p95 > 150 ms (sorun ağdan değil taşımadan) | p95 75–82 ms |
   | 2 | Donma (gönderici kare üretirken ekranda ≥ 500 ms yeni kare yok) | Herhangi bir > 1 sn donma, ya da 10 dk'da 5'ten fazla ≥ 500 ms donma | en uzun ~300 ms |
   | 3 | Toparlanma | Ağ düzeldikten sonra görüntü gecikmesi 2 sn içinde normal medyan + 30 ms'ye dönmüyor | (tablette 7 sn takılma bu ölçüte takılırdı) |
   | 4 | Ses (Film modu) | Kesinti oranı iyi ağdaki değerin 3 katını aşıyor | dakikada ~2 |

   Zayıf Wi-Fi koşulları: 2,4 GHz; TV uzakta (−75…−80 dBm); ağda aynı anda yük (başka cihazda
   indirme/yayın); 10 sn bağlantı kopması ve geri gelmesi. Gerekli ölçüm araçları FAZ 8'den önce
   eklenir (docs/yapilacaklar.md).

## 9. Sürüm notları

- **v1.1.1 (24 Aralık 2026):** keşifte isteğe bağlı TXT `ss` (TV ekran koruyucuda; bölüm 2). Geriye uyumlu ek: eski
  gönderici alanı yok sayar, eski alıcı yayınlamaz. Kablodaki `v` alanı `1` kaldı. Bilgi bayat kalabilir (bölüm 2).
  Aynı sürümde alıcı, görüntü yüzeyi yeniden oluşunca `keyframe` isteği gönderir (mesaj eskiden beri var; davranış
  düzeltmesi: durağan ekranda gönderici kare üretmediği için yüzey yenilenince görüntü siyah kalıyordu).

- **v1.1.0 (19 Aralık 2026):** ad Feyluno oldu ve ekran koruyucu bildirimi eklendi (proje sahibinin onayıyla).
  **Eski sürümlerle uyumsuz:** servis tipi `_feyluno._tcp`, QR şeması `feyluno://pair`, QR/PIN etiketleri, J-PAKE
  taraf kimlikleri ve sertifika adları değişti. Uygulama kimlikleri de değiştiği için eski uygulamalar kaldırılıp
  yeniden eşleşme yapılır. Yeni: `hello_ack.screensaver`, `screensaver` mesajı. Kablodaki `v` alanı `1` kaldı.

- **v1.0.10 (16 Aralık 2026):** PIN'de artan bekleme (bölüm 3.3): `pair_result.retryAfterSec` alanı ve `reason=locked`.
  Yeni alan isteğe bağlı. Eski gönderici onu yok sayar, 3. yanlıştan sonra hemen yeni PIN ister ve `locked`'u genel
  hata olarak gösterir; bu yüzden iki uygulama birlikte güncellenir.

- **v1.0.9 (16 Aralık 2026):** QR eşleşmesi de `hello(pairing=true)` gönderir (bölüm 3.2). Önceden TV'nin zaten tanıdığı
  cihaz QR yolunda doğrudan kabul ediliyordu: QR denetlenmiyor ve tüketilmiyor, kullanılmış QR'da bile "Eşleşti"
  görünüyordu (yetki açığı değildi; 15 Aralık ofis testi). Mesaj biçimi değişmedi; alıcıda değişiklik yok (v1.0.8 alıcısı
  zaten doğru işliyor). Gönderici, eşleşme bağlantısında `hello_ack(paired=true)` gelirse bunu protokol hatası sayar.

- **v1.0.8 (12 Aralık 2026):** `hello.pairing` alanı (bölüm 3.3). Telefonda TV unutulmuş ama TV'de kayıt
  duruyorsa yeniden PIN eşleşmesi yapılabilir. Böyle gelen bağlantı oturum açamaz; güvenlik değişmez, PIN yine
  gerekir. Alan isteğe bağlı (varsayılan `false`); eski alıcı onu yok sayar, yalnız bu durumda yeniden eşleşilemez.

- **v1.0.7 (12 Aralık 2026):** aynı anda tek gönderici kuralı (bölüm 4):
  - `hello.takeover` alanı ve yeni `replaced(by)` mesajı;
  - alıcı tarafında 4 sn sessizlik = kopma.

  Yeni alan isteğe bağlı (varsayılan `false`) ve yalnız `true` iken yazılır. `replaced`'ı tanımayan eski gönderici onu protokol hatası sayar ve yeniden dener; bu yüzden iki uygulama birlikte güncellenmeli.

- **v1.0.6 (12 Aralık 2026):** bölüm 4'e iki ekleme:
  - oturum belirteci tek kullanımlık ve 10 sn süreli;
  - yeniden bağlanma kuralları (parmak izi her denemede, Wi-Fi'ye bağlı, 4 sn sessizlik = kopma).

  Ağdaki mesajlar değişmedi; v1.0 ile uyumlu.

- **v1.0.5 (12 Aralık 2026):** bölüm 3.2'ye iki ekleme:
  - QR telefonun kendi kamerasıyla okunabilir (bağlantı + onay);
  - ekrandaki QR süresi dolmadan 15 sn önce yenilenir, eski anahtar süresi dolana kadar geçerli kalır.

  Ağdaki mesajlar değişmedi; v1.0 ile uyumlu.

- **v1.0.4 (12 Aralık 2026):** QR eşleşmesi ayrıntılandırıldı (bölüm 3.2):
  - QR'a isteğe bağlı `n` (görünen ad);
  - `h` yalnız IPv4;
  - kanıta etiket ve alıcı parmak izi eklendi;
  - `pair_result` için `qr_invalid` nedeni;
  - yanlış kanıt QR'ı geçersiz kılmaz.

  QR yolu daha önce hiçbir uygulamada yoktu; v1.0 ile uyumlu.

- **v1.0.3 (12 Aralık 2026):** PIN eşleşmesinin akışı ayrıntılandırıldı (bölüm 3.3):
  - `pair_request`'in `proof` alanı PIN yolunda yok;
  - `pair_result`'a `attemptsLeft` alanı ve `reason` değerleri eklendi;
  - PIN 5 dk geçerli;
  - eşleşmeden sonra yeniden bağlanılır.

  Yeni alanlar isteğe bağlı; v1.0 ile uyumlu.

- **v1.0.2 (10 Aralık 2026):** keşifte TXT `n` (görünen ad) eklendi; servis adı `<ad> (<id'nin ilk 4
  karakteri>)` biçiminde benzersiz yapıldı (bölüm 2). Bağlantı mesajları değişmedi; v1.0 ile uyumlu
  (`n`'siz yayın servis adıyla gösterilir).
- **v1.0.1 (9 Aralık 2026):** bölüm 3.5 (yerel kayıt: Keystore / DataStore / 50 kayıt) ve QR için kamera
  izni kuralı eklendi. Ağdaki mesajlar değişmedi; v1.0 ile uyumlu.
- **v1.0 (9 Aralık 2026):** 4 açık soru karara bağlandı (bölüm 8). v0.1'e göre: ses AAC yerine Opus
  48 kHz stereo (bölüm 6.3); `pake`, `pake_confirm` (J-PAKE) ve `playback_mode` mesajları; TLS 1.3 +
  parmak izi sabitleme; gecikme ölçümü ayrıntıları (bölüm 7).
- **v0.1 (9 Aralık 2026):** ilk taslak (FAZ 2).
