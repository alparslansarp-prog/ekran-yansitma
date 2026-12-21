# TV'ye bağlanamama: çift kopya ve görüntü çözücüsü hatası (21 Aralık 2026)

Bildirim (proje sahibi): telefon TV'ye bağlanamadı; QR okutulunca "bağlanamadı" uyarısı çıktı.

Cihazlar: gönderici Galaxy A37 5G (Android 17, gönderici sha1 `9de2dcb3…`), alıcı Grundig Google TV UHD+
(Android 14), ikisi de ofis Wi-Fi'sinde 5 GHz (5260 MHz), aynı erişim noktası. Tablet kullanılmadı.

## 1. Neden: TV'de uygulamanın iki kopyası

TV'de Feyluno TV aynı görevde **iki etkinlik kopyası** olarak açıktı. İlki 19 Aralık'ta test sırasında adb ile
(eylemsiz niyetle) başlatılmıştı; 21 Aralık 11:46'da TV'nin ana ekranından açılınca Android eskisini öne getirmek yerine
üstüne yeni bir kopya açtı (`LAUNCH_MULTIPLE`).

- Yeni (görünen) kopya 47801 portunu açamadı: `bind failed: EADDRINUSE`. Keşif yayını "(2)" ekiyle çıktı.
- Port, arkada kalan eski kopyadaydı. Telefon 11:46:40'ta ona bağlandı (görüntü yüzeyi olmadığı için yalnız ses).
- Eski kopya arka planda 60 sn dolunca (11:47:16) sunucuyu kapattı. Sonrası: telefonda sürekli `ECONNREFUSED`;
  görünen kopya QR gösteriyor ama dinleyen yok. 11:48'deki QR denemesi bu yüzden başarısız oldu.

Yeniden üretim (düzeltmesiz alıcı `2d4e99ec…`, TV): `am start -n …MainActivity`, Ana ekran, sonra başlatıcı niyetiyle
(`MAIN` + `LEANBACK_LAUNCHER`) açma → 2 kopya, `EADDRINUSE`.

Düzeltme: `tv-receiver/app/src/main/AndroidManifest.xml`, `MainActivity` için `launchMode="singleTask"`.
Aynı adımlar ve 3 tur daha (iki niyetle açıp kapama): hep 1 kopya, port dinleniyor, `EADDRINUSE` yok.

Not: çift kopyayı bu kez test komutu tetikledi; ama aynı durum başka açma yollarında da (ör. mağazadaki "Aç") oluşabilir.

## 2. İkinci bulgu: TV'nin görüntü çözücüsü açılmadı, uygulama çöktü

Düzeltmeden sonra telefon bağlandı, ama alıcı 0,3 sn içinde çöktü (2 denemede 2 kez):

- TV sürücüsü: `MI_VIDEO_Start Failed` → `OMX.MS.AVC.Decoder ERROR(0x80001000)`.
- Uygulama: `IllegalStateException: Invalid to call at Released state` (FrameDelayer iş parçacığı,
  `VideoDecoder.queue`) yakalanmadı, süreç kapandı.

TV 14 gündür açıktı (yük ortalaması ~64). Çözücü kaynakları boş görünüyordu; hata sürücünün içinde. Nedeni bilinmiyor;
uygulamamızın önceki oturumlarının katkısı olup olmadığı kanıtlanamadı. **TV yeniden başlatılınca çözücü düzeldi.**

Düzeltme (alıcı):
- `VideoDecoder.submit` çözücü hatalarını yakalar, çözücüyü serbest bırakır, `onDecoderFailed` bildirir.
- `ReceiverController` 2 sn'de bir (kare geldikçe) yeniden dener (`DecoderRetry`, 4 birim testi); ilk kare çizilince
  uyarı kalkar.
- TV ekranında uyarı: "Bu TV'nin görüntü çözücüsü başlatılamadı. TV'yi kapatıp açın (fişten çekip takın) ve yeniden
  deneyin." (**metin proje sahibinin onayını bekliyor**)

Doğrulama (alıcı sha1 `f2139b76…`, R8'li release, TV):
- Çözücü bozukken: çökme yok, uyarı ekranda, ses sürüyor, yeniden denemeler logda (her biri yine `MI_VIDEO_Start Failed`).
- `adb reboot` sonrası: telefon bağlandı, görüntü çözüldü ve gösterildi (Film; kare ölçümleri logda), uyarı yok.
  Bu oturumda ekranda az hareket vardı; gecikme ölçümü olarak kullanılmaz.
- "Durdur": yakalama servisi 0.

## Durum

- TV'de alıcı `f2139b76…`; tabletteki alıcı eski (`2d4e99ec…`), proje sahibinin isteğiyle dokunulmadı.
- Telefon ↔ TV eşleşmesi duruyor. Gönderici değişmedi.
- Denenmeyenler: yeni alıcıyla QR/PIN eşleşmesi, kulakla dinleme, gerçek kumanda. Telefonda bu durumda (TV'de görüntü
  yok) hiçbir uyarı çıkmıyor; protokol değişikliği gerektirir, yapılmadı.
