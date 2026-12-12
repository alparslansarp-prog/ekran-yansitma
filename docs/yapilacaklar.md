# Yapılacaklar (ertelenen işler)

Bir faza bağlı ama o fazın kapsamına henüz alınmamış işler. Bir iş yapılınca buradan silinir ve
ilgili test sonucu belgesine bağlantı verilir.

## Ofiste Grundig TV ile
Proje sahibinin 12 Aralık 2026 listesi. TV'ye erişim olunca yapılacak; FAZ 4 kapısının TV gerektiren maddeleri buradadır.

- [ ] **Wi-Fi kapı testi:** ofiste **ikinci bir telefonun hotspot ağında**, A37 → Grundig TV, telefonda Wi-Fi 10 sn
  kapat-aç, 3 tekrar (ofis modemi telefonla uyumsuz olduğu için). Evde tablet alıcıyla 3/3 geçti.
- [ ] **Ekran döndürme TV'de** (10 kez) ve **tablet → TV** testi (eşleşme + yansıtma + ses).
- [ ] **Film gecikmesi düzeltmesinin TV'de doğrulanması:** 10 dk Film + yeniden bağlanma sonrası; gecikme tırmanmamalı.
- [ ] **R8 sonrası TV'de gecikme ölçümü** (FAZ 4 gecikme kapısı: Oyun / sunum medyan ≤ ~72 ms, p95 ≤ 100 ms).
- [ ] **Hareketli içerikle iki modda dinleme testi** (proje sahibi yapacak).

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

## FAZ 8: uyumluluk testi cihazları
- [ ] **Eski Android TV (proje sahibinin evinde; 12 Aralık 2026'da bildirildi).** Model ve Android sürümü
  **bekleniyor** (proje sahibi bildirecek). Bilgi gelince ilk bakılacaklar:
  - Android sürümü ≥ 11 mi? Alıcının `minSdk`'si 30; daha eskisine uygulama kurulamaz. Sürüm düşükse
    `minSdk`'yi düşürüp düşürmemek ürün kararıdır (proje sahibine sorulur).
  - Donanım H.264 kod çözücüsü, düşük gecikme modu (`KEY_LOW_LATENCY`) desteği ve Wi-Fi bandı (yalnız 2,4 GHz olabilir).

## Bilinen ve ertelenen konular
- [ ] **Modem 2,4 GHz ↔ 5 GHz istemcileri arasında trafik geçirmiyor (12 Aralık 2026, ofis ağı).**
  Aynı ağ adına bağlı iki cihazdan biri 2,4 GHz'te, diğeri 5 GHz'teyken birbirlerine ulaşamıyorlar:
  ARP cevapsız, "No route to host". mDNS yayını (çoklu yayın) yine de geçiyor, yani telefon TV'yi listede
  görüyor ama bağlanamıyor. İki kez görüldü: TV 2,4 / bilgisayar 5 GHz; telefon kendiliğinden 2,4'e
  geçince telefon ↔ TV. Wi-Fi kapatılıp açılınca cihaz 5 GHz'e döndü ve sorun geçti. Kullanıcı tarafında
  da olabilir. Adım 9'da (hata mesajları): "TV listede ama bağlanılamıyor" durumu için anlaşılır mesaj,
  örneğin "TV ve telefon aynı Wi-Fi bandında olmayabilir". FAZ 8'deki 2,4 GHz testinde bu durum ayrıca
  denenecek.
  **Ek bulgu (12 Aralık 2026, adım 7):** aynı 5 GHz erişim noktasında bile, A37 telefon Wi-Fi'ye yeniden
  bağlanınca modem telefon ↔ TV ve telefon ↔ tablet iletimini, karşı cihaz da yeniden bağlanana kadar kurmuyor
  (kabuktan ping de geçmiyor; telefon ağ geçidine ve PC'ye ulaşıyor). Tablet yeniden bağlanınca olmuyor.
  Rastgele MAC neden değil (telefon MAC'iyle de 3/3 tekrarlandı); asıl neden kanıtlanmadı. TV'nin Wi-Fi'si
  yeniden bağlanınca düzeliyor. Telefonla "Wi-Fi 10 sn kapat-aç" kapı testi bu ağda geçemiyor.
  **Ev ağı sonucu (12 Aralık 2026, alıcı tablet):** aynı telefon 8/8 yeniden bağlandı. Sorun ofis modemi ile A37'nin
  birlikte ürettiği bir sorun; modemin içindeki neden kanıtlanmadı. Evde ayrıca bir kez, Wi-Fi geldikten sonra telefonun
  ping/ARP yanıtları ~40 sn kayboldu, Android ağı düşürdü ve yansıtma ~5 sn kesilip kendiliğinden döndü
  (docs/test-sonuclari/2026-12-12-faz4-adim7-yeniden-baglanma.md).
- [ ] **Film modunda gecikme oturum boyunca tırmanıyor (12 Aralık 2026, alıcı tablet, ev ağı).** 75 sn'de ~155 ms'den
  ~450–565 ms'ye; ağ gecikmesi sabit, takılma payı sabit, ama `PlayoutScheduler` hedefi ve eklenen sessizlik artıyor.
  Neden bilinmiyor. Önce TV'de de olup olmadığına bakılacak (Wi-Fi kapat-aç sonrası uzun oturum), sonra düzeltilecek.
  FAZ 4 ses kapısından önce kapanmalı (adım 7 raporu, "Yan bulgu").
- [ ] **Adım 9: yeniden bağlanma uzun sürerse kullanıcıya ne yapacağını söyleyen mesaj** (proje sahibinin
  12 Aralık 2026 talimatı). Yeniden bağlanma belirli bir süre içinde (ör. 15 sn) olmazsa telefonda:
  "TV'ye ulaşılamıyor. Telefon ve TV aynı Wi-Fi ağında mı? Sorun sürerse TV'nin Wi-Fi'ını kapatıp açın."
  Neden: yukarıdaki modem davranışı kullanıcı modemlerinde de çıkabilir. Mesaj, 2,4/5 GHz bandı farkını da
  kapsamalı. Süre ve metin adım 9'da kararlaştırılır.
- [ ] **Adım 9: TV eşleşmeyi silmişse telefon yeniden PIN akışı önermeli.** Şu an telefonda kayıt durduğu
  için TV "kayıtlı" görünüyor; bağlantı "Alıcı bu cihazla eşleşmemiş" hatasıyla bitiyor. Öneri: bu hatada
  kaydı "eşleşme gerekli" diye işaretleyip PIN penceresini açmak. Eşleşmeyi silme arayüzü de adım 9
  (telefon) ve FAZ 5'te (TV) yapılacak (docs/test-sonuclari/2026-12-12-faz4-adim5-pin-eslesmesi.md).
- [ ] **LANSMAN ÖNCESİ ŞART — eşleşme bağlantısını doğrulanmış https App Link'e taşı** (proje sahibinin
  12 Aralık 2026 kararı). Şu an TV'deki QR `ekranyansit://pair?...` taşıyor. Bu özel şemayı başka bir uygulama
  da kaydedebilir ve bağlantıyı (tek kullanımlık anahtarla birlikte) o uygulama alabilir. Yapılacaklar:
  - Kendi alan adımızda `https://<alan-adı>/pair#...` biçimi; anahtar parça (`#`) kısmında, böylece sunucuya
    gitmez.
  - `assetlinks.json` ile Android App Link doğrulaması (`android:autoVerify="true"`).
  - Uygulama kurulu değilse bağlantı web sitesine veya Play Store'a gider.
  - Protokol bölüm 3.2 ve `QrPayload` güncellenir; eski `ekranyansit://` desteği kaldırılır.
  Ön koşul: alan adı (ürün kararı, proje sahibinde).
- [ ] **LANSMAN ÖNCESİ ŞART — PIN denemelerinde artan bekleme süresi** (FAZ 8; proje sahibinin 12 Aralık
  2026 kararı: bu yapılmadan mağazaya çıkılmaz). Şu an PIN başına 3 deneme var, sonra yeni PIN.
  Arka arkaya yenilenen PIN'lerle uzun süreli deneme yine de mümkün. Öneri: yenilemeden sonra artan bekleme
  süresi (ör. 30 sn, 1 dk, 5 dk) ve TV'de "çok fazla yanlış deneme" uyarısı.
- [ ] **Adım 9: eşleşmemiş cihaz mesajı tutarsız.** Telefon logu "kalıcı hata" diyor, ekran ise "2 sn sonra
  yeniden denenecek" gösteriyor; yakalama da gereksiz yere sürüyor (12 Aralık 2026, adım 4 cihaz testi).
- [ ] **FAZ 8 (UDP değerlendirmesi) için ipucu.** Akıştaki takılmaların çoğu 200–230 ms; bu, TCP'nin
  en düşük yeniden gönderme bekleyişine (200 ms) denk. Takılmalar seyrek paket kaybından geliyorsa UDP
  yardım edebilir (kanıtlanmadı). Proje sahibinin kararı: UDP FAZ 8'de kalıyor.
- [ ] **Devralma sırasında TV'de kısa görsel pürüzler (FAZ 5).** El değiştirirken ~1 sn bekleme ekranı ve
  "Son bağlantı: Bağlantı hatası: Socket closed" görünüyor (devralma hata değil); "[ad] bağlandı" bildirimi
  bekleme ekranındaki "Bağlantı yöntemi" satırının üstüne biniyor
  (docs/test-sonuclari/2026-12-12-faz4-adim7-yeniden-baglanma.md).
- [ ] **TV'de gösterilen gönderici adı kullanıcının cihaz adıdır** (Ayarlar'daki ad; kişi adı içerebilir).
  Ad, devralma mesajında diğer cihazda ve TV'de görünür. Gizlilik politikasında belirtilmeli (FAZ 10).
- [ ] **TV'de arka plandan dönünce görüntü ~3 sn gecikiyor** (oturum sürüyorsa yeni kod çözücü anahtar kare
  bekliyor). Yüzey yeniden oluşunca hemen anahtar kare istenmeli. FAZ 5 (TV) veya adım 9.
- [ ] **TV arka plandayken ses 60 sn boyunca çalmaya devam ediyor** (sonra sunucu kapanınca durur). İstenirse
  arka plana geçer geçmez ses kısılabilir; ürün kararı, FAZ 5.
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
- [ ] **Release imzası geçici:** release APK'lar şimdilik yerel *debug* anahtarıyla imzalanıyor (cihazda
  denemek için, FAZ 4 adım 2). Play yayınından önce gerçek yükleme anahtarı oluşturulacak ve
  depo dışında saklanacak (anahtar dosyası asla commit edilmez).
- [ ] **R8 (küçültme) release'te açılacak:** Bouncy Castle release APK'yı ~5,9 MB büyüttü.
- [ ] **Ses pts'si ile bip ölçümü arasında ~35–50 ms fark:** yakalama hattının zaman damgası.
  Kamera/mikrofonla "ekrandan ekrana" ölçümle doğrulanmalı (panel gecikmesi dahil).
- [ ] **Bağlantı başında ses kırpılması:** gönderici açılırken biriken ~200–500 ms ses atılıyor
  (yalnız ilk saniyelerde; dinlemede fark edilmedi).
- [ ] **Kodlayıcı girdi tamponu yoksa ses parçası atılıyor:** Opus kodlayıcının örnek sayacını
  kaydırır (bkz. protokol 6.3); şu ana kadar hiç görülmedi, olursa kaydı var.
