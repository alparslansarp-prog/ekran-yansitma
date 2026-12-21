# Arayüz yenileme, adım 2: düzeltmeler ve kalan ekranlar (21 Aralık 2026)

Yalnız görünüm ve düzen değişti; protokol ve bağlantı mantığına dokunulmadı.

## Proje sahibinin beş düzeltmesi

1. **Rakamlar Inter.** Tema stillerinin hepsi Inter oldu; Space Grotesk yalnız rakam içermeyen başlıklarda
   elle verilir (`headingFamily(metin)`: rakam varsa Inter). PIN (TV ve telefon) eş genişlikli rakamlarla (`tnum`).
   Adım numaraları, geri sayım, "Galaxy A37 5G" gibi cihaz adları Inter. Pencere başlıkları cihaz adı
   içerebildiği için hepsi Inter (tutarlılık için; karar benim, değiştirilebilir).
2. **TV 3. adım:** "Soldaki kodu okutun ya da listeden bu TV'yi seçin"; notun altında "Bu TV'nin adı: [ad]".
3. **PIN görünürken TV 3. adım:** "Telefonda soldaki PIN'i girin"; PIN kalkınca eski metin.
4. **Telefon ilk açılış:** alttaki ikinci "QR tara" kaldırıldı; "Eşleş" diğer çerçeveli düğmelerle aynı
   (2 dp lacivert çerçeve). Gezinme çubuğu düzeltmesinden sonra yeniden çekildi (`tel-01`).
5. **"Son bağlantı: 21 Ara 2026":** bu, kaldırılan satır değil. Aşağıda.

### "Son bağlantı" satırı

- **Kaldırılan:** bekleme ekranındaki "Son bağlantı: …" satırı. Tarih değil, son bağlantının **bitiş nedenini**
  gösteriyordu; olağan bir "Durdur"dan sonra bile hata gibi okunan bir metin kalabiliyordu. Artık yalnız debug
  derlemesinde görünür.
- **Duran:** "Eşleşmiş cihazlar" panelinde her cihazın altındaki "Son bağlantı: [tarih]". Doğru bilgidir
  (o cihazın en son bağlandığı gün) ve hangi kaydın silineceğine karar vermeye yarar. Değiştirilmedi.

## Kalan ekranlar

- Telefon: PIN penceresi (altı kutu, klavye kendiliğinden açılır), QR tarayıcı, ayarlar, uyarılar (yansıtma
  sırasında beyaz kutuda), "Yansıtma durdu" kartı, paylaşım yönlendirmesi.
- TV: eşleşmiş cihazlar paneli ve silme onayı (lacivert zemin, odak turkuaz), bildirimler.

## Onay bekleyen yeni ya da değişen metinler

| Yer | Metin |
|---|---|
| Paylaşım yönlendirmesi (yeni) | "Tüm ekranı paylaşın" / "Açılacak pencerede “Tüm ekranı paylaş”ı seçin; yoksa TV'de yalnızca tek bir uygulama görünür." |
| PIN ile eşleşince | "Eşleşti. Yansıtmak için Yansıt'a basın." |
| Kamera izni reddi | "QR olmadan da eşleşebilirsiniz: “PIN ile eşleş”e dokunun ve TV ekranında görünen PIN'i girin." |

Paylaşım yönlendirmesi Android 14+ cihazda, ilk başarılı yansıtmaya kadar gösterilir; sonra bir daha çıkmaz
(tarifte süre yazmıyordu; karar benim).

## Testler

- İki uygulamada `testDebugUnitTest assembleRelease check`: geçti, 0 hata (release kontrolü dahil).
  Yeni birim testleri: `HeadingFontTest` (iki uygulama), `ShareHintTest`.
- APK'lar (yerel release, debug anahtarıyla imzalı): gönderici sha1 `a59f0c58…`, alıcı `d9ec9f6f…`;
  cihazlardaki dosyaların sha1'i doğrulandı.

### Cihazda denenen (A37 → Grundig Google TV, ofis Wi-Fi)

- PIN ile eşleşme: yanlış PIN ("Kalan deneme: 2"), 3 yanlışta 30 sn kilit (TV'de geri sayım kutuda, QR açık),
  doğru PIN ile eşleşme. PIN penceresinde kutuya dokunmadan yazılabildi.
- "Yansıt" → yönlendirme (bir kez) → yansıtma; mod değişimi; "Durdur" (yakalama servisi 0).
- Uyarılar: telefonun Wi-Fi'si kapalı, TV uygulaması kapalı (ikisinden de kendiliğinden döndü), ses izni yok,
  kamera izni reddi, TV'de eşleşme silinince "TV tanımıyor", TV ağda yok, TV bulunamadı.
- TV: eşleşmiş cihazlar paneli, silme onayı, boş liste; PIN görünürken ve kalkınca 3. adım metni.

### Bu APK'larla denenmeyen

QR ile eşleşme (kamerayla), bildirimden "Durdur", arka planda "Durdur", gecikme ölçümü, kulakla dinleme,
ekran kilidi, devralma, ekran döndürme, karanlık odada parlaklık. Hepsi arayüz bitince tek turda.
Wi-Fi kapat-aç yalnız uyarı metni için bir kez yapıldı; süre ölçülmedi.

## Bilinen kusurlar

- QR tarayıcıda durum çubuğu şeridi ve gezinme çubuğu kamera görüntüsünün dışında kalıyor (`tel-04`); kozmetik.
- İlk açılış ekranında "PIN ile eşleş" ilk bakışta gezinme çubuğunun üstünde yarım görünür; sayfa kayar (`tel-01`).
- 30 görüntünün 12'sine gözle bakıldı; kalanlar ekrandaki metinler okunarak doğrulandı.

## Görüntüler

`docs/ekranlar/yeni/` (21 telefon, 9 TV; liste `README.md`). Görüntülerdeki QR ve PIN'ler geçersizdir.
