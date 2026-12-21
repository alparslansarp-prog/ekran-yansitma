# Arayüz yenileme, adım 1–2: tema, telefon ana ekranı, TV bekleme ekranı (21 Aralık 2026)

Yön: "C · Turkuaz vurgu" (proje sahibinin tarifi, bağlayıcı). Protokol ve bağlantı mantığı değişmedi; yalnız görünüm
ve düzen. **Onay bekliyor:** proje sahibi iki ekranı onaylayınca diğer ekranlara geçilecek.

## Ne değişti

- **Tema (iki uygulama):** `ui/theme/Color.kt` (`Brand`: turkuaz `#29F8DE`, lacivert `#020459`, beyaz, ikincil
  `#474C7C` / `#C5CAF5`, segment `#EEF1F7`), `Type.kt` (başlıklar Space Grotesk 700, gövde Inter), `Theme.kt`
  (tek sabit palet; telefonun koyu modu paleti değiştirmez).
- **Telefon:** `ui/main/HomeParts.kt` (üst satır, başlık, 176 dp yuvarlak ana düğme, adımlar, mod segmenti),
  `HomeTarget.kt` (üst alanda hangi TV'nin öne çıkacağı; birim testli), `MainScreen.kt` (yalnız düzen bölümü),
  `MainSections.kt`, `StatusCard.kt`. Simgeler `res/drawable/ic_tv|ic_stop|ic_qr|ic_settings.xml`.
- **TV:** `ui/main/WaitingScreen.kt` (sol turkuaz panel: QR/PIN kutusu; sağ lacivert panel: üç adım),
  `MainScreen.kt`, `PairedDevices.kt` (lacivert zemin, yeni düğme).

## Eklenen dosyalar (yazı tipleri)

Kaynak: Google Fonts deposu (github.com/google/fonts, `ofl/spacegrotesk`, `ofl/inter`). İkisi de değişken yazı tipi
(tek dosya, ağırlık ekseni). Lisans metinleri: docs/lisanslar/.

| Dosya (iki uygulamada `res/font/`) | Boyut | Lisans | SHA-256 |
|---|---|---|---|
| `space_grotesk.ttf` | 136 676 bayt | SIL OFL 1.1 | `acad6de1…bd79f72` |
| `inter.ttf` | 876 576 bayt | SIL OFL 1.1 | `29160a80…c559031` |

Simgeler Material Symbols çizimleridir (Apache 2.0), elle vektör olarak yazıldı; kütüphane eklenmedi.
APK boyutu: gönderici 4,02 → 4,56 MB, alıcı 2,23 → 2,83 MB (büyük kısmı Inter).

## Kapanan FAZ 5 maddeleri

- **PIN paneli QR'ın üstüne biniyordu:** PIN artık QR'ın yerinde, aynı kutuda (docs/ekranlar/yeni/tv-pin.png).
- **"[ad] bağlandı" yazısı bekleme ekranının üstüne biniyordu:** bildirimler yalnız yansıtma sırasında gösteriliyor.
- **Yanıltıcı "Son bağlantı: …" satırı:** release'te gösterilmiyor (yalnız debug). "Bağlantı yöntemi: TLS 1.3" de.

## Tariften bilerek ayrılan iki nokta (karar proje sahibinde)

1. **TV 3. adım:** tarifte "listeden [TV adı]'nı seçin". Ek, ada göre değişir (Salon'u, Mutfak'ı, Oturma Odası'nı);
   yanlış ek çıkmasın diye şimdilik "listeden “Oturma Odası” adını seçin" yazıldı.
2. **PIN kilidi geri sayımı:** tarifte "bu kutuda". Kilit sırasında QR yolu açık kaldığı için QR kutudan
   kaldırılmadı; küçültüldü ve altına "PIN kilitli: N sn" yazıldı. (Cihazda bu durumun görüntüsü alınmadı.)

## Test

- Birim testleri: iki uygulamada 148 test, hata yok (yeni: `HomeTargetTest`, 5 test). `assembleRelease` + `check`
  (release kontrolü dahil) geçti.
- APK'lar (R8'li release, debug anahtarıyla imzalı): gönderici sha1 `a870fbd0…`, alıcı `d085edfe…`; cihazlardaki
  dosyaların sha1'i aynı.
- **Cihazda (Galaxy A37 5G → Grundig Google TV, ofis 5 GHz):** PIN ile eşleşme (bir yanlış, sonra doğru PIN),
  "Yansıt" → TV'de görüntü ve "bağlandı" + mod bildirimi, yansıtma sırasında mod değişimi, "Durdur" → yakalama
  servisi 0. Türkçe karakterler (ı, İ, ş, ğ, ç, ö, ü) iki yazı tipinde de doğru çıkıyor (ekran görüntülerinde).
- **Yapılmayanlar:** gecikme ölçümü ve dinleme yinelenmedi; QR ile eşleşme, bildirimden "Durdur", Wi-Fi kapat-aç bu
  APK'larla denenmedi. Bunlar arayüz bitince yapılacak telefon turunda.
- **Karanlık odada parlaklık:** adb ile ölçülemez; proje sahibinin gözle bakması gerekir (TV'nin %39'u `#29F8DE`).

## Görüntüler (docs/ekranlar/yeni/)

`tel-ana-ekran.png`, `tel-yansitma.png`, `tel-ilk-acilis.png`, `tv-bekleme.png`, `tv-pin.png`,
`tv-pin-kalan-deneme.png`, `tv-baglandi.png`, `tv-mod-bilgisi.png`, `tv-eslesmis-cihazlar.png`, `tv-silme-onayi.png`.
Görüntülerdeki QR ve PIN geçersizdir (PIN kullanıldı; QR 5 dakikada bir yenilenir).

Bilinen eksikler (sonraki adımda): pencereler (PIN kutucukları, paylaşım yönlendirmesi), Ayarlar, "Eşleşti" metnindeki
"listede Bağlan'a basın" ifadesi, `tel-ilk-acilis.png` gezinme çubuğu düzeltmesinden önce çekildi.
