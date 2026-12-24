# Siyah ekran kök nedeni ve düzeltmesi, D (TXT `ss`), sürüm 0.9.3 (24 Aralık 2026)

Cihazlar: gönderici Galaxy Tab S10+ (SM-X820, Android 17), alıcı Grundig Google TV UHD+ (Android 14), ofis modemi
(tablet ve TV 5 GHz; ilk ölçümlerde tablet 2,4 GHz'teydi, aşağıda belirtildi). Release derlemeleri (yerel, debug
anahtarıyla imzalı). **Telefonla hiçbir şey denenmedi.** Sonuçlar TV'nin ekran görüntüsünden (`screencap`) ve
loglardan; **panelde gözle doğrulanmadı** (proje sahibi doğrulayacak).

Oturum internet kesintisiyle yarıda kaldı; ardından TV ve modem değişti (Beko Google TV, yeni modem). Bu belgedeki
her ölçüm **Grundig TV ve ofis modemi** içindir. Beko TV ile tur ayrıca yapılacak.

## 1. Siyah ekran: kök neden (ölçüldü)

Yeniden üretim (0.9.2, ekran koruyucu gerekmeden): yansıtma sürerken TV'de Ana ekran tuşu, 5 sn sonra Feyluno TV'ye
dönüş, tablette durağan içerik (Feyluno ekranı). TV görüntüsü +3, +8, +15, +25, +40 sn'de tamamen siyah.

Loglar iki şeyin birleştiğini gösterdi:

1. **Alıcı, görüntü yüzeyi yeniden oluşunca anahtar kare istemiyordu.** Uygulama arka plana gidince (Ana ekran,
   ekran koruyucu) Android görüntü yüzeyini yok eder; dönüşte alıcı kod çözücüyü saklı yapılandırmayla yeniden
   açar (`Kod cozucu basladi`, dönüşten 0,1 sn sonra) ve anahtar kare **bekler**, ama göndericiden istemez.
   Ekran koruyucudayken bağlanılan durumda da aynı yol çalışır (yüzey yokken gelen kareler atılır).
2. **Durağan ekranda gönderici hiç kare üretmiyor.** Gönderici kaydı: kare sayacı 10 sn boyunca 70'te kaldı,
   gönderilen görüntü karesi 0. Kodlayıcıdaki "önceki kareyi 100 ms'de bir yinele" ayarı
   (`KEY_REPEAT_PREVIOUS_FRAME_AFTER`) **zaten açık**, ama bu tablette etkisi yok (9 Aralık'ta da ölçülmüştü;
   gönderici bu yüzden anahtar kare istenince yüzeyi ayırıp yeniden bağlayarak kare çizdiriyor). Araya giren 11
   kare (saat değişimi) anahtar kare değildi; alıcı onları attı. Anahtar kare aralığı kare sayısıyla işlediği için
   durağan ekranda dönemsel anahtar kare de gelmiyor.

Yani tahminin ilk yarısı doğru (alıcı anahtar kare istemiyor), ikinci yarısı (yineleme ayarı) çözüm değil: ayar
açık ve işe yaramıyor. Kaydırılan içerikte sorun görünmemesinin nedeni: 60 kare/sn'de 2 sn'lik anahtar kare aralığı
kendiliğinden doluyor.

## 2. Düzeltme

`tv-receiver/.../stream/ReceiverController.kt` `attachSurface`: yüzey gelince kod çözücü yeniden açıldıysa
göndericiye `keyframe` isteği gönderilir (ayrı iş parçacığında; çağrı arayüz iş parçacığından gelir). Protokolde
yeni mesaj yok (`keyframe` v1.0'dan beri var). Gönderici değişmedi.

Bu değişiklik için JVM birim testi yazılamadı (Android `Surface` ve `MediaCodec` gerekir); cihazda önce/sonra
ölçüldü:

| Senaryo (tablet → Grundig TV, durağan içerik, Film modu) | 0.9.2 | 0.9.3 |
| --- | --- | --- |
| Yansıtırken TV'de Ana ekran → 5 sn → geri | +3…+40 sn siyah (10 KB'lık siyah görüntü) | +3 sn'de görüntü var; alıcı kaydı: kod çözücü açıldıktan 0,8 sn sonra `Goruntu boyutu: 1920x1200`; gönderici kaydı: `Alici anahtar kare istedi`, anahtar sayacı 2 → 3 |
| TV ekran koruyucuda → "Yansıt" → 8 sn → kumandada Tamam | (24 Aralık sabahı: en az 42 sn siyah) | +3 sn'de görüntü var (iki koşu: tablet 2,4 GHz'te "Yine de bağlanmayı dene" ile; tablet 5 GHz'te "Yansıt" ile) |

Ölçülmeyenler: +3 sn'den önceki an (ilk görüntü +3 sn'de alındı), telefon gönderici, Oyun / sunum modu, panel.

## 3. D: ekran koruyucu durumu mDNS TXT `ss` (protokol v1.1.1)

- `protocol-spec` `Discovery`: isteğe bağlı TXT `ss` (yalnız `1` iken yayınlanır), `Receiver.screensaver`; yeni test
  `ekran koruyucu yalniz aciksa yayinlanir ve okunur`.
- Alıcı `DiscoveryAdvertiser.setScreensaver`: durum değişince kaydı silip yeniden kaydeder.
- Gönderici ana ekranı: "HAZIR TV" altındaki durum satırı, TV `ss=1` yayınlıyorsa mevcut (onaylı) metni gösterir:
  "TV ekran koruyucuda: kumandada Tamam (OK) tuşuna basın." Yeni metin yok. "Yansıt" etkin kalır.
- Belge: `docs/protokol.md` bölüm 2 ve sürüm notları (**bayat bilgi durumu yazıldı**).

Cihazda (0.9.3, tablet → Grundig TV, ikisi 5 GHz):

| Adım | Sonuç |
| --- | --- |
| TV ekran koruyucuya girdi, tablette uygulama açık | durum satırı "TV ekran koruyucuda: kumandada Tamam (OK) tuşuna basın."; "Yansıt" etkin (iki koşu) |
| "Yansıt" → kumandada Tamam | bağlandı, +3 sn'de görüntü |
| Tamam'dan sonra | alıcı yayını 0,9 sn'de `ss=false` ile yeniledi; tablet kaydı `ss=false` |

**Bayat bilgi:** ekran koruyucudan alıcıya değil başka bir ekrana çıkılırsa alıcı süreci donmuş kalır ve `ss=1`
sürer (24 Aralık sabahı denemesinde görüldü; bu turda yinelenmedi). Uyarı yanlış kalsa da hiçbir şeyi engellemez.

Not: tablet 2,4 GHz'e, TV 5 GHz'e bağlıyken ofis modeminde tablet TV'yi listede hiç görmedi ("Eşleşmiş, şu an ağda
görünmüyor" + "Yine de bağlanmayı dene" ve yardım satırı ekranda göründü; düğmeyle bağlantı kuruldu). Tabletin
Wi-Fi'si kapatılıp açılınca 5 GHz'e geçti ve keşif düzeldi. D uyarısı keşfe dayandığı için böyle ağlarda görünmez.

## 4. Diğer

- **Sürüm 0.9.3 / versionCode 4** (iki uygulama). Birim testleri, `check` ve release kontrolü: gönderici, alıcı ve
  `protocol-spec` geçti. APK sha1: gönderici `47492116…`, alıcı `ddba3e9d…`.
- **AD_ID:** iki uygulamanın release birleştirilmiş manifestinde ve APK'larında
  `com.google.android.gms.permission.AD_ID` **yok**. İzinler — gönderici: FOREGROUND_SERVICE,
  FOREGROUND_SERVICE_MEDIA_PROJECTION, POST_NOTIFICATIONS, RECORD_AUDIO, INTERNET, ACCESS_NETWORK_STATE, CAMERA;
  alıcı: INTERNET, ACCESS_NETWORK_STATE, WAKE_LOCK (ikisinde de AndroidX'in kendi iç izni).
- Yardım satırı ("Bazı modemler TV'yi listede göstermez…") ekranda görüldü (yukarıdaki not).
- `telefon-4.png`: TV büyütüldü ve başlığın altındaki alanda ortalandı.

## 5. Yarıda kalanlar (internet kesintisi)

- "Yeniden dene" düğmesinin kendisine basılması: ilk denemede alıcı 180 sn'de donmadı (düğme çıkmadı, bağlantı
  doğrudan kuruldu); ikinci deneme kesintiyle yarıda kaldı, **sonuç yok**.
- A metninin ("TV'ye bağlanılıyor…" öneri listesi) ekranda görünüşü, bildirimden "Durdur", Film modunda gecikme:
  **yapılmadı**.
- 0.9.3 ile tam tur (PIN, QR, "Durdur", Wi-Fi, gecikme, dinleme): **yapılmadı**; yeni TV (Beko) ile yapılacak.
