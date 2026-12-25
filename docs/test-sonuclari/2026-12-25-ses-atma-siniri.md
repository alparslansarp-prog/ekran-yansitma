# Ses atma sınırı moda göre ayrı, önce/sonra ölçümü ve tam tur (0.9.5, 25 Aralık 2026)

**Alıcı:** Beko Google UHD TV (Android TV 14), "Oturma Odası", **modeme kabloyla bağlı** (192.168.1.100).
**Göndericiler:** Galaxy A37 5G ve Galaxy Tab S10+, ikisi de 5 GHz (5220 MHz), sinyal −44…−50 dBm.
**Ağ:** ev modemi (tek ağ adı). **Sürüm: 0.9.5 / versionCode 6**, yerel release (debug anahtarıyla imzalı):
gönderici sha1 `489edabb…`, alıcı `85afed30…` (alıcıda yalnız sürüm numarası değişti). "Önce" ölçümleri 0.9.4
(gönderici `d59070c2…`).

Tablet alıcıda ölçüm yok; bütün sayılar TV'de. **Dinleme yapılmadı, panelde gözle bakılmadı, QR kamerayla
okutulmadı** (proje sahibinde). A37 bu oturumda USB kablosuz, kablosuz adb ile sürüldü (önceki ölçümlerde kabloluydu).

## 1. Değişiklik

Gönderici, gönderilemeden bekleyen ses karesini belli bir yaştan sonra atıyor. Sınır görüntüyle ortak tek sabitti
(150 ms). Ses kuyruğa zaten ≈ 117 ms yaşında geldiği için, 33 ms'den uzun süren her yazma (büyük bir görüntü karesi)
arkasındaki sesi attırıyordu.

- Yeni dosya `android-sender/.../stream/FrameAgeLimits.kt`: görüntü sınırı 150 ms (değişmedi), ses sınırı moda göre.
- `StreamClient.kt`: yaş denetimi bu dosyaya bağlandı; mod oturum sırasında değişirse sınır da hemen değişir.
- **Film: 150 → 400 ms.** Alıcıdaki ses zamanlayıcı (`PlayoutScheduler`) geç gelen sesi olağan varış gecikmesinin
  (≈ 122 ms) en çok 300 ms üstüne kadar tamponla karşılayabiliyor; ≈ 420 ms'den yaşlı ses alıcıda zaten kırpılır.
  400 ms bu tavanın hemen altı: çalınabilecek ses atılmıyor, çalınamayacak olan yola çıkmıyor.
- **Oyun / sunum: 150 ms (değişmedi).** Değer proje sahibinin kararını bekliyor (bölüm 3).
- Protokol, alıcı kodu ve bağlantı mantığı değişmedi. Manifestte yeni izin yok.

Birim testi (`FrameAgeLimitsTest`, 5 test): Film'de anahtar karenin (en uzun ölçülen yazma 127 ms) arkasında bekleyen
ses atılmaz; Film sınırı alıcının çalabileceği en geç sesi aşmaz; Oyun / sunum sınırı Film'den geniş olamaz ve olağan
ses yaşını atmaz; görüntü sınırı moda bağlı değildir; yapılandırma kareleri hiç atılmaz. Gönderici ve alıcıda
`testDebugUnitTest assembleRelease check` geçti.

## 2. Önce / sonra (YouTube, hareketli video; alıcı Beko TV, kabloda)

| Gönderici, mod | | Görüntü medyan | p95: pencere medyanı / en kötü | Bit hızı | Atılan ses karesi | TV'de ses kesintisi | Ses gecikmesi (medyan) | Ses-görüntü farkı |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A37, Film | önce (0.9.4) | 266,9 ms | 275,6 / 365,3 | 6,1 | %0,7 (56) | 19 (150 sn) | 274 ms | 7,2 ms |
| | **sonra (0.9.5)** | **361,3 ms** | 370,6 / 457,5 | 6,3 | **%0 (0)** | **2 (135 sn)** | 376 ms | 12,0 ms (en çok 22,8) |
| Tablet, Film | önce | 262,6 ms | 278,8 / 365,1 | 6,3 | %0,4 (30) | 14 (150 sn) | 277 ms | 10,8 ms |
| | **sonra** | **343,8 ms** | 369,6 / 404,9 | 5,9 | **%0 (0)** | **4 (130 sn)** | 357 ms | 14,0 ms (en çok 30,0) |
| A37, Oyun / sunum | önce | 49,1 ms | 57,0 / 61,5 | 6,1 | %0,6 | 12 (115 sn) | 277 ms | — |
| | sonra (sınır aynı) | 49,9 ms | 56,4 / 60,3 | 6,2 | %0,9 | 10 (95 sn) | 284 ms | — |
| Tablet, Oyun / sunum | önce | 55,1 ms | 56,5 / 105,6 | 6,0 | %0,2 | 11 (110 sn) | 288 ms | — |
| | sonra (sınır aynı, 3 koşu) | 50,7 / 53,9 / 50,3 ms | 51,8–55,5 / 55,9–69,2 | 5,8–6,3 | %0,3–0,4 | 5, 7, 6 (≈ 95 sn) | 277–286 ms | — |

Bit hızı Mbit/sn. Ses kesintisi TV'deki `AudioTrack` sayacının koşu içindeki artışı (ilk 5 sn'lik pencereden sonra).
Ses gecikmesi yakalamadan hoparlöre (TV'nin ≈ 100 ms'lik ses çıkış yolu dahil).

**Film'de ne oldu:**
- Gönderici artık hiç ses atmıyor; TV'deki kesinti 19 → 2 (A37) ve 14 → 4 (tablet). Kalan kesintiler, alıcının tamponu
  henüz büyütmediği anlarda gelen ilk geç ses parçaları.
- **Bedeli: Film gecikmesi ≈ 265 → ≈ 345–360 ms.** Geç gelen ses artık atılmayıp TV'ye ulaştığı için alıcı "takılma
  payını" (49–190 ms) hedefe ekliyor; Film'de görüntü de sese eşlendiğinden görüntü gecikmesi aynı kadar artıyor.
  Bu, sınırın değerinden değil geç sesin TV'ye ulaşmasından kaynaklanıyor (250 ya da 300 ms de aynı sonucu verirdi).
- Ses-görüntü farkı bozulmadı: medyan 12–14 ms, en çok 23–30 ms (önce 7–11 ms, en çok 26–29 ms).

**Oyun / sunum (sınır 150 ms, değişmedi):** sonuç 0.9.4 ile aynı aralıkta; görüntü gecikmesi 50–54 ms.

## 3. Oyun / sunum için sınır denemeleri (karar proje sahibinde)

Deneme derlemeleri (yalnız bu sabit farklı; depoya girmedi). Her satır tek koşu, ≈ 95–100 sn ölçüm, YouTube.

| Sınır | Gönderici | Atılan ses karesi | TV'de ses kesintisi | Ses gecikmesi (medyan) | Alıcının ses hedefi | Görüntü medyan / p95 |
| --- | --- | --- | --- | --- | --- | --- |
| **150 ms (şimdiki)** | A37 | %0,9 (47) | 10 | **284 ms** | 263 ms | 49,9 / 56,4 ms |
| | Tablet (3 koşu) | %0,3–0,4 (15–20) | 5, 7, 6 | **277–286 ms** | 265 ms | 50,3–53,9 / 51,8–55,5 ms |
| 200 ms | A37 | %0,1 (6) | 5 | 356 ms | 342 ms | 49,5 / 57,6 ms |
| | Tablet | %0,0 (2) | 3 | 397 ms | 360 ms | 48,4 / 52,8 ms |
| 250 ms | A37 | %0 (0) | 1 | 398 ms | 377 ms | 47,5 / 56,0 ms |
| | Tablet | %0 (0) | 2 | 364 ms | 344 ms | 46,5 / 63,2 ms |
| 300 ms | A37 | %0 (0) | 4 | 359 ms | 340 ms | 49,4 / 57,3 ms |
| | Tablet | %0 (0) | 1 | 385 ms | 353 ms | 53,1 / 54,8 ms |

- **"Ses gecikmesini belirgin artırmadan gevşetme" bu yolla olmuyor.** Sınır 200 ms'ye çıkar çıkmaz ses gecikmesi
  ≈ 280 → ≈ 360–400 ms oluyor (+80–120 ms); 200, 250 ve 300 arasındaki farklar koşudan koşuya oynamanın içinde.
  Neden: gecikmeyi sınır değil, alıcının geç gelen sese verdiği tepki belirliyor (olağandan 80 ms'den fazla geç gelen
  tek bir parça hedefi o kadar büyütüyor ve 30 sn tutuyor; 10 sn'de bir gelen anahtar kare bunu sürekli yeniliyor).
- Kesinti 200 ms'de yarıya, 250–300 ms'de 1–4'e iniyor.
- Görüntü gecikmesi hiçbir değerde değişmiyor (47–53 ms): Oyun / sunum'da görüntü sesi beklemiyor. Büyüyen şey sesin
  görüntünün gerisinde kalması: ≈ 230 ms → ≈ 305–350 ms.
- Ara yol (yapılmadı, öneri): alıcıda Oyun / sunum modunda takılma payını sınırlamak ya da kapatmak. Alıcı kodu
  değişir; karar gerekir.

## 4. Tabletin Oyun / sunum medyanı: 45 → 55 ms gerçek miydi?

Aynı kodun yalnız anahtar kare aralığı farklı iki derlemesi, sırayla dönüşümlü, tablet → Beko (kablo), Oyun / sunum:

| Anahtar kare aralığı | Koşu 1 | Koşu 2 | Koşu 3 | Üç koşunun medyanı | Bit hızı |
| --- | --- | --- | --- | --- | --- |
| 2 sn (0.9.3 davranışı) | 56,5 ms | 51,5 ms | 49,3 ms | 51,5 ms | 2,6–3,1 Mbit/sn |
| 10 sn (0.9.4 / 0.9.5) | 50,7 ms | 53,9 ms | 50,3 ms | 50,7 ms | 5,8–6,3 Mbit/sn |

**Fark yok.** Koşudan koşuya oynama 49–57 ms; dünkü 45 ve 55 ms bu oynamanın iki ucuydu. Anahtar kare aralığı tabletin
görüntü gecikmesini değiştirmedi.

## 5. Tam tur (0.9.5; A37 ve tablet → Beko, kabloda)

| Konu | A37 | Tablet |
| --- | --- | --- |
| PIN: bir yanlış ("Kalan deneme: 2"), sonra doğru | geçti | — |
| **PIN: 3 yanlış, kilit ve yeni PIN** | — | geçti (aşağıda) |
| QR (bağlantı olarak), kullanılmış QR reddi | geçti | — |
| "Durdur" beş durum (ekrandaki düğme, bildirim ön planda / başka uygulamada / ana ekranda, arka plandan dönüş) | 5/5 | 5/5 |
| Wi-Fi 10 sn kapat-aç, kaydırılan içerik | 10/10, en fazla 0,21 sn | 10/10, en fazla 0,14 sn |
| Döndürme 10 kez | 10/10 (1920x880 / 880x1920) | 10/10 (1920x1200 / 1200x1920) |
| Devralma (iki yön) | geçti | geçti |
| Ses ve bildirim izni reddi | geçti (yalnız görüntü, açıklama metni; izinler geri verildi) | — |
| TV ekran koruyucudayken "Yansıt" → uyarı → Tamam | geçti (görüntü geldi) | — |
| "TV yanıt vermiyor" → "Yeniden dene" | — | geçti |

Çökme kaydı: üç cihazda 0. TV tur boyunca ağdan düşmedi.

**3 yanlış PIN (tablet → Beko), iki koşu:**
- Koşu 1: 1. ve 2. yanlışta "PIN yanlış. Kalan deneme: 2 / 1"; 3. yanlışta telefonda "3 kez yanlış girildi. Güvenlik için
  30 sn bekleyin… TV'deki QR kodu tarayarak hemen eşleşebilirsiniz", TV'de "PIN kilitli: 22 sn" ve PIN gizli.
  (Bu koşuda test betiği kilit penceresini kapatmadığı için devam edemedi; uygulama hatası değil.)
- Koşu 2 (38 dk sonra): 3. yanlışta **60 sn** kilit (artan bekleme ikinci basamak; basamak arada sıfırlanmamış), TV'de
  "PIN kilitli: 52 sn", kilit boyunca PIN görünmüyor; kilit sırasında girilen PIN'ler "Çok fazla yanlış PIN denemesi.
  9 sn sonra yeniden deneyin" ile reddedildi; kilit bitince TV'de **yeni PIN** (eskisinden farklı), onunla "Eşleşti".
- Denenmeyen: üçüncü basamak (5 dk) ve günlükte PIN araması (16 Aralık'ta tablet → Grundig'de denenmişti).

Notlar:
- A37'de kablo çekili olduğu için Wi-Fi serisi telefonda kendi başına koşan bir betikle yapıldı (adb Wi-Fi ile birlikte
  koptuğu için); süreler telefonun kendi günlüğünden.
- Bu turda yapılmayanlar: 2,4 GHz birleşimleri, kamerayla QR, dinleme, panelde gözle doğrulama. Anahtar karenin altı
  durumda hemen gelmesi 0.9.4'te ölçülmüştü; o kod değişmedi, yinelenmedi.
- telefon-1 yeniden üretildi: TV adı "Oturma Odası", durum çubuğunda USB ve bildirim simgesi yok
  (`docs/ekranlar/yeni/tel-37-ana-ekran-film-oturma-odasi-temiz.png`).

## 6. Proje sahibinin doğrulamaları (25 Aralık 2026; 0.9.5, A37 → Beko, TV kabloda)

| Konu | Sonuç |
| --- | --- |
| Film modunda dinleme (sınır 400 ms) | **Kabul.** Dudak ile ses uyuşuyor, kesinti rahatsız etmiyor. |
| Oyun / sunum modunda dinleme (sınır 150 ms) | **Kabul edilebilir**, çok rahatsız edici değil. |
| QR'ı telefonun kamerasıyla okutma | Eşleşti. |
| Ekran koruyucudan dönüş (panelde gözle) | Görüntü geldi, sorun yok. |
| telefon-1.png | Onaylandı. |

Kararlar: Film sınırı 400 ms kalır. Oyun / sunum sınırı **150 ms'de kalır, değişiklik yok**; alıcı tarafındaki ara yol
(takılma payını sınırlamak) **yapılmayacak**. Oyun / sunum'da sesin görüntünün ≈ 230 ms gerisinde olması ve ara ara
kesilmesi performans fazına yazıldı (docs/yapilacaklar.md, FAZ 8; kalıcı çözüm ses için ayrı bağlantı).

## 7. Durum

`playBundle`: **hazır.** Sürüm 0.9.5 / versionCode 6; turu geçen kod commit `1b01c2b` (sonraki commit yalnız belge).
Yerel release APK'ları (turda ve dinlemede kullanılan): gönderici sha1 `489edabb…`, alıcı `85afed30…`.
Play'e yükleme ayrıca proje sahibinin onayını bekler. Açık kalanlar (paketi bekletmez): telefon-0 ve tv-1 görselleri,
2,4 GHz bant birleşimleri, PIN kilidinin 5 dk basamağı.
