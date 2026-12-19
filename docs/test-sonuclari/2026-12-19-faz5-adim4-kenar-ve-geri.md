# FAZ 5 adım 4: kenar taşması ve "Geri" tuşu (19 Aralık 2026)

Cihazlar: alıcı Grundig Google TV (Android 14), release, sha1 `b219469b…`; gönderici Galaxy A37 5G (yüklü olan
`226739f7…`, değiştirilmedi). Ofis Wi-Fi'si. Tuşlar adb ile gönderildi (gerçek kumanda değil).

## Kenar taşması (TV-OV)

Güvenli alan: kenarlardan %5 (1920×1080'de yanlarda 96 px, üst-altta 54 px). Sınırlar `uiautomator` ile okundu.

| Ekran | Önce | Sonra |
|---|---|---|
| Bekleme ekranı, sol üst sütun | sol 48, üst 48 (**taşıyor**) | sol 96, üst 56 (**geçti**) |
| Bekleme ekranı, QR kutusunun yazıları | sağ 104, alt 104 | aynı (geçti) |
| Yansıtma sırasındaki bilgi satırı | — | sol 112, üst 72 (geçti) |

PIN, PIN kilidi ve eşleşmiş cihaz panelleri TV'de bu adımda ölçülmedi; kodda boşlukları 32–48 dp + iç boşluk.

## Geri tuşu (TV-DB)

- Yansıtma sırasında "Geri": TV ana ekranı (`launcherx/.home.HomeActivity`). **Geçti.**
- Etkinlik kapandığı için sunucu ve yayın **hemen** kapandı (60 sn beklenmeden); telefonda "TV'deki Ekran Yansıtma
  uygulaması kapalı… kendiliğinden devam eder" mesajı.
- Yaklaşık 70 sn sonra TV uygulaması açılınca yansıtma kendiliğinden devam etti.
- "Durdur" sonrası: servis kaydı 0, ekran yakalama kaydı 0.
- Bekleme ekranında "Geri" 16 Aralık'ta denenmişti (geçti).

## Görülen, düzeltilmeyen

- Release'te yansıtılan görüntünün üstünde sürekli bir bilgi satırı duruyor (IP, çözünürlük, kare hızı, gecikme).
  Proje sahibine soruldu.
- Bekleme ekranında teknik satırlar var (TLS, parmak izi, IP).
