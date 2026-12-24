# Beko / ev ağı, kablolu TV: A37 yavaşlığının ayrımı ve yinelenen testler (25 Aralık 2026, gece)

**Alıcı:** Beko Google UHD TV (Android TV 14), adı artık "Oturma Odasındaki TV"; **modeme kabloyla bağlı**
(`eth0`, 192.168.1.100; TV'nin Wi-Fi'si kapalı). Alıcı 0.9.3 (4), sha1 `ddba3e9d…` (değişmedi).
**Göndericiler:** Galaxy A37 5G (192.168.1.101) ve Galaxy Tab S10+ (192.168.1.102), ikisi de modeme yakın,
5 GHz (5220 MHz), sinyal −42…−50 dBm.
**Ağ:** ev modemi, sıfırlandıktan sonra; iki bant tek ağ adıyla.
**Gönderici sürümü:** 0.9.3 (4). İlk üç ölçüm dünkü APK ile (`47492116…`); öneri listesi sola hizalandıktan sonra
yeni APK (`da85f98f…`) kuruldu ve Wi-Fi serisi, "Durdur", keşif ve sonraki ölçümler onunla yapıldı.

Bu belgedeki sayılar dünkü Wi-Fi'li TV ölçümlerinden (2026-12-24-beko-ev-agi-turu.md) ayrıdır. Tablet alıcıda
ölçülen gecikme TV gecikmesi değildir; aşağıda her satırda alıcı yazılıdır. **Dinleme yapılmadı, panelde gözle
bakılmadı, QR kamerayla okutulmadı** (üçü de proje sahibinde).

## Özet

| Konu | Sonuç |
| --- | --- |
| A37 yavaşlığı nerede? | **Uygulamada** (bit hızı ayarı anahtar karelere tepki veriyor); telefonun Wi-Fi bağlantısında, TV'de ya da modemde değil. A37'ye özgü de değil: bugün tablette de görüldü, 19 Aralık ofis kaydında da var |
| Wi-Fi kapat-aç, A37 → Beko (kablo) | **10/10**, 0,00–0,20 sn |
| "Durdur", A37 (5 durum; ana ekranda bildirim dahil) | **5/5** |
| Keşif, TV kabloda / gönderici Wi-Fi'de | çalışıyor: telefon ≤ 6 sn, tablet ≤ 5 sn (uygulama sıfırdan açılarak, ikişer kez) |
| Gecikme, A37 → Beko (kablo), Oyun / sunum | medyan 47,4–49,2 ms, p95 57 ms (pencere medyanı); iki koşuda birer-ikişer pencere 140–148 ms |
| Gecikme, A37 → Beko (kablo), Film | 267 ms, ses-görüntü farkı 3,4 ms |
| Bit hızı (A37 ve tablet) | 8 yerine **2,7–3,1 Mbit/sn** |
| Ses | göndericide ses karelerinin %0,5–1,0'i atılıyor; TV'de 2–2,5 dakikada 1–18 kesinti sayıldı |
| Gönderici Wi-Fi kilidi denemesi | fark yok (3,1 → 3,1 Mbit/sn); ana dala alınmadı, dal silindi |
| Öneri listesi | sola hizalandı, ekranda görüldü |
| 2,4 GHz birleşimleri | **ölçülmedi** |

## 1. A37 → tablet (TV devre dışı) ve yan yana sayılar

TV'deki alıcı kapatıldı, A37 tabletteki alıcıyla PIN ile eşleştirildi (yanlışsız, "Eşleşti"). İçerik hep aynı:
YouTube'da hareketli video, 2–2,5 dk.

| Koşu (gönderici → alıcı, ağ) | Görüntü medyan | p95: pencere medyanı / en kötü | Bit hızı | Çarpan (medyan) | Yazma beklemesi (5 sn'lik en büyük, medyan) | Atılan ses karesi | Telefon Wi-Fi: bant, sinyal, Tx hızı, yeniden deneme |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 19 Ara, A37 → Grundig (Wi-Fi), ofis | 49,4 ms | 73,4 / 168,1 | ≈ 2,8 | 0,25 | 65 ms | %1,6 | kaydedilmedi |
| 24 Ara, A37 → Beko (Wi-Fi, 5 GHz), ev | 54,9 ms | 101,6 / 125,1 | 2,6 | 0,25 | 134 ms | %4,6 | 5 GHz, −50 dBm, %10–27 |
| 24 Ara, tablet → Beko (Wi-Fi), ev | 45,2 ms | 61,5 / 62,7 | 7,8 | 1,00 | 22 ms | %0,1 | — |
| **25 Ara, A37 → tablet alıcı** (ikisi de Wi-Fi) | 44,8 ms (tablette) | 101,8 / 181,0 | 2,5 | 0,25 | 101 ms | %3,0 | 5220 MHz, −47 dBm, 544 Mbit/sn, %24,1 |
| **25 Ara, A37 → Beko (kablo)**, Oyun / sunum 1 | 49,2 ms | 57,2 / 147,6 | 2,9 | 0,35 | 52 ms | %1,0 | 5220 MHz, −45 dBm, 490 Mbit/sn, %14,6 |
| 25 Ara, A37 → Beko (kablo), Oyun / sunum 2 | 47,4 ms | 57,0 / 140,0 | 3,1 | 0,32 | 45 ms | %0,7 | 5220 MHz, −46 dBm, 576 Mbit/sn, %10,4 |
| 25 Ara, A37 → Beko (kablo), Film | 267,4 ms | 276,1 / 350,3 | 2,7 | 0,25 | 46 ms | %0,6 | 5220 MHz, −43 dBm, 576 Mbit/sn, %20,4 |
| **25 Ara, tablet → Beko (kablo)**, Oyun / sunum | 45,2 ms | 61,3 / 109,6 | **3,0** | 0,38 | 39 ms | %0,3 | 5220 MHz, −48 dBm, 1152 Mbit/sn, %27,2 |

Wi-Fi sütunu telefonun kendi sayaçlarından (`dumpsys wifi`, 3 sn'lik örnekler, koşunun ilk 25 sn'si hariç).

### Uygulamadan bağımsız ölçümler (bağlantının kendisi)

| Ölçüm | Sonuç |
| --- | --- |
| Ham TCP, A37 → TV (kablo), 315 MB | 27,2 sn = **92 Mbit/sn** (TV'nin kablo girişi büyük olasılıkla 100 Mbit) |
| Ham TCP, A37 → tablet (Wi-Fi), 315 MB | 15,5 sn = **162 Mbit/sn** |
| Ping, A37 → TV, boşta | ort. 7,1 ms, en çok 17,9 ms, kayıp yok |
| Ping, A37 → TV, yansıtma sürerken | ort. 3,7 ms, en çok 8,6 ms, kayıp yok |
| A37'de uygulamanın işlemci yükü (yansıtırken) | iş parçacıkları %3–7; işlemcinin %60'ı boşta; süreç `foreground` kümesinde |
| TCP ayarları, A37 ve tablet | aynı (cubic, aynı kuyruk düzeni) |

### Yorum: yavaşlık nerede?

1. **TV'de ve modemde değil:** alıcı tablet olunca da, TV kabloya geçince de, ofiste de (19 Aralık) aynı örüntü var.
2. **Telefonun Wi-Fi bağlantısında değil:** bağlantı 5 GHz, sinyal güçlü, ham hız 92–162 Mbit/sn (yansıtma 8 istiyor),
   yük altında ping 4 ms. Yeniden deneme oranı (%10–27) ayırt edici değil: dün tam hızda gönderen tablette bugün %27.
3. **Uygulamada, bit hızı ayarında (`BitrateGovernor`):** kodlayıcı yaklaşık 2 sn'de bir anahtar kare üretiyor; bu
   kareler 100–270 KB. Uygulama bir görüntü karesinin yazılması 30 ms'yi geçince "ağ sıkıştı" deyip bit hızını
   0,7 ile çarpıyor ve ancak 3 sn sorunsuz geçerse yükseltiyor. 150 KB'lik bir kareyi küçük tutulan gönderme
   tamponundan (≈ 64 KB) 30 ms'de geçirmek için anlık 40 Mbit/sn'den fazlası gerekiyor; A37'de bu yazmalar
   45–130 ms sürüyor. Anahtar kare her 2 sn'de geldiği için 3 sn'lik "sorunsuz" süre hiç dolmuyor ve çarpan en alt
   değerde (0,25) kalıyor. Kayıtlarda 5 sn'lik pencerelerin 17/23 … 29/29'unda en az bir yazma 30 ms'yi aşıyor.
4. **A37'ye özgü değil:** tablet dün (TV Wi-Fi'de) anahtar kareleri 20–29 ms'de yazıp sınırın hemen altında
   kalıyordu; bugün TV kabloda iken (100 Mbit giriş) 39 ms'ye çıktı ve o da 3,0 Mbit/sn'ye düştü.
5. Dünkü "A37 ev ağında yavaş, ofiste sorunsuzdu" yargısı **yanlıştı**: 19 Aralık ofis kaydında bit hızı çarpanı
   yine 0,25 idi; o gün yalnız gecikmeye bakıldığı için fark edilmedi. Proje sahibinin 19 Aralık'ta iki modda
   dinleyip onayladığı ses, bugünkünden daha çok kare atılan (%1,6–2,3) bir oturumdu.

Kullanıcının göreceği: gecikme iyi, ama hareketli içerikte görüntü olması gerekenden düşük bit hızında (daha
bulanık) ve seste ara ara kısa kesintiler. Bağlantı, "Durdur" ve yeniden bağlanma etkilenmiyor.

## 2. Yeni düzende yinelenenler (A37 → Beko, TV kabloda)

- **Wi-Fi 10 sn kapat-aç: 10/10.** Ağ geldikten sonra oturuma kadar 0,00–0,20 sn; TLS el sıkışma 36–105 ms; hata 0.
  Bant her koşuda ayrıca okunamadı (sayaç tablosu Wi-Fi kapanınca sıfırlanıyor); koşu sonlarındaki bağlantı hızı
  544–720 Mbit/sn ve sinyal −42…−44 dBm, yani 5 GHz. Dün 8/10 idi; iki başarısız koşu TV'nin ağdan düştüğü anlardı.
- **"Durdur" 5/5:** ön planda düğme; ön planda bildirim; Ayarlar öndeyken bildirim; **ana ekranda bildirim** (dün
  denenememişti); 20 sn arka plandan dönüp düğme. Her birinde servis ve ekran yakalama kaydı 0, TV'de "kullanıcı
  durdurdu", sonrasında yeni bağlantı 0, çökme 0.
- **Keşif (TV kabloda, gönderici Wi-Fi 5 GHz):** uygulama zorla kapatılıp açıldıktan sonra "HAZIR TV" telefonda 6 sn,
  tablette 5 sn içinde (ikişer kez; sürenin ~3 sn'si uygulamanın açılması). TV yeni adıyla göründü; eşleşme korundu.
- **Gecikme, bit hızı, ses:** bölüm 1'deki tablo. Kapı ölçütü (Oyun / sunum medyan ≤ ~72 ms, p95 ≤ 100 ms) pencere
  medyanıyla karşılanıyor; iki koşuda 20–24 pencereden 1–2'sinde p95 140–148 ms.
- **TV'nin ağdan düşmesi:** bu oturumda (≈ 80 dk) hiç görülmedi; kablosuz adb bir kez bile kopmadı.
- **2,4 GHz birleşimleri: ölçülmedi** (modem tek ağ adıyla yayın yapıyor, cihaz belli banda bağlanamıyor).

## 3. Ses neden kesiliyor? (inceleme; kod değiştirilmedi)

Ses bit hızı düştüğü için kesilmiyor; ikisi aynı nedenin (anahtar karenin yazılmasının uzun sürmesi) iki sonucu:

1. Ses ve görüntü **tek TCP bağlantısından, tek iş parçacığıyla** gidiyor. Kuyrukta ses önceliklidir
   (`PriorityMediaQueue`), ama öncelik yalnız sırada bekleyen kareler için geçerli: yazılmaya başlanmış bir anahtar
   kare bitene kadar (45–130 ms) arkasındaki ses bekliyor.
2. Ses kareleri gönderme sırasına geldiğinde zaten **ortalama 117 ms yaşında** (yakalama tamponu; boşta bile
   51–55 ms, video oynarken 117 ms; tablette de 115 ms). Uygulama 150 ms'den yaşlı ses karesini atıyor
   (`MAX_FRAME_AGE_US`). Yani pay yalnız ~33 ms: bundan uzun her yazma beklemesi birkaç ses karesini (20 ms'lik)
   attırıyor. Bugünkü koşularda atılan: %0,5–1,0 (A37 → TV), %3,0 (A37 → tablet).
3. TV'deki kesinti sayacı (ses tamponunun boşalması): Oyun / sunum 1 → 2 ve 4 → 10; Film 3 → 21 (150 sn'de 18);
   tablet → TV 6 → 23. Film modunda TV'de ~265 ms'lik tampon var, ama kare göndericide atıldığı için tampon bunu
   kurtaramıyor.

**Ses görüntüden bağımsız korunabiliyor mu? Bugünkü yapıyla hayır**, kısmen korunabilir:

- (a) *Bit hızı ayarını anahtar karelere duyarsız yapmak* (eşiği kare boyutuna göre ölçmek ya da yalnız kare yaşına
  bakmak): bit hızı düşüşünü giderir, sesi düzeltmez. Yalnız gönderici.
- (b) *Ses atma kuralını değiştirmek* (yaşı yakalamadan değil kuyruğa girişten ölçmek ya da Film modunda sınırı
  alıcının tamponuna göre yükseltmek): atılan kareleri büyük ölçüde keser. Yalnız gönderici; Oyun / sunum'da ses
  gecikmesini biraz artırabilir.
- (c) *Anahtar kareyi seyrekleştirmek* (TCP'de kayıp olmadığı için 2 sn'de bir gerekmiyor; alıcı istediğinde zaten
  üretiliyor): hem bit hızını hem sesi rahatlatır. Yalnız gönderici; yeniden bağlanma ve döndürme testleri yinelenir.
- (d) *Ses için ayrı bağlantı*: tam bağımsızlık, ama protokol değişikliği.

Bunlar **öneri**; hiçbiri yapılmadı. Hepsi gönderim mantığına dokunur, yani tur yinelenir.

## 4. Gönderici Wi-Fi kilidi denemesi (ayrı dal, ana dala alınmadı)

Dal `gonderici-wifi-kilidi`: yansıtma sürerken `WIFI_MODE_FULL_LOW_LATENCY` ve `WIFI_MODE_FULL_HIGH_PERF` kilitleri
(ikisi de alındı, kayıtta "held"). **Manifestte yeni izin gerekiyor: `WAKE_LOCK`** (olağan izin, kullanıcıya
sorulmaz, Play beyanı gerektirmez); yalnız deneme dalında eklendi.

| A37 → Beko (kablo), Oyun / sunum, 2 dk | Bit hızı | Çarpan | Görüntü medyan | p95 pencere medyanı / en kötü | Atılan ses |
| --- | --- | --- | --- | --- | --- |
| Önce (ana dal, `da85f98f…`) | 3,1 Mbit/sn | 0,32 | 47,4 ms | 57,0 / 140,0 | %0,7 |
| Sonra (kilitli deneme, `9f5bd27c…`) | 3,1 Mbit/sn | 0,33 | 47,9 ms | 57,0 / 61,1 | %0,5 |

Bit hızında fark yok; en kötü pencere farkı tek koşuyla ayırt edilemez. Karar gereği ana dala alınmadı, dal silindi,
telefona ana dal derlemesi geri kuruldu (sha1 doğrulandı). Yavaşlığın nedeni güç tasarrufu değil (bölüm 1).

## 5. Öneri listesi ve görseller

- **Öneri listesi sola hizalı** (`StatusCard.kt`; metin birden çok satırsa sola, tek satırsa ortada). A37 → tablet
  yansıtırken tabletin Wi-Fi'si 38 sn kapatılarak ekranda görüldü; Wi-Fi gelince kendiliğinden "YANSITILIYOR".
  Görüntüde tabletin adı olduğu için depoya konmadı.
- **telefon-1:** A37'de Film modunda, "Oturma Odasındaki TV" adıyla çekildi
  (`docs/ekranlar/yeni/tel-36-ana-ekran-film-oturma-odasi.png`) ve `docs/play/gorseller/telefon-1.png` yeniden
  üretildi (**onay bekliyor**). Notlar: TV adı iki satıra bölünüyor; durum çubuğunda USB, takvim ve Play simgeleri
  ve 01:29 saati var (Samsung demo modu uygulamıyor).
- **telefon-0 ve tv-1:** proje sahibinin yatay içeriği bekleniyor.

## 6. Cihazlarda bırakılan durum

- A37 ve tablette gönderici `da85f98f…`; TV'de alıcı `ddba3e9d…`.
- A37'de tablet eşleşmesi test için eklendi ve sonra silindi; A37'de yalnız "Oturma Odasındaki TV" eşleşmiş.
  Tabletin alıcısında A37 kaydı duruyor.
- Ekranı açık tutma ayarı telefonda ve tablette kapatıldı. TV'de "Uyanık kal" açık (dokunulmadı).

## Sonuç

Yeni düzende otomatik tur temiz: Wi-Fi 10/10, "Durdur" 5/5, keşif, gecikme. Açık kalan tek bulgu bit hızı / ses
davranışı (bölüm 1 ve 3); ev ağına ya da A37'ye özgü değil, 19 Aralık'ta dinlenip onaylanan sürümde de vardı.
**`playBundle` için: hazır değil.** Engel: bu sürümün sesi Beko'da iki modda kulakla dinlenip onaylanmadı (Film'de
150 sn'de 18 kesinti sayıldı). Dinleme onayı gelirse 0.9.3 (kod 4), gönderici `da85f98f…` / alıcı `ddba3e9d…` ile
hazır; bölüm 3'teki önerilerden biri istenirse önce o yapılır ve tur yinelenir.
