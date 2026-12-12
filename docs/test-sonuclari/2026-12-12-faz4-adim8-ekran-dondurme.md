# FAZ 4 adım 8 — Ekran döndürme (12 Aralık 2026)

Durum: **telefon → tablet geçti (10/10).** Grundig TV'de ve tablet göndericiyle denenmedi (ofis listesinde).

- Gönderici: Galaxy A37 (SM-A376B, Android 17), release. Alıcı: Galaxy Tab S10+ (SM-X820, Android 16), tv-receiver release, yatay.
- Ağ: ev modemi, iki cihaz aynı 5 GHz erişim noktasında. Film modu.

## Nasıl çalışıyor?
1. Android, yakalanan ekranın boyutu değişince haber verir (Android 14+: `onCapturedContentResize`; öncesi: `DisplayListener`).
2. Gönderici 100 ms bekler (animasyon sırasında art arda bildirim gelebilir), eski kodlayıcıyı kapatır, yeni boyutla yenisini kurar.
3. Yeni kodlayıcı önce yeni yapılandırmayı, sonra anahtar kareyi yollar. TV kod çözücüsünü buna göre yeniler. Bağlantı ve ses kesilmez.

| Dosya (`android-sender/.../sender/`) | Değişiklik |
|---|---|
| `capture/ScreenCaptureService.kt` | Boyut değişimini dinler, kodlayıcıyı yeniler; ağ kötüyken düşürülmüş bit hızı yeni kodlayıcıda da geçerli |
| `stream/PriorityMediaQueue.kt` | Kuyruk boşaltılırken son görüntü yapılandırması atılmaz; atılsaydı TV yeni boyutu öğrenemezdi |
| `stream/StreamSender.kt`, `StreamClient.kt` | Sonraki yeniden bağlanma güncel boyutu bildirir |

Alıcıda ve protokolde değişiklik gerekmedi (kural bölüm 6.2'de vardı). Yeni kütüphane yok.

## Cihaz testi
Her çevirmeden sonra iki cihazın ekran görüntüsü alındı; telefon görüntüsü, alıcıda olması gereken yer ve boyuta oturtulup karşılaştırıldı (1 = birebir aynı, sınır 0,90). Görüntünün dışında kalan alanın siyah olduğu da denetlendi.

| Senaryo | Sonuç | Benzerlik |
|---|---|---|
| **10 çevirme, 3 sn arayla (kapı)** | **10/10** | yatay 0,985; dikey 0,978 |
| 6 çevirme, 1 sn sonra bakarak | 6/6 | aynı |
| 0,6 sn arayla 10 hızlı çevirme, sonra 2 kontrol | 2/2 | aynı |
| Telefon yatayken alıcı uygulaması kapatılıp açıldı | yatay boyutla devam etti, sonra 2/2 | aynı |
| Kendi uygulamamız öndeyken 4 çevirme | 4/4 | 0,958–0,969 |

- İki cihazda da çökme kaydı yok; yakalama servisi hep açık kaldı.
- Telefonda kodlayıcının yenilenmesi 68–104 ms sürdü.

## Notlar
- **En-boy oranında ~%0,7 sapma:** kodlama boyutu 16'nın katına yuvarlandığı için (880×1920) görüntü olması gerekenden çok az dar. Gözle fark edilmez. Bu döndürmeden önce de vardı.
- İlk koşuda betik dikey görüntüyü "sorunlu" saydı (0,874). Neden, betiğin bu yuvarlamayı hesaba katmamasıydı; betik düzeltilip bütün koşular yinelendi.
- Arayüz bulgusu: gönderici ekranı yatayda kaydırılamıyor, alttaki düğmeler görünmüyor. Adım 9'da düzeltilecek.
- "Tek uygulama" paylaşımında boyut değişimi ve Android 13 ve öncesi yol cihazda denenmedi.

## Birim testleri
android-sender 64/64 geçti (3 yeni); `assembleRelease` ve release kontrolü geçti.
