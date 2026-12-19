# Feyluno APK'ları: telefon turu (19 Aralık 2026)

**Durum: Oyun / sunum dinlemesi dışında tamam.**

- Gönderici `com.feyluno.sender`, release, sha1 `3f28f039…` (Galaxy A37 5G, Android 17; tablete de kuruldu).
- Alıcı `com.feyluno.receiver`, release, sha1 `693a8312…` (Grundig Google TV, Android 14; tablete de kuruldu).
- Eski `com.ekranyansitma.*` uygulamaları üç cihazdan kaldırıldı. Ofis Wi-Fi'si, 5 GHz. TV tuşları adb ile gönderildi.
- İki proje ve protocol-spec: birim testleri ve release kontrolü geçti.
- Tablette yeni uygulamalar açılıp denenmedi.

| Kontrol | Sonuç |
|---|---|
| PIN: yanlış sonra doğru | **geçti** ("Kalan deneme: 2", sonra "Eşleşti") |
| PIN paneli TV güvenli alanında | **geçti** (yazılar x 652–1269, y 698–968; alt sınır 1026) |
| Ekran koruyucu, PIN penceresi | **geçti**: uyarı TV uyurken görünür, "Tamam" tuşundan sonra kalkar |
| Ekran koruyucu, bağlanma/yansıtma | **geçti**: uyarı uygulamada ve bildirimde; tuştan sonra "Ekranınız TV'ye yansıtılıyor" |
| "Durdur": ön planda, Ayarlar öndeyken bildirimden, ana ekranda bildirimden | **geçti** (servis 0, yakalama 0, yeni bağlantı yok, çökme yok) |
| `feyluno://pair` bağlantısıyla eşleşme (QR, TV ekranından çözülerek) | **geçti** |
| Ayarlar'da gizlilik bağlantısı | tarayıcı açıldı (sayfa henüz yayında değil) |
| TV bekleme ekranında gizlilik satırı | görünüyor |
| Kamerayla QR ("QR tara"), proje sahibi | **geçti** (TV logu 14:46:49 "QR ile eslesti") |
| Dinleme, Film, proje sahibi: "kesinti yok, ses iyi" | **geçti** (aşağıda log) |
| Dinleme, Oyun / sunum, proje sahibi: "kesinti yok" | **logla doğrulanamadı** |

## Gecikme (YouTube videosu, telefon → TV)

| Koşu | Süre | Görüntü medyan | p95 (pencere medyanı) | Ses medyan | Kesinti |
|---|---|---|---|---|---|
| Oyun / sunum 1 | 90 sn | 55 ms | **103 ms** | 564 ms | 2 → 8 |
| Oyun / sunum 2 | 150 sn | 49 ms | 73 ms | 550 ms | 1 → 3 |
| Film | 90 sn | 539 ms | 549 ms | 540 ms | 1 → 2 |

- FAZ 4 ölçütü (medyan ≤ 72 ms, p95 ≤ 100 ms): ikinci koşu geçti, ilki p95'te 3 ms aştı. İlk koşuda ağ p95'i
  18 pencerenin 7'sinde 100 ms üstündeydi (ikincide 30'da 1); neden ağ takılması görünüyor, ayrıca kanıtlanmadı.
- Ses gecikmesi 17 Aralık'takinden (Oyun 474 ms) yüksek: güvenlik payı 283–300 ms'ye çıktı. FAZ 8'deki öncelikli madde.

## Bulgular

- Google TV ekran koruyucusunu yalnız "Tamam" ve "Geri" kapatıyor; ok ve ses tuşları kapatmıyor (adb ile ölçüldü,
  gerçek kumandayla denenmedi). Uyarı metni proje sahibinin onayıyla "Tamam (OK) tuşuna basın" oldu.
- PIN penceresi açıkken TV ekran koruyucuya **sonradan** girerse uyarı çıkmaz (yalnız pencere açılırkenki durum).
- Bir denemede TV 150 sn ekran koruyucuya girmedi. Uygulama penceresinde ekranı açık tutan bayrak yoktu; tek kilit
  Android'in `UndimDetectorWakeLock`'uydu. Üç dakika sonraki denemede girdi.

## Elle yapılan adımların log kontrolü (14:46–14:50)

- Film oturumu 14:46:59'da başladı (TV ve telefon logu: `FILM`), ses açık. Görüntü ~563 ms, ses ~565 ms (eşzamanlı).
- Ses oynatıcısının kesinti sayacı ilk dakikada 3 → 8 oldu; proje sahibi kesinti duymadı. Sayaç kulakla duyulmayan
  boşlukları da sayıyor olabilir (doğrulanmadı); FAZ 8 ses maddesiyle birlikte incelenecek.
- **Oyun / sunum moduna geçiş logda yok:** yansıtma 14:51'e kadar kesilmeden Film modunda sürdü. Bu dinleme
  yinelenmeli.

## Sonradan yapılan değişiklik: TV bekleme ekranı

Release'te IP ve parmak izi satırı kaldırıldı (debug'da duruyor; ağ yoksa uyarı her derlemede görünür). Yeni alıcı
sha1 `cfa9b78a…` (TV ve tablet). Yalnız etkilenen adımlar yinelendi, hepsi geçti: bekleme ekranında satır yok; PIN ile
eşleşme; `feyluno://pair` ile eşleşme; yansıtma sırasında TV'de yazı yok; "Durdur". Gönderici değişmedi (`3f28f039…`).
Kamerayla QR, önceki alıcıyla yapıldı; QR içeriği ve eşleşme kodu değişmedi.
