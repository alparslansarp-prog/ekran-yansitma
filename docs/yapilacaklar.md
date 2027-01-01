# Yapılacaklar (ertelenen işler)

Bir faza bağlı ama o fazın kapsamına henüz alınmamış işler. Bir iş yapılınca buradan silinir ve
ilgili test sonucu belgesine bağlantı verilir.

## Ofiste Grundig TV ile
Proje sahibinin 12 Aralık 2026 listesi. TV'ye erişim olunca yapılacak; FAZ 4 kapısının TV gerektiren maddeleri buradadır.

Liste 15 Aralık 2026'da bitti: docs/test-sonuclari/2026-12-15-faz4-ofis-tv-testleri.md. Bütün kapı testleri düzeltmeli
(yayınlanacak) R8'li alıcıyla TV'de yinelendi ve geçti; proje sahibi QR'ı kamerayla okudu ve iki modda dinledi
("tatmin edici"). **FAZ 4 kapısının kapanması proje sahibinin kararını bekliyor.**

## FAZ 10: mağaza ve lansman
- [ ] **Mağaza açıklaması:** "Android TV / Google TV gerektirir" açıkça yazılsın; Samsung Tizen ve LG webOS gibi
  TV'lerde çalışmadığı belirtilsin (proje sahibinin 12 Aralık 2026 notu).
- [ ] Ürün adı henüz kesinleşmedi: `applicationId` değiştirilmeyecek, Play Console'a yükleme yapılmayacak.

## İkinci sürüm
- [ ] Android TV olmayan TV'ler (Tizen, webOS) için **DLNA medya aktarımı** ve **tarayıcı alıcısı**.

## FAZ 8 öncesi: zayıf Wi-Fi testi için ölçüm araçları
TCP→UDP geçiş ölçütünü ölçmek için gerekli (docs/protokol.md bölüm 8, soru 4; 9 Aralık 2026'da onaylandı).

- [ ] **Donma sayacı (alıcı):** gönderici kare üretirken ekranda ≥ 500 ms yeni kare gösterilmemesi.
  Gönderici, ürettiği karelerin sayısını/zamanını kontrol kanalından bildirmeli; aksi halde sabit
  ekranda kare gelmemesi donma sanılır (sanal ekran yalnızca içerik değişince kare üretir).
  Rapor: donma sayısı (≥ 500 ms) ve en uzun donma.
- [ ] **Toparlanma süresi:** ağ düzeldikten (ping normale döndükten) sonra görüntü gecikmesinin
  normal medyan + 30 ms'ye dönme süresi.
- [ ] **Ağ kaydı:** ping p95 ve Wi-Fi bandı/RSSI'nin test boyunca (yalnız başta değil) kaydı.
- [ ] **Ses kesinti oranı:** dakika başına kesinti, iyi ağdaki temel değerle birlikte raporlanır
  (zamanlama başladıktan sonra sayılır; alıcıda var).
- [ ] **Test senaryosu betiği:** 4 koşul (2,4 GHz; −75…−80 dBm; ağda yük; 10 sn kopma), her biri
  10 dk, Oyun / sunum modunda; sonuç tablosu ölçütlerle karşılaştırmalı.

## FAZ 8: Film modunda ağ takılmasıyla gelen ses kesintileri

- [ ] **Ses için ayrı bağlantı (performans fazı; proje sahibinin 25 Aralık 2026 kararı: şimdi yapılmayacak).** Ses ve görüntü tek TCP
  bağlantısından tek sırayla gidiyor: büyük bir karenin yazılması (ölçüm: 45–130 ms) arkasındaki sesi bekletiyor, ses kuyruğa
  ~117 ms yaşında geldiği ve 150 ms'de atıldığı için ses karelerinin %0,2–0,7'si atılıyor, TV'de 150 sn'de 14–19 kısa kesinti
  sayılıyor (0.9.4, docs/test-sonuclari/2026-12-25-anahtar-kare-araligi-ve-tur.md). Tam çözüm ses için ayrı bağlantı (protokol
  değişikliği). Daha küçük seçenek, o da şimdi yapılmayacak: ses atma kuralını gevşetmek (yaşı kuyruğa girişten ölçmek ya da
  Film modunda sınırı alıcının tamponuna göre yükseltmek).
- [ ] **Oyun / sunum modunda ses görüntünün ~230 ms gerisinde ve ara ara kesiliyor; kalıcı çözüm ses için ayrı bağlantı** (performans fazı; proje sahibinin 25 Aralık 2026 kararı). 0.9.5'te sınır 150 ms'de bırakıldı: ses karelerinin %0,3–0,9'u atılıyor, TV'de ≈ 95 sn'de 5–10 kısa kesinti; sınırı gevşetmek kesintiyi azaltıyor ama sesi ≈ 80–120 ms daha geriye atıyor; alıcıda takılma payını sınırlama yolu yapılmayacak (docs/test-sonuclari/2026-12-25-ses-atma-siniri.md).
- [ ] **Film modunda ağ takılmaları ses kesintisine ve geçici gecikme artışına yol açıyor** (15 Aralık 2026, ofis, A37 → Grundig
  TV, düzeltmeli alıcı; docs/test-sonuclari/2026-12-15-faz4-ofis-tv-testleri.md). 10 dk'da iki takılma: görüntü gecikmesi
  ~210 ms'den 452 ve 338 ms'ye çıktı, ~1 dk'da geri indi; toplam 5 ses kesintisi, hepsi takılma anlarında. Uyarlanır tampon
  hedefi takılmada 450 ms'ye büyüyor ve yavaş küçülüyor. Proje sahibinin dinlemesinde rahatsız edici bulunmadı. FAZ 8'deki
  zayıf Wi-Fi testlerinde ölçülecek: kesinti/dk, toparlanma süresi, tamponun daha hızlı küçülmesi ve UDP'nin etkisi
  (yukarıdaki "takılmaların çoğu 200–230 ms" ipucuyla birlikte).

- [ ] **Sürekli videoda Film gecikmesi ~560 ms (17 Aralık 2026, proje sahibinin kararı A: şimdilik böyle).**
  YouTube ile A37 → TV: takılma payı 2,5 dk boyunca 300 ms tavanında, 6 yeni ses kesintisi; Tab S10+ → TV: ~470 ms,
  pay ~210 ms, yeni kesinti yok. Takılmalar iki cihazda da var, telefonda o turda daha ağır. YouTube çalarken ses
  yakalaması iki cihazda da ~64 ms yavaşlıyor. FAZ 8'de: aynı koşulu tekrarlı ölç (telefon/tablet dönüşümlü),
  göndericide Wi-Fi kilidini dene, Oyun / sunum'daki ~0,4 sn ses gecikmesini de ele al
  (docs/test-sonuclari/2026-12-16-telefon-turu.md).

- [ ] **Asıl darboğaz ses yolu: ~470 ms (Film modu görüntüyü de buna uyduruyor)** (proje sahibinin 19 Aralık 2026 eki).
  Ses gecikmesini kalem kalem ayıran bütçe çıkarılacak. Şimdi kod değiştirilmez. İlk taslak, 17 Aralık kayıtlarından
  (YouTube, ofis 5 GHz, → Grundig TV; medyan ms; kalemler ayrı medyanlardan, toplam birkaç ms tutmayabilir):

  | Kalem | A37, Film | A37, Oyun / sunum | Tab S10+, Film |
  | --- | --- | --- | --- |
  | Yakalama → uygulamanın okuması | 95 | 95 | 95 |
  | Opus kodlama + gönderime kadar | 21 | 21 | 21 |
  | Ağ + TV'de kod çözme | 6 | 4 | 6 |
  | Güvenlik (takılma) payı | 300 | 213 | 210 |
  | TV'nin ses çıkışı (AudioTrack'in bildirdiği) | 100 | 100 | 100 |
  | Parça süresi + sabit pay (koddan) | 35 | 35 | 35 |
  | **Toplam** | **557** | **468** | **467** |
  | Ölçülen ses gecikmesi | 564 | 474 | 474 |

  **Öncelikli iyileştirme (proje sahibi, 19 Aralık 2026):** bütçedeki en büyük kalem 300 ms'lik güvenlik payı;
  ağ durumuna göre uyarlanması (takılma seyrek ve küçükken payın hızla küçülmesi) ilk ele alınacak.

  Ses kodlayıcısı **Opus**'tur (AAC değil). TV'nin hoparlör işlemesi bu sayılarda yok. Açık noktalar: (1) göndericinin
  "yakalama → kodlayıcı çıkışı" günlüğü YouTube çalarken ~37 ms gösteriyor, okuma 95 ms iken bu olamaz; zaman damgası
  hesabı (`AudioCapture.realPtsUs`) incelenmeli, bütçede o satır kullanılmadı; (2) kodlama ile gönderim bekleyişi ayrı
  ölçülmüyor; (3) YouTube yokken okuma ~31 ms, artışın nedeni bilinmiyor.

## FAZ 8: uyumluluk testi cihazları
- [ ] **Eski Android TV (proje sahibinin evinde; 12 Aralık 2026'da bildirildi).** Model ve Android sürümü
  **bekleniyor** (proje sahibi bildirecek). Bilgi gelince ilk bakılacaklar:
  - Android sürümü ≥ 11 mi? Alıcının `minSdk`'si 30; daha eskisine uygulama kurulamaz. Sürüm düşükse
    `minSdk`'yi düşürüp düşürmemek ürün kararıdır (proje sahibine sorulur).
  - Donanım H.264 kod çözücüsü, düşük gecikme modu (`KEY_LOW_LATENCY`) desteği ve Wi-Fi bandı (yalnız 2,4 GHz olabilir).

## 0.9.6 için: Xiaomi'de cihaz adı uygulamaya yansımıyor (27 Aralık 2026)

Redmi Note 13 Pro'da (Android 15, Play'den kurulu 0.9.5 / 6) görüldü: Ayarlar'dan değiştirilen cihaz adı Xiaomi'nin kendi alanına (`persist.sys.device_name`) yazılıyor; uygulamanın okuduğu `Settings.Global.DEVICE_NAME` model adında kalıyor (`DeviceName.kt`). TV'de "… bağlandı" bildiriminde ve eşleşmiş cihazlar listesinde model adı görünüyor. adb ile yazma Xiaomi'de ek güvenlik izni istiyor; açtırılmadı. **Kod değişmedi; karar proje sahibinde.**

**Düzeltme (27 Aralık, aynı gün):** ilk notta "ad uygulama içinden değiştirilebilsin" önerilmişti; bu zaten var: Ayarlar → "Görünen ad" (`DeviceName.set`). Cihazda denendi: ad "Telefonum" yapıldı ve kaydedildi. Uygulamada eksik özellik yok.

Kalan iş (karar proje sahibinde): bu ayarın ilk kullanımda fark edilmesi. Xiaomi'de varsayılan ad model adında kaldığı için kullanıcı ayarı bilmezse TV'de model adı görünür. Seçenekler: ilk eşleşmede adı gösterip "Değiştir" sunmak; "Eşleşti" penceresine "TV'de görünen adınız: …" satırı eklemek; ya da olduğu gibi bırakmak.

Aynı turda görülen dört küçük arayüz konusu (kod değişmedi):

- TV'de PIN ekranının üst satırı uzun adda kesiliyor ("Redmi Note 13 Pro eşleşmek ist…").
- Telefon zaten eşleşmiş TV'den başka TV bulamayınca "PIN ile eşleş" penceresi "TV'de Feyluno TV uygulaması açık mı?" diye soruyor; TV açık ve eşleşmiş olduğu halde.
- **YAPILDI (0.9.6, 30 Aralık; birim testiyle, cihazda denenmedi):** TV, cihaz adını eşleşme anında kaydediyor; telefonda "Görünen ad" değişince "… bağlandı" bildirimi yeni adı gösteriyor ama "Eşleşmiş cihazlar" listesinde eski ad kalıyor (Redmi → Beko, 0.9.5; yeniden eşleşmeden güncellenmiyor).
- PIN alanında klavye "Şifreler" önerisi gösteriyor (alan parola alanı gibi algılanıyor).

## 0.9.7 için (30–31 Aralık 2026 cihaz turundan)

- **Feyluno TV telefona kurulursa uyarı (proje sahibinin isteği, 30 Aralık):** alıcı uygulama TV olmayan bir cihazda açılırsa "Bu uygulama TV içindir" uyarısı göstersin (telefona Feyluno kurulmalı). Yapılmadı; metin ve davranış (yalnız uyarı mı, devam edilebilsin mi; tablet alıcı kullanımı ne olacak) kararı proje sahibinde.
- **"Eşleşmiş cihazlar" listesi odağı (gözlem, düşük öncelik):** liste açılınca odak ilk kaydın "Sil" düğmesinde başlıyor. Onay penceresi var ve odağı "Vazgeç"te (1 Ocak'ta görüldü), yani iki kez Tamam silmiyor; odağın "Kapat"ta başlaması yine de daha temiz olur. Yapılmadı.
- **2,4 GHz önerisi (proje sahibinin isteği, 1 Ocak 2027):** TV 2,4 GHz Wi-Fi'deyken uygulama "Daha akıcı görüntü için 5 GHz Wi-Fi veya kablo kullanın" önerisi göstersin. Gerekçe: aynı videoda TV 2,4 GHz'teyken karelerin %8,2'si atıldı ve 86 ses kesintisi oldu, 5 GHz'te %0,3 ve 3 (docs/test-sonuclari/2026-12-30-cihaz-turu-096.md). Yapılmadı. Karar gerektirenler: öneri nerede görünecek (TV bekleme ekranı, telefon, ikisi); TV'nin bandını telefona bildirmek keşif ya da protokol alanı ister; alıcı manifestinde `ACCESS_WIFI_STATE` **yok** (1 Ocak'ta bakıldı: yalnız INTERNET, ACCESS_NETWORK_STATE, WAKE_LOCK); Wi-Fi frekansını okumak büyük olasılıkla bu yeni izni ister, eklenmeden önce proje sahibine ayrıca sorulur.

## Proje sahibinin kararını bekleyen
- [ ] **Evde tablet alıcıyla yeniden eşleşme gerekir:** 15 Aralık testlerinde telefon ve tablet göndericinin uygulama verisi
  silindi (eski eşleşmeler ve cihaz adı ayarı gitti).
- [ ] **TV'ye uzun süre ulaşılamazsa yansıtma kendiliğinden dursun mu?** Şu an kullanıcı durdurana dek yakalama sürüyor (adım 9 raporu).
- [ ] **Paylaşım penceresi doğrudan tüm ekranı sorsun mu?** Şu an Android'in varsayılanı "Tek bir uygulamayı paylaş" (adım 9 raporu).

## Bilinen ve ertelenen konular

- [x] **Ekran koruyucudan / ana ekrandan dönünce siyah ekran: giderildi (24 Aralık 2026, 0.9.3).** Kök neden: alıcı,
  görüntü yüzeyi yeniden oluşunca anahtar kare istemiyordu; durağan ekranda gönderici kare üretmediği için görüntü
  gelmiyordu. Alıcı artık `keyframe` istiyor. Tablet → Grundig TV'de önce/sonra ölçüldü; panelde gözle ve telefonla
  doğrulanmadı (docs/test-sonuclari/2026-12-24-siyah-ekran-ve-d.md).

- **TV görüntü çözücüsü hatası (21 Aralık 2026):** Grundig'de 14 gün açık kaldıktan sonra `MI_VIDEO_Start Failed`;
  yeniden başlatınca düzeldi, neden bilinmiyor. Yinelenirse: TV ne kadardır açık, öncesinde hangi uygulama çalıştı not et.
  Telefonda "TV görüntüyü gösteremiyor" uyarısı yok (protokole A→G mesajı gerekir); FAZ 8'de değerlendir.
- [x] **Ekran koruyucuda alıcı donuyor (22 Aralık 2026): A + C yapıldı (24 Aralık, 0.9.2).** Göndericide TLS el
  sıkışmasına 5 sn zaman aşımı, "TV yanıt vermiyor…" + "Yeniden dene", öneri listesine ekran koruyucu satırı
  (docs/test-sonuclari/2026-12-24-el-sikisma-zaman-asimi-ve-tablet-turu.md). Tablet → TV'de denendi; telefonla denenmedi.
- **B yapılmayacak (proje sahibi, 24 Aralık 2026):** alıcıda ön plan servisiyle donmayı önlemek. Gerekçe: Android
  14+ uygulamanın TV'yi ekran koruyucudan uyandırmasına izin vermiyor; bağlantı kurulsa bile kullanıcı kumandaya
  basmak zorunda. B kullanıcının işini değiştirmiyor ve alıcıya ek Play beyanı (ön plan servisi) getiriyor.
- [x] **D yapıldı (24 Aralık 2026, 0.9.3, protokol v1.1.1):** ekran koruyucu durumu mDNS TXT `ss`; telefon ana
  ekranında "TV ekran koruyucuda: kumandada Tamam (OK) tuşuna basın." Bilgi bayat kalabilir (docs/protokol.md
  bölüm 2). Tablet → Grundig TV'de denendi (docs/test-sonuclari/2026-12-24-siyah-ekran-ve-d.md).
- [ ] **0.9.5 sonrası açık kalanlar (25 Aralık 2026, docs/test-sonuclari/2026-12-25-ses-atma-siniri.md):** (1) `playBundle` için "hazır" dendi (0.9.5 / 6, kod commit `1b01c2b`); paketi proje sahibi üretir, **Play'e yükleme ayrıca onay ister**; (2) telefon-0 ve tv-1 proje sahibinin yatay içeriğini bekliyor (paketi bekletmez); (3) PIN kilidinin üçüncü basamağı (5 dk) Beko'da denenmedi; (4) 2,4 GHz bant birleşimleri ölçülmedi; (5) Film gecikmesi ≈ 345–360 ms ve Oyun / sunum ses kesintileri: FAZ 8 (ayrı ses bağlantısı). Kapananlar (proje sahibi, 25 Aralık): iki modda dinleme onayı, kamerayla QR, ekran koruyucudan dönüşte görüntü (panelde), telefon-1 onayı; Oyun / sunum sınırı 150 ms'de kalır, alıcıdaki ara yol yapılmaz.
- [x] **0.9.3 turu yeni TV ile yapıldı (aşağıdaki liste; sonuçlar yukarıdaki raporda):** PIN, QR (kamerayla), "Durdur" (bildirim
  dahil), Wi-Fi kapat-aç, gecikme (Oyun / sunum ve Film), dinleme, "Yeniden dene" düğmesi, A metninin görünüşü,
  ekran koruyucu + siyah ekran; telefon (A37) ve tabletle. Ardından telefon görselleri.
- [ ] **Telefon turu 0.9.2 ile yapılmadı (24 Aralık; 0.9.3 turuna devredildi):** Redmi Note 15 Pro `adb install`'ı reddetti ("USB üzerinden
  yükle" kapalı). Telefon (A37 ya da ayarı açılmış Redmi) gelince: PIN, QR, "Durdur", Wi-Fi, gecikme, dinleme;
  telefon ekran görüntüleri (telefon-1 Film modunda, tv-1 yatay, demo modlu durum çubuğu).
- [ ] **KAPALI TESTTEN ÖNCE: ekran koruyucu uyarısı** (proje sahibinin 19 Aralık kararı, A seçeneği). TV ekran
  koruyucudayken bağlanan telefon "kumandada bir tuşa basın" uyarısını yalnız o durumda göstersin. Metin onayı
  bekliyor; ad, kimlik ve simgeyle aynı APK turuna girecek.
- [ ] **TV'deki eşleşmiş cihaz listesinde aynı adlı kayıtlar ayırt edilemiyor** (yalnız tarih; 19 Aralık, FAZ 5 adım 3).
  İstenirse aynı kimlikli eski kayıt yeni eşleşmede değiştirilir veya parmak izinin ilk 4 hanesi gösterilir.
- [ ] **Modem 2,4 GHz ↔ 5 GHz istemcileri arasında trafik geçirmiyor (12 Aralık 2026, ofis ağı).**
  Aynı ağ adına bağlı iki cihazdan biri 2,4 GHz'te, diğeri 5 GHz'teyken birbirlerine ulaşamıyorlar:
  ARP cevapsız, "No route to host". mDNS yayını (çoklu yayın) yine de geçiyor, yani telefon TV'yi listede
  görüyor ama bağlanamıyor. İki kez görüldü: TV 2,4 / bilgisayar 5 GHz; telefon kendiliğinden 2,4'e
  geçince telefon ↔ TV. Wi-Fi kapatılıp açılınca cihaz 5 GHz'e döndü ve sorun geçti. Kullanıcı tarafında
  da olabilir. Adım 9'da (hata mesajları): "TV listede ama bağlanılamıyor" durumu için anlaşılır mesaj,
  örneğin "TV ve telefon aynı Wi-Fi bandında olmayabilir". FAZ 8'deki 2,4 GHz testinde bu durum ayrıca
  denenecek.
  Telefonun Wi-Fi'ye dönünce alıcıya ulaşamaması bu konudan ayrıdır: nedeni TDLS, alıcıda giderildi
  (docs/test-sonuclari/2026-12-12-film-gecikmesi-ve-tdls.md).
- [ ] **Evde bir kez görülen ~40 sn'lik ping/ARP kaybı** (telefon, Wi-Fi'ye döndükten sonra; yansıtma ~5 sn kesildi ve
  kendiliğinden döndü). Nedeni bilinmiyor, yeniden görülürse incelenecek (adım 7 raporu).
- [ ] **LANSMAN ÖNCESİ ŞART — eşleşme bağlantısını doğrulanmış https App Link'e taşı** (proje sahibinin
  12 Aralık 2026 kararı). Şu an TV'deki QR `ekranyansit://pair?...` taşıyor. Bu özel şemayı başka bir uygulama
  da kaydedebilir ve bağlantıyı (tek kullanımlık anahtarla birlikte) o uygulama alabilir. Yapılacaklar:
  - `https://feyluno.com/pair#...` biçimi; anahtar parça (`#`) kısmında, böylece sunucuya
    gitmez.
  - `assetlinks.json` ile Android App Link doğrulaması (`android:autoVerify="true"`).
  - Uygulama kurulu değilse bağlantı web sitesine veya Play Store'a gider.
  - Protokol bölüm 3.2 ve `QrPayload` güncellenir; eski `ekranyansit://` desteği kaldırılır.
  Ön koşul: alan adı — **alındı** (feyluno.com, 19 Aralık 2026). Adımlar: docs/kapali-test-hazirligi.md, "5a. https App Link".
- [x] **PIN denemelerinde artan bekleme süresi** — yapıldı (16 Aralık 2026, protokol v1.0.10; 30 sn / 60 sn /
  5 dk; docs/test-sonuclari/2026-12-16-pin-artan-bekleme.md). Tablet → TV'de denendi.
  - [x] Telefonla (A37) denendi (16 Aralık; docs/test-sonuclari/2026-12-16-telefon-turu.md).
  - [x] QR (17 Aralık) ve iki modda dinleme (Film 17, Oyun / sunum 19 Aralık'ta bildirildi) tamam.
  - [ ] Yeni APK yüklenmeden önce telefon turu (gecikme, dinleme, PIN, "Durdur") son sürümle yinelenecek.
  - [ ] FAZ 8'de değerlendir: sayaç bellekte (TV uygulaması yeniden başlayınca sıfırlanır) ve kilit bütün
    gönderenler için ortak (aynı ağdaki bir cihaz PIN yolunu başkalarına da kapatabilir; QR açık kalır).
- [ ] **FAZ 8 (UDP değerlendirmesi) için ipucu.** Akıştaki takılmaların çoğu 200–230 ms; bu, TCP'nin
  en düşük yeniden gönderme bekleyişine (200 ms) denk. Takılmalar seyrek paket kaybından geliyorsa UDP
  yardım edebilir (kanıtlanmadı). Proje sahibinin kararı: UDP FAZ 8'de kalıyor.
- [x] **Devralma sırasında TV'de kısa görsel pürüzler (FAZ 5)** — bildirim artık yalnız yansıtma sırasında (21 Aralık; docs/test-sonuclari/2026-12-21-arayuz-yenileme-adim1.md); devralmayla denenmedi. "[ad] bağlandı" bildirimi bekleme ekranındaki
  "Bağlantı yöntemi" satırının üstüne biniyor (docs/test-sonuclari/2026-12-12-faz4-adim7-yeniden-baglanma.md).
  Bekleme ekranında kalma hatası 15 Aralık 2026'da giderildi; el değiştirirken kısa bir bekleme ekranı ve
  "Son bağlantı: … Socket closed" yine görünebilir (devralma hata değil).
- [x] **TV'nin "Son bağlantı" satırı normal durdurmada yanıltıcı olabiliyor (FAZ 5)** — release'te gösterilmiyor (21 Aralık). Bildirimden durdurmada bir kez
  "Protokol hatası: Baglanti cerceve ortasinda kesildi" yazdı; oturum doğru kapanmıştı
  (docs/test-sonuclari/2026-12-15-faz4-ofis-tv-testleri.md).
- [ ] **TV'de gösterilen gönderici adı kullanıcının cihaz adıdır** (Ayarlar'daki ad; kişi adı içerebilir).
  Ad, devralma mesajında diğer cihazda ve TV'de görünür. Gizlilik politikasında belirtilmeli (FAZ 10).
- [ ] **TV'de arka plandan dönünce görüntü ~3 sn gecikiyor** (oturum sürüyorsa yeni kod çözücü anahtar kare
  bekliyor). Yüzey yeniden oluşunca hemen anahtar kare istenmeli. FAZ 5 (TV) veya adım 9.
- [ ] **Android 17 yerel ağ izni (`ACCESS_LOCAL_NETWORK`) — hedef API 37'ye çıkınca.** Kaynaklara göre
  (10 Aralık 2026 web araştırması, cihazda henüz doğrulanmadı): API 37'yi hedefleyen uygulama, yerel ağdaki
  her TCP/UDP bağlantısı ve mDNS (`NsdManager`) için bu çalışma zamanı iznine ihtiyaç duyar (izin grubu
  NEARBY_DEVICES). API 36 ve altını hedefleyen uygulamalar `INTERNET` izniyle devam eder ve bu izni
  bildirmemeli/istememeli. İzinsiz davranış kaynaklarda farklı anlatılıyor (bağlantı kesilir;
  `registerService` SecurityException; `discoverServices` sistem seçicisi açar) → cihazda denenecek.
  Google Play'in 25 Ağustos 2027'den itibaren API 37 hedefini zorunlu kılacağı bildiriliyor (Play
  politika sayfasından doğrulanmalı). **Cihazda doğrulandı (10 Aralık 2026, A37 Android 17, hedef 36):**
  sistem izni kendiliğinden verdi (`granted=true`, bayrak `REVOKE_WHEN_REQUESTED`); keşif ve TLS
  bağlantısı izin penceresi olmadan çalıştı (docs/test-sonuclari/2026-12-10-faz4-adim3c-telefonda-kesif.md). TV (Android 14) ve alıcı tablet bugün etkilenmez; alıcı da API 37 hedeflerse
  `registerService` ve gelen bağlantılar için aynı izin gerekir.
  Hedef API 37'ye çıkarken yapılacaklar: (1) iki manifeste `ACCESS_LOCAL_NETWORK`; (2) ilk keşif/
  bağlantıdan hemen önce, açıklamayla izin isteği; (3) reddedilirse anlaşılır mesaj ve sistem ayarına
  yönlendirme (QR/PIN akışı izinsiz çalışamaz); (4) Play Console'da izin gerekçesi beyanı;
  (5) iki uygulamada reddedilmiş izinle test (keşif, bağlantı, yeniden bağlanma).
- [ ] **Kalite/çözünürlük ayarı → FAZ 9** (proje sahibinin kararı). Şimdilik sabit: ekran boyutuna göre en fazla 1080p, 60 fps, 8 Mbit/sn.
- [ ] **Yükleme anahtarı proje sahibinde:** imza ayarı hazır (ortam değişkeni; `playBundle` debug imzalı paketi
  reddeder; docs/test-sonuclari/2026-12-16-kapali-test-imza-ve-aab.md). Anahtarı proje sahibi oluşturur ve depo
  ve OneDrive dışında saklar. Anahtar verilmeyen derlemeler cihaz denemesi için debug imzalı kalır.
- [ ] **Her yayınlanan sürümün `mapping.txt` dosyası saklanacak** (R8; yoksa çökme kayıtları okunamaz). FAZ 4 sonundaki kapalı test sürümüyle başlar.
- [ ] **"Unut" o TV'ye süren yansıtmayı durdurmuyor** (telefon, Ayarlar); yalnız kaydı siliyor. Durdurması beklenir (adım 10 raporu).
- [ ] **Android 15+ alıcıda arka plan:** uygulama arka plana geçince sistem ağını ~6 sn'de kesiyor (tablette ölçüldü), öne gelince
  yansıtma devam ediyor. 60 sn'lik `BackgroundShutdown` yalnız daha eski sürümlerde etkili olur. FAZ 5'te gözden geçirilecek (adım 10 raporu).
- [ ] **Ses pts'si ile bip ölçümü arasında ~35–50 ms fark:** yakalama hattının zaman damgası.
  Kamera/mikrofonla "ekrandan ekrana" ölçümle doğrulanmalı (panel gecikmesi dahil).
- [ ] **Bağlantı başında ses kırpılması:** gönderici açılırken biriken ~200–500 ms ses atılıyor
  (yalnız ilk saniyelerde; dinlemede fark edilmedi).
- [ ] **Kodlayıcı girdi tamponu yoksa ses parçası atılıyor:** Opus kodlayıcının örnek sayacını
  kaydırır (bkz. protokol 6.3); şu ana kadar hiç görülmedi, olursa kaydı var.

- [ ] **FAZ 10 (mağaza öncesi):** gizlilik politikasının (site/gizlilik.html, KVKK maddeleri) hukuki incelemesi.
  Avukata sorulacak iki nokta (proje sahibi, 21 Aralık 2026):
  1. Yurt dışına aktarımın (Cloudflare, Google) KVKK 9. madde kapsamındaki dayanağı.
  2. Cloudflare'in tuttuğu teknik kayıtların (IP adresi vb.) saklama süresi ve metinde nasıl yazılacağı.
- [x] Uzun Film oturumunda "ses ~200 ms önde" görünümü: ölçüm hatasıydı, düzeltildi (19 Aralık;
  docs/test-sonuclari/2026-12-19-film-senkron-uzun-oturum.md).
- [ ] **FAZ 8 (ses):** 44 dk Film oturumunda ses kesinti sayacı 1 → 20 (13'ü durağan bölüm ve sonrasında; aynı belge).
  Kulakla duyulup duyulmadığı bilinmiyor.
