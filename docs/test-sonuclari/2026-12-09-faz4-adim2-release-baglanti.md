# FAZ 4 adım 2: Release bağlantı katmanı (TLS 1.3, oturum belirteci)

Tarih: 9 Aralık 2026. Cihazlar: **telefon** Galaxy A37 (SM-A376B) → **TV** Grundig Google TV UHD+
(Android 14), ikisinde de **release** APK. Ağ: aynı Wi-Fi, 5 GHz (5320 MHz), RSSI telefon −61 / TV −65 dBm.
Bu belgedeki tüm ölçümler TV'dedir; tablet sonucu yoktur.

## Ne yapıldı
- **Alıcı (TV):** `StreamServer` protokol v1.0 akışını uygular: `hello` → `hello_ack(paired)` → `start`
  → `start_ack(session)` → medya `hello(session)`. Medya bağlantısı ancak açık oturumun belirteciyle ve
  kontrol bağlantısıyla aynı TLS parmak iziyle kabul edilir. Sürüm uyuşmazsa `error("version")`.
- **Gönderici (telefon):** `StreamClient` aynı akışı uygular; `paired=false` ve sürüm hatası kalıcı hatadır,
  anlaşılır mesajla durur (yeniden denenmez). Diğer kopmalarda 2 sn sonra baştan dener.
  Durdurulunca alıcıya `stop` gönderir.
- **Release yalnızca TLS 1.3:** şifresiz bağlantı kodu (`DebugTcpConnector`, `DebugTcpServerSockets`)
  yalnız debug kaynaklarında. Eski `DebugTcpSender`/`DebugTcpReceiver` silindi; debug ve release artık aynı
  istemci/sunucu kodunu kullanıyor, yalnız soket türü farklı.
- **Geçici:** Alıcı henüz elle "IP#parmakizi" olarak giriliyor ve TV her parmak izini kabul ediyor
  (eşleşme kaydı adım 4'te). Release APK'lar yerel debug anahtarıyla imzalı (yapılacaklar listesinde).

## Birim testleri
| Test | Sonuç |
|---|---|
| protocol-spec (oturum belirteci dahil) | 56/56 geçti |
| TV `StreamServerTest` (tam akış, yanlış belirteç, oturumsuz medya, sürüm hatası, yetkisiz gönderici, kontrol kapanınca medya kapanır, yeni kontrol eskisini geçersiz kılar) | 7/7 geçti, 3 kez tekrarlandı |
| Telefon `StreamClientTest` (tam akış, `start_ack` beklerken pong, eşleşmemiş → kalıcı hata, sürüm hatası mesajı, medya kopunca yeniden bağlanma, kapatınca `stop`) | 6/6 geçti |

Testler iki gerçek hata yakaladı ve düzeltildi:
1. TV: kontrol bağlantısı kapanınca medya kapanıyordu ama "bağlantı koptu" bildirilmiyordu (TV ekranı "bağlı" kalırdı).
2. Telefon: ekran durağan ve ses kapalıyken alıcı medya bağlantısını kapatırsa telefon fark etmiyordu
   (yalnız yazarken fark ediliyordu). Artık okuma yönü izleniyor.

## Cihaz testleri (release → release)
| Kontrol | Sonuç |
|---|---|
| Release check (iki uygulama) | Geçti: imzalı `app-release.apk` içinde yasak sınıf yok |
| Paketler debug değil | `DEBUGGABLE` bayrağı yok (dumpsys) |
| TV'de şifresiz port | 47800 **kapalı** (bağlantı reddedildi), yalnız 47801 (TLS) açık |
| TLS | TLSv1.3, TLS_AES_128_GCM_SHA256; el sıkışma 47–73 ms; iki taraf da karşının parmak izini doğru gördü |
| Oturum akışı | TV logu: kontrol → "Oturum basladi: 880x1920 60 fps ses=true" → medya |
| Yanlış parmak izi | Telefon reddetti ("Taninmayan cihaz"), TV'de `CERTIFICATE_UNKNOWN`; görüntü akışı açılmadı, çökme yok |
| Durdurma | TV logu: "Gonderici oturumu kapatti: kullanici durdurdu" |
| Çökme | İki cihazda da yok |

### Gecikme (60 sn, sürekli kaydırma hareketi, yakalamadan TV'de gösterime)
| Mod | Görüntü medyan / p95 | Ağ medyan / p95 | Ses medyan / p95 | Not |
|---|---|---|---|---|
| Oyun / sunum | **58,2 / 74,1 ms** | 28,6 / 40,3 ms | 225 / 248 ms | FAZ 3 TLS ölçümüyle (62,2 / 75,2 ms) uyumlu |
| Film | 211,0 / 289,8 ms | 29,2 / 46,3 ms | 221 / 307 ms | Görüntü sese göre bilerek geciktiriliyor; A/V farkı 8–21 ms |

Ses kesintisi (underrun): Film 60 sn'de 8, Oyun 60 sn'de 5 (başlangıç ısınması dahil). Bu, FAZ 3'teki
"90 sn'de 3" (dakikada ~2) değerinden **daha kötü**: dakikada 5–8, yani yaklaşık 2,5–4 kat. Ölçümler kısa
olduğu ve ısınma dahil sayıldığı için fark kesin değil; ama "aynı mertebe" denemez.
**Yapılacak:** kapıdaki ses dinleme testinden önce release'te daha uzun (en az 3 dk), ısınma hariç
sayılan bir ölçümle yeniden karşılaştırılacak. Ağ duraklamalarıyla ilişkisi FAZ 8 ölçüm araçlarıyla incelenecek.
(Düzeltme 10 Aralık 2026: ilk sürümde yanlışlıkla "aynı mertebe" yazılmıştı.)
Oyun modunun ses özetinde bir negatif en küçük değer (−28 ms) var; oturum başında saat eşitlemesi
oturmadan alınmış tek bir örnek olmalı, medyan/p95'i etkilemiyor.

## Kapsam dışı / sonraki adımlar
- TV şu an her parmak izini kabul ediyor → adım 4 (eşleşme kaydı) ve 5–6 (PIN/QR).
- Hedef elle giriliyor → adım 3 (mDNS keşfi).
- Ses dinleme onayı release'te kapı testinde ayrıca alınacak.
