# Kapalı test hazırlığı 5b — PIN denemelerinde artan bekleme (16 Aralık 2026)

Durum: **kod tamam; birim testleri ve tablet → TV cihaz testi geçti. Telefonla denenmedi.**
Protokol v1.0.10 (kablodaki sürüm numarası `Protocol.VERSION` = 1 değişmedi; eski gönderici yeni alıcıyla çalışır,
yalnız bekleme süresini göremez).

## Ne değişti

Önceden: PIN başına 3 deneme, sonra yeni PIN. Arka arkaya yenilenen PIN'lerle sınırsız deneme yapılabiliyordu.

Şimdi: 3 yanlıştan sonra PIN yenilenir **ve PIN yolu bir süre kapanır**: ilk seferde 30 sn, ikincide 60 sn, üçüncü
ve sonrakilerde 5 dk. Doğru PIN ile eşleşme veya 1 saat boyunca yanlış deneme olmaması sayacı sıfırlar. Kilit
süresince TV PIN göstermez, gelen PIN isteğini denemeden reddeder (`pair_result` `reason: "locked"`,
`retryAfterSec`). **QR yolu kilitliyken de açıktır.**

| Dosya | Görev |
| --- | --- |
| `protocol-spec/.../pairing/PinGate.kt` | Bekleme kuralı (30 sn / 60 sn / 5 dk, 1 saatte sıfırlama) |
| `protocol-spec/.../pairing/PinExchange.kt` | Kilitliyken reddetme, `retryAfterSec` |
| `protocol-spec/.../ControlMessage.kt` | `PairResult.retryAfterSec`, `PairReason.LOCKED` |
| `tv-receiver/.../stream/SecureReceiver.kt` | Kilit bitiş anını arayüze bildirir |
| `tv-receiver/.../ui/main/MainScreen.kt` | "Çok fazla yanlış PIN denemesi" paneli, geri sayım |
| `android-sender/.../pairing/PinPairingController.kt`, `ui/main/PairingDialogs.kt` | Bekleme mesajları |
| `docs/protokol.md` | v1.0.10 (bölüm 3.3, mesaj tablosu, sürüm notu) |

## Derleme ve birim testleri

- `protocol-spec`: 103/103. Gönderici: 73/73, `assembleRelease check` geçti. Alıcı: 57/57, `assembleRelease check` geçti.
- Denenen APK'lar (R8'li release, debug anahtarıyla imzalı): gönderici sha1 `90e7edb0…`, alıcı sha1 `4de7a3fd…`
  (cihazlardaki dosyaların sha1'i kurulumdan sonra doğrulandı).

## Cihaz testi — Galaxy Tab S10+ (gönderici) → Grundig Google TV (alıcı), ofis Wi-Fi 5 GHz

| Adım | Beklenen | Sonuç |
| --- | --- | --- |
| 1. ve 2. yanlış PIN | "Kalan deneme 2 / 1" | Geçti |
| 3. yanlış PIN (ilk kez) | Tablet: "3 kez yanlış girildi. Güvenlik için 30 sn bekleyin…"; TV: uyarı + geri sayım | Geçti |
| Kilitliyken yeniden PIN isteği | TV PIN göstermez; tablet kalan süreyi söyler | Geçti (tablet "11 sn sonra…", TV logu "10 sn daha kilitli") |
| Süre dolunca | TV'deki uyarı kaybolur | Geçti |
| İkinci kez 3 yanlış | 60 sn | Geçti (tablet "60 sn bekleyin"; TV'de 13:35:16'da 52 sn, 13:35:24'te 44 sn) |
| Kilit bitince doğru PIN | Eşleşir | Geçti ("PIN ile eslesti") |
| Kilitliyken QR | Eşleşir | Geçti (kilitten 18 sn sonra "QR ile eslesti"; QR bağlantısı tablete adb ile verildi, kamera ile değil) |
| Eşleşmeden sonra yansıtma ve "Durdur" | Bağlanır; "Durdur" servisi kapatır | Geçti |
| Çökme | Yok | TV ve tablette çökme kaydı yok |

Denenmeyenler: üçüncü basamak (5 dk) ve 1 saatlik sıfırlama cihazda denenmedi, yalnız birim testlerinde. Telefon
(A37) ile hiçbiri denenmedi.

## Testte bulunanlar

1. **Kilit paneli QR panelinin yazılarını örtüyordu** (TV'de ekran görüntüsünde görüldü). Panel sol alta alındı ve
   daraltıldı; yeni alıcıyla (`4de7a3fd…`) yeniden bakıldı, iki panel de tam okunuyor.
2. **Bir turda üçüncü denemede eşleşme: test sırasında proje sahibinin elle girişi; güvenlik hatası değil.**
   Proje sahibi, betiğin yanlış PIN yazdığını görünce hata sanıp doğru PIN'i tablete elle girdiğini bildirdi
   (16 Aralık 2026). TV logu (PIN loglanmaz; ikinci sürüm alıcı, pid 17583):

   | TV saati | TV logu | Kimin girişi |
   | --- | --- | --- |
   | 13:28:41.152 | PIN eslesmesi basarisiz, kalan deneme: 2 | betik (yanlış PIN) |
   | 13:28:50.855 | PIN eslesmesi basarisiz, kalan deneme: 1 | betik (yanlış PIN) |
   | 13:29:00.800 | PIN ile eslesti | proje sahibi (elle, doğru PIN) |

   Log kimin yazdığını göstermez; son sütun proje sahibinin açıklamasına dayanıyor. Log bununla tutarlı: betiğin
   üçüncü denemesi "Eşleş" düğmesini bulamayıp dokunma hatası verdi (pencere o sırada kapanmıştı) ve TV'ye üçüncü
   bir yanlış deneme gitmedi.

## Temiz tur (16 Aralık, 14:21–14:22; cihazlara dokunulmadı)

Tablet → TV, gönderici `90e7edb0…`, alıcı `4de7a3fd…`. 30 sn basamağından başlamak için TV uygulaması önce yeniden
başlatıldı (sayaç bellekte).

| TV saati | Deneme | Sonuç (TV logu; tablet mesajı) |
| --- | --- | --- |
| 14:21:26 | 1. yanlış PIN | kalan deneme 2 |
| 14:21:38 | 2. yanlış PIN | kalan deneme 1 |
| 14:21:51 | 3. yanlış PIN | PIN yenilendi; "Güvenlik için 30 sn bekleyin"; TV'de uyarı ve geri sayım |
| 14:22:05 | bekleme sırasında eski doğru PIN | reddedildi: "15 sn daha kilitli"; TV PIN göstermedi |
| 14:22:50 | bekleme bittikten sonra yeni doğru PIN | "PIN ile eslesti"; yeni PIN eskisinden farklı |

Çökme kaydı yok.

## "200 yanlış PIN" denemesi nasıl yapıldı

**Cihaz testi değil; bilgisayarda çalışan geçici bir birim testi** (`protocol-spec`, JVM). J-PAKE sınıfı (`PinPairing`)
gönderici ve alıcı rolünde bellekte karşı karşıya çalıştırıldı; ağ, TV uygulaması ve deneme sayacı (`PinGate`) **işin
içinde değildi**, yani kilit ne açık ne kapalıydı, hiç devreye girmedi. 100 rastgele, 100 "PIN + 1111×k" yanlış PIN:
0 kabul. Araya serpiştirilen 10 doğru PIN: 0 ret. Test dosyası çalıştırdıktan sonra silindi, depoda yok. Bu deneme
yalnız şifreleme adımının yanlış PIN'i doğrulamadığını gösterir; sunucu tarafındaki sayma ve kilit kuralı ayrı birim
testleri (`PinGateTest`, `PinExchangeTest`) ve cihaz turlarıyla denetlendi.

**Ayrıca — oynak birim testi düzeltildi.** `FrameDelayerTest` derleme yükü altında iki kez kaldı (karenin 100 ms içinde
   verilmesini duvar saatiyle ölçüyordu; 325 ms sürdü). Uygulama kodu değişmedi; testteki dar süre sınırları
   kaldırıldı, sıra ve "erken verilmez" denetimleri duruyor.

## Bilinen sınırlar

- Sayaç bellekte tutulur: TV uygulaması yeniden başlatılınca sıfırlanır. Bunu yapabilmek için TV'nin başında olmak
  gerekir; ağdan yapılamaz.
- Kilit bütün gönderenler için ortaktır: aynı Wi-Fi'deki kötü niyetli bir cihaz PIN yolunu başkaları için de
  kapatabilir. QR yolu açık kaldığı için eşleşme engellenemez.
- Bu sürümle TV'de ve tablette FAZ 4 kapısından geçen APK'lar değişti. Kapalı test paketi yüklenmeden önceki telefon
  turu (gecikme, dinleme, PIN, "Durdur") bu son sürümle yapılmalı.
