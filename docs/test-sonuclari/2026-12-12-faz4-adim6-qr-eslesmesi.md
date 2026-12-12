# FAZ 4 adım 6: QR ile eşleşme

Tarih: 12 Aralık 2026. Durum: **tamam.** Kod, birim testleri ve cihaz testleri bitti. Erken yenilemenin
cihazdaki aralık ölçümü aşağıda ("QR erken yenileme").

## Ne yapıldı
Protokol v1.0.4 ve v1.0.5, bölüm 3.2.

- **protocol-spec:**
  - `pairing/QrPayload.kt`: QR metnini yazar ve okur. Kameradan gelen bozuk ya da yabancı içerik, sürüm
    farkı, DNS adı ve eksik alan reddedilir. Anahtar `toString`'de görünmez.
  - `pairing/QrPairing.kt` içinde `QrGate`: 32 bayt, 5 dk geçerli, tek kullanımlık anahtar; yalnızca
    bellekte. Ekrandaki QR, süresi dolmadan 15 sn önce yenilenir.
  - `pairing/QrPairing.kt` içinde `QrExchange`: `pair_request(qr, proof)` → `pair_result`. Kanıt
    HMAC-SHA256'dır; iki tarafın TLS parmak izine bağlıdır. Yeni ret nedeni: `qr_invalid`.
- **TV:**
  - Bekleme ekranının sağ altında QR (ZXing). Yönerge: "Telefonun kamerasıyla veya uygulamadaki 'QR tara' ile
    okutun".
  - `StreamServer` eşleşme isteğini yöntemine göre PIN'e ya da QR'a yönlendirir.
- **Telefon:**
  - "QR tara" düğmesi: CameraX önizlemesi + ZXing ile çözme. Kamera izni yalnızca bu düğmeye basılınca
    istenir. Reddedilirse "QR olmadan da eşleşebilirsiniz…" açıklaması ve PIN yolu gösterilir.
  - TLS'te yalnızca QR'daki parmak izi kabul edilir. Adreste başka bir cihaz varsa anahtar gönderilmez.
  - **Telefonun kendi kamerası** (proje sahibinin 12 Aralık kararı): uygulama `ekranyansit://pair`
    bağlantısını açar.
    - Önce "[TV adı] ile eşleşilsin mi?" onayı sorulur; yansıtma kendiliğinden başlamaz.
    - Biçimi bozuk bağlantı ağa çıkmadan reddedilir.
    - Bağlantı metni loglanmaz. Lansmandan önce https App Link'e taşınacak (lansman öncesi şart,
      docs/yapilacaklar.md).
  - Manifestte kamera özellikleri isteğe bağlı: kamerasız cihazlar da yükleyebilir.

## Eklenen kütüphaneler
Proje sahibinin kalıcı yetkisiyle eklendi.

| Kütüphane | Sürüm | Lisans | Nerede |
|---|---|---|---|
| androidx.camera: camera-camera2, camera-lifecycle, camera-view | 1.7.0 | Apache 2.0 | telefon |
| com.google.zxing:core | 3.5.4 | Apache 2.0 | telefon, TV |

Boyut etkisi (R8 kapalı):
- Telefon release APK'sı 27,8 MB'tan 36,7 MB'a çıktı.
- TV release APK'sı 28,2 MB.
- R8 adım 10'da açılacak.

## Birim testleri

| Proje | Yeni testler | Toplam |
|---|---|---|
| protocol-spec | `QrPayloadTest` 5 (biçim, Türkçe ad, yabancı/bozuk QR, anahtar gizli); `QrExchangeTest` 9 (gerçek TLS 1.3: geçerli QR, kullanılmış, süresi dolmuş, yanlış anahtar QR'ı bozmaz, sahte TV'ye anahtar gitmez, erken yenileme, tararken ekrandan kalkan QR geçer ve tek kullanımlık, 5 dk sonra reddedilir, kanıtın parmak izine bağlılığı) | 100 |
| tv-receiver | (`PlayoutSchedulerTest`: ses başlangıç düzeltmesi, ayrı rapor) | 39 |
| android-sender | `QrPairingControllerTest` 7, `QrDecoderTest` 3 (TV'nin QR ayarlarıyla, dolgulu satırlı 720p karede çözme) | 55 |

`assembleRelease` + `check` (release APK kontrolü dahil) üç projede de geçti.

## Cihaz testleri

Koşullar:
- Release derlemeleri: Galaxy A37 (Android 17) ve Galaxy Tab S10+ (Android 16) → Grundig Google TV
  (Android 14).
- Ağ: 5 GHz (5320 MHz).
- Testlerden önce üç cihazda uygulama verisi silindi (yeni kurulum). TV'nin kimliği de yenilendi.

| # | Test | Sonuç |
|---|---|---|
| 1 | Telefon uygulaması açılışta kamera izni istemiyor | **Geçti.** Ekranda izin penceresi yok; sistem kaydında izin hiç sorulmamış (`USER_SET` yok). |
| 2 | "QR tara" izni istiyor; reddedilince açıklama + PIN yolu | **Geçti.** Sistem penceresi çıktı; "İzin verme" sonrası "Kamera izni verilmedi" ve PIN açıklaması; çökme yok. |
| 3 | Tablet: QR tara → izin ver → TV'deki QR → eşleşme | **Geçti** (proje sahibi taradı). TV'de 25 ms, tablette 35 ms. Tablet TV'yi mDNS ile henüz bulmamıştı: QR keşiften bağımsız çalışıyor. |
| 4 | Tablet: eşleşmeden sonra yansıtma + ses | **Geçti.** 1920×1200, Film modu, görüntü medyanı ~210 ms, A/V farkı ~10 ms. İlk 16 sn'de 17 ses kesintisi görüldü; ayrı araştırıldı ve giderildi (2026-12-12-ses-baslangic-kesintisi.md). |
| 5 | Telefon: uygulamadaki "QR tara" ile TV'deki QR → eşleşme | **Geçti** (proje sahibi taradı). TV'de 23 ms. |
| 6 | Kullanılmış QR reddedilir | **Geçti.** Telefonun 15:01'de tükettiği QR'ın ekran görüntüsü bilgisayarda gösterildi. Telefona yeni kimlik verildi (TV onu tanımıyor). Tarama `qr_invalid` ile reddedildi; aynı TV sürecinde (PID 29350), eşleşme kaydedilmedi. |
| 7 | Süresi dolmuş (hiç kullanılmamış) QR reddedilir | **Geçti.** 14:52'de görünen, 14:56'da süresi dolan QR `qr_invalid` ile reddedildi. |
| 8 | Kamera izni **reddedilmiş** telefonda PIN ile eşleşme (adım 5'ten devreden kapı maddesi) | **Geçti.** Yeni kimlik; "QR tara" → arayüzden "İzin verme" (`USER_SET`, `granted=false`) → listeden TV → TV'deki PIN → "Eşleşti". |
| 9 | Telefonun kendi kamerasıyla eşleşme | **Geçti** (proje sahibi taradı). Bağlantıya dokununca uygulama açıldı, uygulama seçme sorusu çıkmadı. "Oturma Odası ile eşleşilsin mi?" → Eşleş → "Eşleşti". TV'de 28 ms; yansıtma kendiliğinden başlamadı (TV'de oturum yok). |
| 10 | Bozuk bağlantı | **Geçti** (adb ile). "QR kodu okunamadı"; TV'ye hiç bağlantı gelmedi. |
| 11 | Onay penceresinde İptal | **Geçti** (adb ile). Pencere kapandı, TV'ye hiç bağlantı gelmedi. |
| 12 | Biçimi doğru, anahtarı sahte bağlantı → Eşleş | **Geçti** (adb ile). TV `qr_invalid` ile reddetti, kayıt ve yansıtma yok. |
| 13 | Anahtar kayıtlarda (log) yok | **Geçti.** Telefon ve TV kayıtlarında QR anahtarı yalnızca adb'nin benim test komutlarımı kaydettiği satırlarda var (test 10–12, `adbd service requested`). Gerçek kamera taramasından (test 9) hiçbir satır yok. Sistem intent kaydı bağlantıyı `pair/...` diye kısaltıyor. |

### Testte bulunan ve düzeltilen sorun: QR tarama anında süresinin dolması
Test 5'ten 6 saniye önce bir tarama reddedildi (15:01:00,88). Telefon, ekrandaki QR'ı süresinin dolduğu
saniyede okumuştu; TV ekranı yeni QR'a ancak ~1 sn içinde geçiyor.

Düzeltme (proje sahibinin onayıyla):
- Ekrandaki QR süresi dolmadan 15 sn önce yenilenir.
- Eski anahtar kendi 5 dakikası dolana kadar geçerli ve tek kullanımlık kalır.
- Birim testleri: "tararken ekrandan kalkan QR kendi süresi dolana kadar geçer", "… 5 dakikası dolunca
  reddedilir".

### QR erken yenileme (cihazda)
TV ekranı 2 sn'de bir yakalandı; QR'ın değiştiği anlar kaydedildi. Beklenen aralık 4:45 (285 sn).
İzleyicinin çözünürlüğü 2–4 sn.

| Sürüm | Değişim anları | Aralık |
|---|---|---|
| Düzeltmeden önce | 14:56:06 → 15:01:04 | 298 sn (5 dk; süre dolunca) |
| Düzeltmeden sonra | 15:35:44 (eşleşmeyle kullanıldı) → 15:40:28 → 15:45:11 | 284 sn, 283 sn |

**Geçti:** QR, süresi dolmadan ~15 sn önce yenileniyor.

### Testlerde el ile yapılan adımlar
Kameranın TV'ye veya bilgisayar ekranına tutulmasını gerektiren adımları (3, 5, 6, 7, 9) proje sahibi yaptı;
gerisi adb ile otomatik.

- İlk 6–7 denemesi geçersiz sayıldı: QR'lar telefonun kendi kamera uygulamasıyla okunmuştu (o sırada
  bağlantı desteği yoktu). Ayrıca TV uygulaması arada yeniden başladığı için o eski anahtarlar zaten
  geçersizdi.
- Testler yeni örneklerle, aynı TV sürecinde yeniden yapıldı.

## Kapı maddeleri (FAZ 4)
- QR: eşleşme çalışır (3, 5, 9); süresi dolmuş (7) ve kullanılmış (6) QR reddedilir; kamera izni
  "QR tara"dan önce istenmez (1, 2). **Karşılandı.**
- PIN: kamera izni reddedilmiş telefonda PIN yolu çalışır (8). **Karşılandı.** Adım 5'teki diğer PIN maddeleri
  oradaki raporda.

## Kapsam dışı / sonraya
- https App Link'e taşıma: lansman öncesi şart (docs/yapilacaklar.md). Önce alan adı kararı gerekiyor.
- QR'ın telefon ekranından (başka bir telefonun fotoğrafından) okunması engellenmez; ekranı gören herkes
  5 dk içinde eşleşebilir. PIN için de durum aynı ve bilinçli bir tercih.
