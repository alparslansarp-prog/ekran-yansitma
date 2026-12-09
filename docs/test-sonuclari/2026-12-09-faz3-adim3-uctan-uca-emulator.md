# FAZ 3 / Adım 3 — Uçtan uca görüntü (şifresiz TCP prototipi)

Tarih: 9 Aralık 2026

> **ÖNEMLİ:** Bu test Wi-Fi üzerinden DEĞİL, USB + adb port yönlendirmesi üzerinden yapıldı ve alıcı
> **EMÜLATÖR**dü. Gecikme ölçülmedi. Bu sonuçlar ne Wi-Fi performansını ne TV gecikmesini gösterir;
> yalnızca kodun uçtan uca çalıştığını gösterir. Tablet testi (Wi-Fi) ayrıca yapılacak.

| | |
|---|---|
| Gönderici | Galaxy A37 5G (SM-A376B), Android 17, android-sender debug |
| Alıcı | Google TV emülatörü `GoogleTV_API36` (bilgisayarda), tv-receiver debug, yazılım kod çözücü `c2.goldfish.h264.decoder` (düşük gecikme modu yok) |
| Yol | telefon `127.0.0.1:47800` → `adb reverse` → bilgisayar → `adb forward` → emülatör `:47800` (USB kablosu) |
| Commit | bu adımın commit'i |

## Sonuçlar

| Test | Sonuç |
|---|---|
| Bağlantı + ilk görüntü | Çalıştı: alıcıda 880×1920, en-boy oranı doğru, bozulma yok |
| Kaydırma sırasında alıcıda gösterilen kare/sn | 60 (alıcı sayacı), atılan kare 0 |
| Durgun ekranda alıcıda kare/sn | ~10 (son karenin tekrarı) |
| Alıcı kapatılıp açıldı, telefon ekranı durgunken | Gönderici ~2 sn'de yeniden bağlandı, yeni anahtar kare geldi, görüntü göründü (bkz. not 1) |
| Gönderici "Durdur" | İki taraf da temiz kapandı, çökme yok |
| Güvenli ekran (Ayarlar alt sayfası) | Telefonun kendi ekran görüntüsünde de siyah → yansıtmada da siyah. Beklenen davranış (FLAG_SECURE), hata değil |

Not 1: Bağlantıdan hemen önce telefonda birkaç kare değişmişti; anahtar kare büyük olasılıkla
`forceKeyframe()` (VirtualDisplay yüzeyini ayırıp yeniden bağlama) ile üretildi, ancak deney tam temiz değildi.
Tablet testinde tekrar doğrulanmalı.

## Kural kontrolü: şifresiz TCP yalnızca debug'da

`apkanalyzer` ile doğrulandı:

| APK | `PlainTcp*` sınıfları | `INTERNET` izni |
|---|---|---|
| android-sender debug | var | var |
| android-sender release | **yok** | **yok** |
| tv-receiver debug | var | var |
| tv-receiver release | **yok** | **yok** |

## Test edilmeyenler
Wi-Fi üzerinden aktarım, gerçek cihazda kod çözme (tablet), gecikme, ses, ekran döndürme, zayıf ağ, uzun süre.
