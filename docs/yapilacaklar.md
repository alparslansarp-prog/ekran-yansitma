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
- [ ] **FAZ 4 kapısından önce: ses kesintisi yeniden ölçümü.** Adım 2'de release'te dakikada 5–8 kesinti
  görüldü (FAZ 3'te ~2). En az 3 dk, ısınma hariç, iki modda ölçülüp FAZ 3 ile karşılaştırılacak
  (docs/test-sonuclari/2026-12-09-faz4-adim2-release-baglanti.md).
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
