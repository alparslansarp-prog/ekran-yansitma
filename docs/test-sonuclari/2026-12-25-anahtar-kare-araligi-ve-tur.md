# Anahtar kare aralığı 2 → 10 sn, önce/sonra ölçümü ve tam tur (0.9.4, 25 Aralık 2026)

**Alıcı:** Beko Google UHD TV (Android TV 14), "Oturma Odasındaki TV", **modeme kabloyla bağlı** (192.168.1.100).
**Göndericiler:** Galaxy A37 5G ve Galaxy Tab S10+, ikisi de 5 GHz (5220 MHz), sinyal −43…−51 dBm.
**Ağ:** ev modemi (tek ağ adı). **Sürüm: 0.9.4 / versionCode 5**, yerel release (debug anahtarıyla imzalı):
gönderici sha1 `d59070c2…`, alıcı `f48263f5…` (alıcıda yalnız sürüm numarası değişti). "Önce" ölçümleri 0.9.3
(gönderici `da85f98f…` / `47492116…`) ile.

Tablet alıcıda ölçüm yok; bütün sayılar TV'de. **Dinleme yapılmadı, panelde gözle bakılmadı, QR kamerayla
okutulmadı** (proje sahibinde).

## 1. Değişiklik

`EncoderConfig.DEFAULT_KEYFRAME_INTERVAL_SEC`: 2 → **10 sn** (tek satır; bağlantı ve protokol değişmedi).

Neden 10 sn:
- TCP'de kare kaybolmaz; anahtar kare gereken her durumda zaten hemen isteniyor (bölüm 3'te doğrulandı). Düzenli
  aralık yalnız güvenlik ağı: alıcı fark edilmeyen bir çözme hatasına düşerse en geç 10 sn'de düzelir.
- Bit hızı ayarı bir düşüşten (×0,7) sonra 3 sn bekleyip saniyede 0,1 artıyor: tam hıza dönüş 6 sn. 10 sn, her anahtar
  kareden önce tam hıza dönülen en kısa yuvarlak değer (5 sn'de çarpan 0,47–0,67 arasında kalırdı). Daha uzun aralık
  (30 sn) bit hızına az şey katar, güvenlik ağını gevşetir.

Birim testi (`BitrateGovernorTest`): 60 kare/sn, her anahtar karede 100 ms yazma beklemesi ile 10 sn aralıkta çarpan
her seferinde 1,00'e dönüyor, 0,69'un altına inmiyor, ortalaması > 0,8; ayrı bir test eski 2 sn aralığın 0,25'e
çakıldığını kayda geçiriyor. Gönderici ve alıcıda `testDebugUnitTest assembleRelease check` geçti.

## 2. Önce / sonra (YouTube, hareketli video; alıcı Beko TV, kabloda)

| Gönderici, mod | | Görüntü medyan | p95: pencere medyanı / en kötü | Bit hızı | Çarpan ort. | En alt değerde geçen süre | Atılan ses karesi | TV'de ses kesintisi |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A37, Oyun / sunum | önce (2 koşu) | 49,2 / 47,4 ms | 57,2 / 147,6 ve 57,0 / 140,0 | 2,9 / 3,1 | 0,33 / 0,35 | %53 / %40 | %1,0 / %0,7 | 1 ve 6 (≈ 115 sn) |
| | **sonra** | 49,1 ms | 57,0 / 61,5 | **6,1** | 0,67 | %3 | %0,6 | 12 (115 sn) |
| A37, Film | önce | 267,4 ms | 276,1 / 350,3 | 2,7 | 0,30 | %63 | %0,6 | 18 (135 sn) |
| | **sonra** | 266,9 ms | 275,6 / 365,3 | **6,1** | 0,62 | %4 | %0,7 | **19 (150 sn)** |
| Tablet, Oyun / sunum | önce | 45,2 ms | 61,3 / 109,6 | 3,0 | 0,36 | %27 | %0,3 | 17 (100 sn) |
| | **sonra** | 55,1 ms | 56,5 / 105,6 | **6,0** | 0,76 | %0 | %0,2 | 11 (110 sn) |
| Tablet, Film | önce | 272,6 ms | 299,4 / 358,9 | 3,1 | 0,40 | %35 | %0,5 | 7 (160 sn) |
| | **sonra** | 262,6 ms | 278,8 / 365,1 | **6,3** | 0,73 | %0 | %0,4 | **14 (150 sn)** |

Bit hızı Mbit/sn (hedef 8). Film'de ses-görüntü farkı: A37 3,4 → 7,2 ms; tablet −3,5 → 10,8 ms. Ses kesintisi, TV'deki
sayacın ilk ve son 5 sn'lik rapor arasındaki farkıdır (parantezde o aralığın süresi).

Okuma:
- **Bit hızı iki katına çıktı ve artık en alt değerde kalmıyor** (sürenin %27–63'ü → %0–4).
- **Ses düzelmedi.** Atılan ses karesi oranı aynı düzeyde (%0,2–0,7), TV'deki kesinti sayısı da (Film'de 150 sn'de
  14–19). Anahtar kareler seyrekleşti ama tam bit hızında büyüdü (246–436 KB; yazılması 55–127 ms) ve aradaki büyük
  kareler de (sahne değişimi) yazmayı 30 ms'den uzun bekletiyor. Ses ancak ses atma kuralı ya da ayrı bağlantıyla
  düzelir (ikisi de şimdilik yapılmayacak; docs/yapilacaklar.md, FAZ 8).
- Bit hızı hâlâ sık düşürülüyor (115–150 sn'de 15–28 kez; bunların 11–16'sı anahtar kare, kalanı büyük ara kareler),
  ama her seferinde geri çıkıyor. **Seçenek 3 (anahtar kare yazımını sıkışma saymamak) şimdilik gerekli görünmüyor:**
  düşürmelerin yaklaşık yarısı anahtar kare dışı karelerden geldiği için kazancı sınırlı kalır, sese etkisi olmaz.
  Yapılmadı.
- Tablette Oyun / sunum medyanı 45 → 55 ms (tek koşu; kapı ölçütü ≤ ~72 ms içinde). Bit hızı arttığı için beklenir,
  ama tek koşuyla kesin değil.
- Kapı ölçütü (Oyun / sunum medyan ≤ ~72 ms, p95 ≤ 100 ms): pencere medyanıyla iki cihazda karşılanıyor; tablette
  22 pencereden 1'inde p95 105,6 ms.

## 3. Anahtar kare gereken durumlar (durağan içerik: gönderici kendi ekranında, Oyun / sunum)

Durağan içerikte kodlayıcı kendiliğinden kare üretmez; anahtar kare istenmeseydi görüntü hiç gelmezdi. Ölçü: TV'de kod
çözücünün başladığı an ile ilk çözülmüş kare arası (TV kaydı), ayrıca olaydan ~3 sn sonra TV ekran görüntüsü.

| Durum | A37 | Tablet |
| --- | --- | --- |
| İlk bağlantı | 0,11 sn, görüntü var | 0,10 sn, görüntü var |
| Wi-Fi 10 sn kapat-aç sonrası yeniden bağlanma | 0,11 sn | 0,12 sn |
| Döndürme (iki yön) | 0,11 / 0,10 sn | 0,10 / 0,11 sn |
| Alıcıda yüzeyin yeniden oluşması: TV'de Ana ekran → 5 sn → dönüş | 0,17 sn (alıcı anahtar kare istedi) | 0,16 sn |
| Alıcıda yüzey: ekran koruyucuda "Yansıt" → kumandada Tamam | Tamam'dan +1 sn'deki görüntüde telefon ekranı ve "bağlandı" bildirimi | "Yeniden dene" testinde görüntü var |
| Devralma (tablet A37'den devraldı / ters yön) | 0,14 sn | tur bölüm 4 |
| Mod değişimi (Film ↔ Oyun / sunum, yansıtırken) | kod çözücü yeniden başlamıyor, görüntü kesintisiz | aynı |

Hiçbirinde görüntü gecikmedi. Mod değişimi anahtar kare gerektirmiyor (alıcı yalnız zamanlamayı değiştiriyor).

## 4. Tam tur (0.9.4; A37 ve tablet → Beko, kabloda)

| Konu | A37 | Tablet |
| --- | --- | --- |
| PIN: yanlış PIN "Kalan deneme: 2", doğru PIN altıncı hanede "Eşleşti" | geçti | geçti |
| QR (bağlantıyla): onay penceresi → "Eşleşti"; kullanılmış QR reddi | geçti (20 ms) | — |
| "Durdur" 5 durum (ön plan düğme, ön plan bildirim, Ayarlar öndeyken bildirim, ana ekranda bildirim, arka plandan dönüş) | 5/5 | 5/5 |
| Wi-Fi 10 sn kapat-aç, 10 koşu | **10/10**, ≤ 0,25 sn | **10/10**, ≤ 0,21 sn |
| Döndürme 10 kez | 10/10 (1920×880 ↔ 880×1920) | 10/10 (1920×1200 ↔ 1200×1920) |
| Devralma (iki yön): "Yansıtma [ad] tarafından devralındı" + "Yeniden bağlan", servis 0, kendiliğinden deneme yok | geçti | geçti |
| Ses ve bildirim izni reddi: yalnız görüntü, açıklama + "Ayarları aç", çökme yok | geçti (izinler geri verildi) | — |
| D: TV ekran koruyucudayken ana ekranda uyarı | geçti | geçti |
| "Yeniden dene": alıcı donmuş (48 sn) → "TV yanıt vermiyor…" kartı → Tamam + "Yeniden dene" → yansıtma | — | geçti |
| Gecikme, iki mod | bölüm 2 | bölüm 2 |
| Çökme kaydı (gönderici / TV) | 0 / 0 | 0 / 0 |

"Durdur"da her koşuda servis ve ekran yakalama kaydı 0, TV'de "kullanıcı durdurdu", sonrasında yeni bağlantı 0.
Tur boyunca (≈ 80 dk) TV ağdan düşmedi. 3 yanlış PIN'de yenileme / artan bekleme, 2,4 GHz birleşimleri ve kamerayla
QR bu turda **yapılmadı**.

Cihazlarda bırakılan durum: A37 ve tablette gönderici 0.9.4; TV'de ve tablette alıcı 0.9.4. TV'de "Uyanık kal" ekran
koruyucu testleri için kapatılıp yeniden açıldı (3), ekran zaman aşımı 10 dk. A37'de kablosuz adb açık
(192.168.1.101:5555; telefon yeniden başlayınca kapanır).

## 5. Görseller

telefon-1 yeniden **çekilmedi**: TV'nin adı hâlâ "Oturma Odasındaki TV". Durum çubuğundaki USB simgesi kablo takılı
olduğu sürece görünür; A37'de kablosuz adb hazırlandı, TV adı değişip kablo çekilince çekilecek.

## Sonuç

Otomatik tur temiz, bit hızı düzeldi, ses atmaları sürüyor. **`playBundle` için: hazır değil.** Tek engel: 0.9.4'ün sesi
iki modda kulakla dinlenip onaylanmadı (Film'de 150 sn'de 14–19 kısa kesinti sayılıyor). Onay gelirse 0.9.4 (kod 5),
gönderici `d59070c2…` / alıcı `f48263f5…`.
