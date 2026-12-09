# FAZ 2 — Boş uygulamaların ilk çalıştırılması

Tarih: 9 Aralık 2026
Ortam: **EMÜLATÖR** — gerçek cihazda test EDİLMEDİ.

| | |
|---|---|
| Emülatör | `GoogleTV_API36` (system-images/android-36/google-tv/x86_64 r4, tv_1080p, WHPX hızlandırma) |
| Bilgisayar | Windows 11, i7-10510U, 11,8 GB RAM |
| Commit | `6db1a04` |

## Sonuçlar

| Uygulama | Derleme | Birim testi | Lint | Yükleme | Açılış | Çökme |
|---|---|---|---|---|---|---|
| android-sender (debug) | Başarılı | 2/2 | — | Başarılı | Başarılı (~3,2 sn soğuk açılış) | Yok |
| tv-receiver (debug) | Başarılı | 2/2 | 0 hata, uyarılar var | Başarılı | Başarılı (~3,3 sn soğuk açılış) | Yok |

- tv-receiver, Google TV başlatıcısında (`LEANBACK_LAUNCHER`) listeleniyor.
- Açılış süreleri emülatörde ve debug derlemede ölçüldü; gerçek cihaz performansı hakkında bilgi vermez.

## Bulunan sorunlar

1. TV'de "OK" düğmesinde D-pad odak göstergesi görünmüyor (şablondaki Material 3 bileşeni). FAZ 5'te Compose for TV bileşenleriyle çözülecek.

## Gerçek cihaz testi (9 Aralık 2026, 11:38)

Cihaz: **Samsung Galaxy Tab S10+ (SM-X820), Android 16 / API 36**, USB ile bağlı. Commit `c1af13f` APK'ları.

| Uygulama | Yükleme | Açılış | Soğuk açılış süresi | Çökme |
|---|---|---|---|---|
| android-sender (debug) | Başarılı | Başarılı, ön planda | 397 ms | Yok |
| tv-receiver (debug) | Başarılı | Başarılı, ön planda | 365 ms | Yok |

Doğrulama: `am start -W` durumu `ok`, süreç çalışıyor, `mCurrentFocus` uygulamanın penceresi, crash log boş, ekran görüntüsü kontrol edildi.
Yalnızca "açılıyor ve çökmüyor" test edildi; dokunma, döndürme vb. test edilmedi.

Bulunan sorun:
2. Tablette açık temada üst çubuk başlığının kontrastı çok düşük (şablonun dinamik renk teması). FAZ 9 arayüz işinde düzeltilecek.
