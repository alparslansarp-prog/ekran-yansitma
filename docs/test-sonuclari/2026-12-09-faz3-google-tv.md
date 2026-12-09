# FAZ 3 — Gerçek Google TV'de görüntü, TLS ve ses ölçümleri

**Tarih:** 9 Aralık 2026
**Alıcı:** Grundig Google TV UHD+ (üretici Arçelik, Android 14 / API 34, 4K panel, arayüz 1920×1080).
Görüntü kod çözücü `OMX.MS.AVC.Decoder` (düşük gecikme modu açık), ses çıkışı TV hoparlörü.
**Gönderici:** Galaxy A37 (Android 17), debug derlemesi.
**Ağ:** paylaşımlı ofis Wi-Fi, TV ve telefon 5 GHz (5320 MHz), RSSI TV −64/−65, telefon −56/−61 dBm.
TV kablosuz adb ile bağlı (adb trafiği de aynı Wi-Fi'den geçti).

## Ölçüm yöntemi
- Görüntü: gösterim anı − yakalama anı (pts), saat farkı ping/pong ile (hata ≤ RTT/2, bu koşularda
  ≤ 9–20 ms). TV'nin kod çözücüsü geçerli gösterim zamanı bildiriyor (tablette olduğu gibi "tahmini"
  değil). **Panelin kendi işleme gecikmesi dahil değil** (kamera ile ölçülmedi).
- Ses: iki yöntem — pts tabanlı ve pts'den bağımsız bip ölçümü (bkz.
  2026-12-09-faz3-ses-tablet-wifi.md). Bip: telefonun hoparlör zaman damgası ile TV'nin çaldığı
  sesteki bip başlangıcı; kamera/mikrofonla doğrulanmadı.
- Hareket: görüntü testlerinde telefonda ana ekran kaydırma (60 sn); ses testlerinde test sinyali
  ekranı (saniyede bir bip + beyaz flaş).

## Görüntü gecikmesi (Oyun / sunum modu = beklemesiz)

| Koşu | Bağlantı | Kare | Medyan | p95 | Maks | Geç atlanan |
|---|---|---|---|---|---|---|
| tv1 | şifresiz TCP | 2819 | 60,1 ms | 81,7 ms | 297 ms | 32 |
| tvtls1 | TLS 1.3 (mTLS, parmak izi) | 3141 | 62,2 ms | 75,2 ms | 309 ms | 9 |

- Bölümler (tv1): ağ (yakalama → varış, kodlama dahil) medyan 28,4 ms; çözme 7,9 ms; kod
  çözücüye teslim → ekran ~23 ms.
- TLS'in gerçek cihazda belirgin maliyeti yok. TV'de sunucu tarafı TLS el sıkışması 88–134 ms.
- Her iki koşuda ağ takılması anları var (tek tek ~300 ms'lik tepeler).

## Ses

| Koşu | Durum | Uçtan uca ses (bip) medyan / p95 | Kesinti | Not |
|---|---|---|---|---|
| tvaud1 | eski tampon kuralı | 314 / 476 ms | 15–19 / 40 sn | 95–127 parça atıldı |
| tvaud3 | titreşim tamponu | 345 / 745 ms | 2–3 / 40 sn | bir ağ takılması p95'i büyüttü |
| tvfilm1 | Film modu | 330 / 406 ms | 2–3 / 40 sn | |
| tvgame1 | Oyun / sunum modu | 330 / 406 ms | — | sayaç başlangıç boşluğunu da sayıyordu |
| tvfilm2 | Film, 90 sn | 328 / 351 ms | 5 / 90 sn | sayaç başlangıç boşluğunu da sayıyordu |
| tvfilm3 | Film, 90 sn, düzeltilmiş sayaç | — | **3 / 90 sn** | ağ takılmasında hedef 274 → 410 ms |

TV'ye özgü bulgular:
- TV'nin ses donanımı gecikmesi ~98 ms (audio_flinger: mixPeriod 18 ms, HAL gecikmesi 99 ms; hızlı
  "fast mixer" yolu yok). Tablette bu ~20–40 ms'ydi.
- Uçtan uca ses ≈ telefonda yakalama hattı (~90–110 ms) + ağ + titreşim tamponu (~40–60 ms) +
  TV ses donanımı (~98 ms).
- **Ekran koruyucu hatası:** TV boşta kalınca ekran koruyucu açıldı ve alıcı ekranını kapattı;
  görüntü hiç çözülmedi. Alıcıya `FLAG_KEEP_SCREEN_ON` eklendi.

## Ses/görüntü senkronu (iki mod)

| Mod | Görüntü medyan | Ses−görüntü farkı (pts) | Ses (bip) |
|---|---|---|---|
| Film (varsayılan) | 277–279 ms (p95 304–406) | 3–27 ms | ~330 ms |
| Oyun / sunum | 62 ms (p95 81) | 212–239 ms | ~330 ms |

- Film modunda pts'ye göre senkron 3–27 ms. Bip ölçümü sesi pts'nin gösterdiğinden ~35 ms geç buluyor;
  buna göre gerçek fark ~40–60 ms (ses geride), panelin görüntü gecikmesi bunun bir kısmını telafi
  edebilir. İnsanlar ~125 ms'nin altındaki ses gecikmesini genelde fark etmez (ITU-R BT.1359); bu
  ölçümle değil **izleyerek doğrulanmalı**.
- Film modunda görüntü ~280 ms gecikiyor: dokunma/kaydırma tepkisi belirgin şekilde ağırlaşır.
  Oyun / sunum modu bunun için var.

## Değerlendirme (FAZ 3 kapısına göre)
- ✅ Gerçek Google TV'de görüntü akışı çalıştı ve gecikme ölçüldü: medyan ~60 ms, p95 ~75–82 ms
  (alt sınır: panel gecikmesi hariç). Hedef 150 ms'nin altında.
- ✅ TLS 1.3 gerçek cihazda doğrulandı.
- ✅ Ses: 90 sn'de 3 kesinti (ağ takılmalarıyla aynı anlarda). Proje sahibi TV'de kulakla dinledi:
  Film modu sorun yok; Oyun / sunum modu sorun yok, sesin geride olduğu beklendiği gibi fark ediliyor.
- ✅ Soru 4 (TCP→UDP ölçütü) tanımlandı ve onaylandı (docs/protokol.md bölüm 8); ölçümü FAZ 8'de.
- FAZ 3 kapısı proje sahibince onaylandı (9 Aralık 2026).
