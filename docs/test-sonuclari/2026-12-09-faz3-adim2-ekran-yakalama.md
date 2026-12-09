# FAZ 3 / Adım 2 — Ekran yakalama + H.264 kodlama (ağ yok)

Tarih: 9 Aralık 2026
Ortam: **GERÇEK CİHAZ** — gönderici telefon. Ağ aktarımı yok; kodlanan kareler yalnızca sayıldı.

| | |
|---|---|
| Cihaz | Samsung Galaxy A37 5G (SM-A376B/DS), Android 17 / API 37, Exynos 1580 (s5e8845), ekran 1080×2340, 120 Hz |
| Uygulama | android-sender debug, targetSdk 36 |
| Kodlayıcı | `c2.exynos.h264.encoder` (donanım), High profil, B kare yok, VBR |
| Ayar | 880×1920, hedef 60 fps, 8 Mbit/sn, anahtar kare aralığı 2 sn |

## Akış
Bildirim izni → sistem ekran paylaşım penceresi ("Tüm ekranı paylaş" seçildi) → `mediaProjection` ön plan servisi → kodlayıcı.
Android 17'de akış sorunsuz çalıştı; çökme yok. "Durdur" düğmesi servisi kapattı.

## Ölçümler (logcat, saniyelik kümülatif sayaçtan)

| Durum | KEY_MAX_FPS_TO_ENCODER yok | KEY_MAX_FPS_TO_ENCODER = 60 |
|---|---|---|
| Kaydırma (Ayarlar listesi) | ~93–119 kare/sn | **59–61 kare/sn** |
| Anahtar kare (kaydırırken) | ~1,2 sn'de bir | **2 sn'de bir** |
| Uygulama ekranı (yazı 1 sn'de bir değişiyor) | ~11–12 kare/sn | ~10–11 kare/sn |
| Tamamen durgun ekran | — | **0 kare/sn** (son değişiklikten ~1 sn sonra) |
| Bit hızı (kaydırırken, anlık) | ~1–2 Mbit/sn | ~3–5 Mbit/sn |

## Bulgular
1. `KEY_FRAME_RATE` yalnızca ipucu; 120 Hz ekranda kodlayıcıya ~100 kare/sn gidiyordu. `KEY_MAX_FPS_TO_ENCODER` ile 60'a sınırlandı (düzeltildi).
2. Anahtar kare aralığı kodlayıcıda kare sayısıyla hesaplanıyor (2 sn × 60 = 120 kare); fps sınırlanınca 2 sn'ye oturdu.
3. `KEY_REPEAT_PREVIOUS_FRAME_AFTER` son kareyi yalnızca ~10 kez (~1 sn) tekrarlıyor; ekran tamamen durgunsa kare gelmiyor.
   **Sonuç:** sonradan bağlanan alıcıya anahtar kare üretilemez → 3. adımda çözülmeli
   (aday: bağlantıda VirtualDisplay yüzeyini ayırıp yeniden bağlayarak yeni kare zorlamak; denenmedi).

## Test edilmeyenler
Bildirimdeki "Durdur" düğmesi, sistemin yakalamayı durdurması (durum çubuğu), ekran döndürme, ses, uzun süreli çalışma, ısınma.
