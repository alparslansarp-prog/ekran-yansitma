# Yapılacaklar (ertelenen işler)

Bir faza bağlı ama o fazın kapsamına henüz alınmamış işler. Bir iş yapılınca buradan silinir ve
ilgili test sonucu belgesine bağlantı verilir.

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

## Bilinen ve ertelenen konular
- [ ] **Hareketli içerikte ses kesintisi (ürün sorunu, karar bekliyor).** Neden araştırıldı (10 Aralık
  2026, docs/test-sonuclari/2026-12-10-ses-kesintisi-ab.md): artış 2. adımdaki bağlantı katmanından değil,
  ekran içeriğinden. Sürekli kaydırmada dakikada 23–27 kesinti (FAZ 3 kodu da aynı), durağan ekranda 0,4;
  kesintilerin %96–100'ü ağ takılmalı (ağ maks > 150 ms) aralıklarda. Olası çözümler raporda (sese
  öncelik, takılmada bit hızı düşürme, takılmada ses tamponu, ayrı ses bağlantısı). FAZ 4 kapısındaki
  ses dinleme testi hareketli içerikle de yapılmalı.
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
