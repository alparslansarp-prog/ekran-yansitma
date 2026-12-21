# Ekran görüntüleri (21 Aralık 2026)

Dondurulan sürümlerden alındı: gönderici `9de2dcb3…` (Galaxy A37 5G, Android 17), alıcı `f2139b76…`
(Grundig Google TV, Android 14). Hepsi adb ile gerçek cihazdan; kod değişmedi. TV görüntüleri 1920×1080,
telefon görüntüleri 1080×2340. Bildirim görüntüleri, başka uygulamaların bildirimleri görünmesin diye kırpıldı.

Görüntülerdeki QR kodu ve PIN geçersizdir: çekimden sonra TV uygulaması yeniden başlatıldı, PIN kullanıldı.

## Telefon (`telefon/`)

| Dosya | Ekran |
|---|---|
| tel-01-ilk-acilis-yeni-tv.png | İlk açılış: eşleşme yok, ağda yeni TV ("Eşleş") |
| tel-02-cihaz-listesi-dolu.png | Cihaz listesi dolu: eşleşmiş TV ("Bağlan"), mod seçimi |
| tel-03-pin-girme.png | PIN girme penceresi |
| tel-04-qr-tarama.png | QR tarama (kamera) |
| tel-05-sistem-paylasim-penceresi.png | Android'in ekran paylaşımı penceresi (sistem) |
| tel-06-yansitma-film.png | Yansıtma sırasında, Film modu |
| tel-07-yansitma-oyun-sunum.png | Yansıtma sırasında, Oyun / sunum modu (mod seçimi) |
| tel-08-bildirim.png | Yansıtma bildirimi (kapalı) |
| tel-09-bildirim-durdur.png | Yansıtma bildirimi, "Durdur" düğmesiyle |
| tel-10-ayarlar.png | Ayarlar: görünen ad, eşleşmiş TV'ler, gizlilik politikası |
| tel-11-ayarlar-unut-onayi.png | Ayarlar: "unutulsun mu?" onayı |
| tel-12-kamera-izni-sistem-penceresi.png | Kamera izni (sistem), "QR tara"ya basınca |
| tel-13-kamera-izni-reddedildi.png | Kamera izni reddedildi: PIN yolu açıklaması |
| tel-14-ses-izni-aciklamasi.png | Ses izni açıklaması (bizim metin) |
| tel-15-ses-izni-sistem-penceresi.png | Ses izni (sistem) |
| tel-16-pin-yanlis.png | Yanlış PIN, kalan deneme |
| tel-17-pin-kilitlendi.png | 3 yanlış PIN: 30 sn bekleme |
| tel-18-liste-araniyor.png | Cihaz listesi boş: "TV aranıyor…" |
| tel-19-liste-bos-tv-bulunamadi.png | Cihaz listesi boş: "TV bulunamadı" |
| tel-20-uyari-tv-uygulamasi-kapali.png | Uyarı: TV uygulaması kapalı |
| tel-22-uyari-tv-ekran-koruyucuda.png | Uyarı: TV ekran koruyucuda |
| tel-23-uyari-wifi-kapali.png | Uyarı: telefon Wi-Fi'ye bağlı değil |
| tel-25-bildirim-yansitma-durdu.png | "Yansıtma durdu" bildirimi |
| tel-26-uyari-ses-izni-yok.png | Yansıtma sırasında "Ses: kapalı" (izin verilmedi) |
| tel-27-durdu-tv-tanimiyor.png | "Yansıtma durdu": TV eşleşmeyi silmiş, "Yeniden eşleş" |
| tel-28-eslesti.png | PIN ile eşleşme tamam |
| tel-29-liste-eslesmis-agda-yok.png | Eşleşmiş TV ağda görünmüyor |
| tel-30-qr-baglantisi-onayi.png | Telefon kamerasıyla okunan QR bağlantısının onayı |

## TV (`tv/`)

| Dosya | Ekran |
|---|---|
| tv-01-bekleme-qr.png | Bekleme ekranı: QR, eşleşmiş cihazlar düğmesi |
| tv-02-baglandi-bildirimi.png | Bağlanınca: "[ad] bağlandı" + mod bilgisi |
| tv-03-baglaninca-film.png | Yansıtma (bildirimler kaybolduktan sonra) |
| tv-04-mod-bilgisi-oyun.png | Mod bilgisi: Oyun / sunum |
| tv-05-mod-bilgisi-film.png | Mod bilgisi: Film |
| tv-07-eslesmis-cihazlar.png | Eşleşmiş cihazlar paneli |
| tv-08-eslesmis-cihaz-silme-onayi.png | Silme onayı |
| tv-10-ekran-koruyucu-sonrasi-duragan-siyah.png | Ekran koruyucudan çıkınca, telefon ekranı durağanken: siyah (aşağıdaki nota bakın) |
| tv-11-ekran-koruyucu-sonrasi-goruntu.png | Aynı oturum, telefonda ekran değişince: görüntü geldi |
| tv-12-eslesmis-cihazlar-bos.png | Eşleşmiş cihazlar paneli, boş |
| tv-13-pin-gosterimi.png | Bekleme ekranı + PIN paneli |
| tv-14-pin-kalan-deneme.png | PIN paneli, kalan deneme |
| tv-15-pin-kilidi.png | 3 yanlış PIN: PIN kilidi |

## Alınamayanlar

- **TV çözücü hatası uyarısı:** TV yeniden başlatıldıktan sonra çözücü çalışıyor; hata kod değiştirmeden üretilemiyor.
  Metin 21 Aralık'ta ekranda okunmuştu ama görüntüsü alınmamıştı.
- **Ekran kilitlenince durma:** telefon adb ile kilitlenmedi (ekran kapandı, kilit devreye girmedi; yansıtma sürdü).
- **Devralma ("… tarafından devralındı"):** ikinci gönderici (tablet) gerekir; tablet kullanılmadı.
- **Sürüm uyuşmazlığı, "güvenlik doğrulaması tutmadı" gibi seyrek hatalar:** üretilmedi.
- Google TV'nin ekran koruyucusunun kendisi kaydedilmedi (bizim ekranımız değil; ağ adını gösteriyor).

## Çekim sırasında görülenler

- **Ekran koruyucudan çıkınca siyah ekran (ekran görüntüsünde; panelde gözle doğrulanmadı):** TV ekran koruyucudayken
  telefon bağlandı, kumandada Tamam'a basıldı. Telefon "Ekranınız TV'ye yansıtılıyor" dedi ama TV görüntüsü en az 40 sn
  siyah kaldı; telefonda ekran değişince (bir düğmeye dokunulunca) görüntü geldi. Telefon ekranı durağanken yeni kare
  gelmediği için olabilir; docs/yapilacaklar.md'deki "arka plandan dönünce anahtar kare istenmeli" maddesiyle ilgili.
- **TV'de PIN paneli QR panelinin üstüne biniyor** (tv-13).
