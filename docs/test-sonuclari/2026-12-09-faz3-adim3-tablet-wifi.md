# FAZ 3 · Adım 3 — Gerçek cihazlar, Wi-Fi üzerinden uçtan uca görüntü

> **GERÇEK CİHAZ · TABLET ALICI · Wi-Fi**
> Bu bir **TV testi değildir**. Buradaki hiçbir sonuç Google TV performansı olarak raporlanamaz.
> **Uçtan uca gecikme bu testte ölçülmedi** (ölçüm altyapısı bir sonraki adım).

- **Tarih:** 2026-12-09
- **Derleme:** debug (şifresiz TCP prototipi, port 47800)

## Cihazlar ve ağ

| Rol | Cihaz | Android | IP |
|---|---|---|---|
| Gönderici | Samsung Galaxy A37 5G (SM-A376B/DS) | 17 | 192.168.16.121 |
| Alıcı | Samsung Galaxy Tab S10+ (SM-X820) | 16 | 192.168.16.111 |

- İki cihaz da aynı paylaşımlı ofis Wi-Fi ağında (5 GHz, 802.11ac).
- İki cihaz da test sırasında USB ile PC'ye bağlıydı. USB yalnızca adb komutları ve log için kullanıldı; görüntü Wi-Fi üzerinden gitti.

## Ağ ölçümü (tabletten telefona ping)

| Durum | Paket | Kayıp | RTT min / ort / maks |
|---|---|---|---|
| Boşta | 20 | %10 | ort 69 ms, maks 224 ms |
| Yayın sırasında | 40 | %0 | 3,4 / 41,3 / 232 ms |

Ağdaki gecikme çok dalgalı: en düşük 3 ms, ama 200 ms'yi aşan sıçramalar var. Bunun Wi-Fi güç tasarrufundan mı yoksa ağın kendisinden mi kaynaklandığı henüz araştırılmadı.

## Sonuçlar

- **Bağlantı:** tablet göndericiyi gördü ("Gonderici baglandi: 192.168.16.121") ve görüntü ekranda göründü. ✅
- **Kod çözücü:** `c2.mtk.avc.decoder`. Düşük gecikme modu yok, `FEATURE_LowLatency` desteklenmiyor.
- **Görüntü boyutu:** 880×1920 (telefonun 1080×2340 ekranından ölçeklendi).
- **Hareket testi:** telefonda uygulama çekmecesi 10 kez aşağı-yukarı kaydırıldı.
  - Göndericide kodlanan kare sayısı saniyede yaklaşık 50, 53, 35, 41, 41, 37, 42 ve 40 oldu.
  - Tablet ekranındaki sayaç 42 fps gösterdi.
  - Emülatör/USB testindeki 60 fps'in altında kaldı (aşağıdaki açık konulara bakın).
- **Kayıp ve düşen kare:** göndericide kuyruk-dolu uyarısı yok, alıcıda düşen kare uyarısı yok.
- **Durdurma:** göndericide "Durdur" butonuna basınca tablet "normal kapanis" kaydetti ve servis kapandı.
- **Çökme:** her iki cihazın crash günlüğü boş. ✅

## Açık konular

1. **Gecikme ölçülmedi.** Sıradaki iş kontrol kanalında ping/pong, ClockSync ve pts eşlemesi (docs/protokol.md, bölüm 7).
2. **Hareketli ekranda fps 35–53.**
   - Hedef 60. Kaynak belirsiz: telefonun kendi yenileme hızı, kodlayıcı ya da VirtualDisplay olabilir.
   - Ağ olası görünmüyor, çünkü kuyruk hiç dolmadı.
   - Araştırılacak.
3. **Görev çubuğu çakışması.** Samsung görev çubuğu görüntünün alt kısmını kapatıyor. Alıcıya tam ekran (immersive) modu eklenecek.
4. **Wi-Fi RTT sıçramaları (200 ms üzeri).** Gecikme ölçümünü etkileyebilir. Ölçüm her zaman cihaz ve ağ bilgisiyle birlikte raporlanacak.
5. **TV testi hâlâ gerekli.** FAZ 3 kapısı gerçek bir Google TV cihazında ölçüm istiyor.
