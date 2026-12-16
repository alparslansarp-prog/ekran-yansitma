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
2. **Açıklanamayan bir test turu.** Turlardan birinde üçüncü "yanlış" PIN eşleşti (TV logu "PIN ile eslesti"). Aynı
   turda test betiği bir düğmeyi bulamayıp hata vermişti. En olası neden betik: TV ekranından PIN bayat bir ekran
   dökümünden okunmuş veya giriş alanında önceki rakamlar kalmış olabilir. Kök neden **kesin olarak bulunamadı.**
   Yapılan denetimler: (a) geçici bir testte 200 yanlış PIN'in hiçbiri kabul edilmedi, 10 doğru PIN'in hiçbiri
   reddedilmedi; (b) her adımda taze ekran dökümü ve "yazılan ≠ gerçek PIN" denetimiyle yapılan üç turda sonuç
   doğru çıktı (yanlış, yanlış, yenilendi + kilit). Kapalı testten önceki telefon turunda yanlış PIN elle de
   denenmeli.
3. **Oynak birim testi düzeltildi.** `FrameDelayerTest` derleme yükü altında iki kez kaldı (karenin 100 ms içinde
   verilmesini duvar saatiyle ölçüyordu; 325 ms sürdü). Uygulama kodu değişmedi; testteki dar süre sınırları
   kaldırıldı, sıra ve "erken verilmez" denetimleri duruyor.

## Bilinen sınırlar

- Sayaç bellekte tutulur: TV uygulaması yeniden başlatılınca sıfırlanır. Bunu yapabilmek için TV'nin başında olmak
  gerekir; ağdan yapılamaz.
- Kilit bütün gönderenler için ortaktır: aynı Wi-Fi'deki kötü niyetli bir cihaz PIN yolunu başkaları için de
  kapatabilir. QR yolu açık kaldığı için eşleşme engellenemez.
- Bu sürümle TV'de ve tablette FAZ 4 kapısından geçen APK'lar değişti. Kapalı test paketi yüklenmeden önceki telefon
  turu (gecikme, dinleme, PIN, "Durdur") bu son sürümle yapılmalı.
