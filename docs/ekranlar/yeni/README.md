# Yeni arayüz ekran görüntüleri ("C · Turkuaz vurgu")

21 Aralık 2026'da gerçek cihazlardan alındı: telefon Galaxy A37 5G (1080×2340), TV Grundig Google TV (1920×1080).
Release derlemeleri (yerel, debug anahtarıyla imzalı): gönderici sha1 `a59f0c58…`, alıcı `d9ec9f6f…`.
`tel-13` son göndericiyle, diğerleri bir önceki derlemeyle (`253889eb…`) alındı; aradaki tek fark `tel-13`'teki metindir.

Görüntülerdeki QR kodları ve PIN'ler **geçersizdir**: PIN'ler çekimden sonra yanlış denemelerle yenilendi,
QR tek kullanımlık ve 5 dakikalıktır, TV uygulaması çekimden sonra yeniden başlatıldı.

## Telefon

| Dosya | Ekran |
|---|---|
| tel-01-ilk-acilis | Eşleşmiş TV yok: 3 adım, "QR tara", ağdaki TV + "Eşleş", "PIN ile eşleş" |
| tel-02-ana-ekran | Hazır TV, "Yansıt", mod, "Başka bir TV ekle" |
| tel-03-pin-girme, tel-03b-pin-yazarken | PIN penceresi: altı kutu, klavye kendiliğinden açık |
| tel-04-qr-tarama | QR tarayıcı |
| tel-05-paylasim-yonlendirmesi | Android'in paylaşım penceresinden önceki tek cümlelik yönlendirme |
| tel-06-yansitma-film, tel-07-yansitma-oyun-sunum | Yansıtma sürerken ("Durdur") |
| tel-10-ayarlar, tel-11-ayarlar-unut-onayi | Ayarlar ve "Unut" onayı |
| tel-13-kamera-izni-reddedildi | Kamera izni reddedilince |
| tel-14-ses-izni-aciklamasi | Ses izni açıklaması |
| tel-16-pin-yanlis, tel-17-pin-kilitlendi | Yanlış PIN ve 3 yanlış sonrası bekleme |
| tel-19-liste-bos-tv-bulunamadi | TV bulunamadı |
| tel-20-uyari-tv-uygulamasi-kapali | Yansıtırken TV uygulaması kapandı |
| tel-23-uyari-wifi-kapali | Yansıtırken telefonun Wi-Fi'si kapandı |
| tel-26-uyari-ses-izni-yok | Ses izni verilmeden yansıtma |
| tel-27-durdu-tv-tanimiyor | Eşleşme TV'den silinmiş |
| tel-28-eslesti | PIN ile eşleşme tamam |
| tel-29-tv-agda-yok | Eşleşmiş TV ağda görünmüyor |

## TV

| Dosya | Ekran |
|---|---|
| tv-01-bekleme | Bekleme ekranı (QR) |
| tv-02-baglandi | "[ad] bağlandı" bildirimi |
| tv-03-mod-bilgisi | Mod bildirimi |
| tv-04-pin, tv-05-pin-kalan-deneme | PIN, QR'ın yerinde |
| tv-06-pin-kilidi | PIN kilidi geri sayımı (QR açık) |
| tv-07-eslesmis-cihazlar, tv-08-silme-onayi, tv-09-eslesmis-cihazlar-bos | Eşleşmiş cihazlar paneli |

## 22 Aralık 2026 eki

Gönderici `9490a550…`, alıcı `e36df816…` ile yenilendi: tel-01, tel-02, tel-03, tel-04, tel-10, tel-20,
tel-23, tel-26, tel-28, tel-29, tv-04. Yeni: `tel-01b-ilk-acilis-buyuk-yazi` (yazı tipi 1,3 kat),
`tel-01c-ilk-acilis-hareketle-gezinme`, `tel-02c-ana-ekran-hareketle-gezinme`,
`tel-29b-tv-agda-yok-yine-de-dene`. Diğer görüntüler 21 Aralık derlemesinden.

Gönderici `9034210b…` (0.9.1) ile eklendi: `tel-31-tv-ekran-koruyucuda` (TV ekran koruyucudayken bağlanınca
uyarı), `tel-32-tv-donmus-baglaniliyor` (alıcı donmuşken "TV'ye bağlanılıyor…"; bulgu:
docs/test-sonuclari/2026-12-22-tam-tur-ve-magaza-gorselleri.md).

## Alınamayanlar

Ekran kilidiyle durma, devralma ("… tarafından devralındı"; başka birinin cihaz adı göründüğü için), çözücü hatası,
"TV aranıyor…" (kısa sürdüğü için) ve Android'in kendi pencereleri (izin, paylaşım) bu turda çekilmedi.
Eski arayüzdeki karşılıkları `docs/ekranlar/telefon/` ve `docs/ekranlar/tv/` altında.
