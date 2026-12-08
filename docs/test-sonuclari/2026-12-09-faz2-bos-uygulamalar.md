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

## Bekleyen

- **FAZ 2 kapısı için gerekli:** android-sender'ın gerçek Android tablette çalıştırılması. Tablet şu an yok.
