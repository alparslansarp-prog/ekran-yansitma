# Beko / ev ağı: 0.9.3 turu (24 Aralık 2026 akşamı)

**Alıcı:** Beko Google UHD TV (Android TV 14 / API 34, 4K panel, kod çözücü `c2.mtk.avc.decoder`), kablosuz adb.
**Göndericiler:** Samsung Galaxy A37 5G (Android 17) ve Galaxy Tab S10+ (Android 17).
**Ağ:** ev modemi (tek ağ adı, 2,4 GHz ve 5 GHz aynı adla, bant yönlendirmeli). Telefon ve tablet 5 GHz, sinyal
−50 dBm dolayında. **TV'nin sinyali zayıf: 5 GHz'te −65…−71 dBm.** TV tur boyunca modemce birkaç kez 2,4 GHz'e
ve geri taşındı (aşağıda).
**Sürüm:** 0.9.3 (4), yerel release (debug anahtarıyla imzalı): gönderici sha1 `47492116…`, alıcı `ddba3e9d…`.

Bu belgedeki hiçbir sayı Grundig TV / ofis ağı için değildir; oradaki sonuçlar ayrı belgelerde. Görüntü sonuçları
TV'nin ekran görüntüsünden ve kayıtlardan; **panelde gözle doğrulanmadı, ses dinlenmedi, QR kamerayla okutulmadı**
(üçü de proje sahibinde).

## Özet

| Konu | Sonuç |
| --- | --- |
| PIN (A37, tablet) | geçti |
| QR (A37, bağlantıyla; kamerayla değil) | geçti; kullanılmış QR reddedildi |
| "Durdur": 5 durum (A37, tablet) | durdurma her seferinde kesin; **iki cihazda da 4. başlatmada TV ağdan düştü** (modem TV'yi 2,4 GHz'e taşıdı) |
| Wi-Fi kapat-aç, tablet | 10/10, 0,13–0,32 sn |
| Wi-Fi kapat-aç, A37 | **8/10**: 7 koşu ≤ 0,28 sn, 1 koşu 3,76 sn, **2 koşu 18 sn'de geri gelmedi** (o anlarda TV ağda yoktu) |
| Döndürme (A37) | 10/10, çökme yok |
| Devralma (iki yön) | geçti |
| Gecikme, tablet → Beko | Oyun / sunum medyan 45,2 ms, p95 61,5 ms; Film 268 ms, ses-görüntü farkı 17 ms |
| Gecikme, A37 → Beko | **sorunlu**: Oyun / sunum medyan 52–55 ms ama p95 69–102 ms; bit hızı 8 → ~2,5 Mbit/sn'ye düştü, seste kesinti |
| Siyah ekran düzeltmesi (A37, Oyun / sunum) | geçti: çık-dön ve ekran koruyucu senaryosunda +1 sn'de görüntü |
| D (ekran koruyucu uyarısı) | geçti (A37 ve tablet) |
| "Yeniden dene" düğmesi (tablet) | geçti |
| A metni (öneri listesi) | ekranda görüldü |
| Ses ve bildirim izni reddi (A37) | geçti |

**Tur temiz değil.** Uygulama hatası bulunmadı, ama iki açık konu var: TV'nin ağdan düşmesi (modem / sinyal) ve
A37'den gönderimde düşük hız (nedeni bulunamadı). `playBundle` için "hazır" denmiyor.

## 1. Eşleşme

- **PIN:** A37 ve tablette yanlış PIN "PIN yanlış. Kalan deneme: 2", TV'deki PIN değişmedi; doğru PIN altıncı hanede
  kendiliğinden denendi, "Eşleşti". TV'de "Eşleşmiş cihazlar (2)". (3 yanlışta yenileme ve artan bekleme bu turda
  yinelenmedi.)
- **QR (A37):** TV ekranındaki QR çözülüp bağlantı olarak verildi; onay penceresi ("…eşleşilsin mi?") → "Eşleş" →
  "Eşleşti" (42 ms). Aynı QR ikinci kez: "QR kodunun süresi dolmuş veya kullanılmış". **Kamerayla okutma yapılmadı.**

## 2. "Durdur"

Beş durum (ön planda düğme; ön planda bildirim; Ayarlar öndeyken bildirim; ana ekranda bildirim; 20 sn arka plandan
dönüp düğme). Durdurulan her koşuda servis ve ekran yakalama kaydı 0, TV'de "kullanıcı durdurdu", sonrasında yeni
bağlantı denemesi 0, çökme 0. Bildirimden "Durdur" A37'de 2/2, tablette 2/2.

"Ana ekranda bildirim" durumu iki cihazda da **denenemedi**: yansıtma başlar başlamaz "Bağlantı koptu, yeniden
bağlanılıyor…" çıktı. TV kaydı: oturum açıldıktan 0,3 sn sonra modem TV'ye bant değiştirme isteği gönderdi
(`WNM: Preferred List Available`), TV 2,4 GHz'e geçerken ~25 sn ağdan düştü (PC'den adb de koptu). Gönderici
kendiliğinden yeniden bağlandı.

## 3. TV'nin ağdan düşmesi (modem bant yönlendirmesi)

Tur boyunca (≈ 75 dk) benim yapmadığım en az 5 kopma: 21:25, 21:34, 21:41, 21:44, 22:10; her biri 25–50 sn.
Görülenlerin hepsinde TV bant değiştiriyordu (5 GHz ↔ 2,4 GHz, aynı modem). TV'nin 5 GHz sinyali −65…−71 dBm.
Kopma sırasında telefon "TV'ye ulaşılamıyor / Bağlantı koptu, yeniden deneniyor" gösterir ve TV dönünce kendiliğinden
devam eder (A metni testinde 40 sn'lik kesintiden sonra da devam etti). Bu, uygulamanın düzeltebileceği bir şey değil;
ama testçilerde de görülecek bir ev ağı davranışı.

Denenebilecekler (proje sahibi): TV'yi modeme yaklaştırmak veya kabloyla bağlamak; modemde bant yönlendirmeyi
kapatmak ya da 2,4 / 5 GHz'e ayrı ad vermek.

## 4. Wi-Fi 10 sn kapat-aç (kapı ölçütü: ağ geldikten sonra ≤ 5 sn)

| Gönderici | Sonuç | Süreler |
| --- | --- | --- |
| Tablet | **10/10** | 0,13–0,32 sn; TLS el sıkışma 23–62 ms |
| A37 | **8/10** | 0,11–0,28 sn (7 koşu), 3,76 sn (1 koşu); 2 koşuda 18 sn içinde bağlanamadı |

A37'nin iki başarısız koşusunda gönderici doğru davrandı (3 sn'de bir deneme, "failed to connect"); aynı anda PC'nin
TV ile adb bağlantısı da kopuktu, yani TV ağda değildi (bölüm 3). Tablet serisi boyunca TV hiç düşmedi.

## 5. Gecikme (YouTube, hareketli video; alıcı Beko TV)

| Gönderici, mod | Görüntü medyan | p95 (pencere medyanı / en kötü) | Ağ medyan | Ses | Not |
| --- | --- | --- | --- | --- | --- |
| Tablet, Oyun / sunum | 45,2 ms | 61,5 / 62,7 ms | 18,8 ms | 285 ms (görüntüden ~239 ms geride) | 7,8 Mbit/sn, takılma yok |
| Tablet, Film | 268,2 ms | 269,6 / 269,8 ms | 20,4 ms | 285 ms; ses-görüntü farkı 17 ms | 7,9 Mbit/sn |
| A37, Oyun / sunum (TV 5 GHz) | 54,9 ms | **101,6 / 125,1 ms** | 25,2 ms | 502 ms | bit hızı çarpanı 0,25 (≈ 2,6 Mbit/sn), yazmada 100–259 ms beklemeler, ses karesi atıldı |
| A37, Film (TV 5 GHz) | 349,4 ms | 359,4 / 366,1 ms | 29,5 ms | 352 ms; fark 3 ms | ≈ 2,4 Mbit/sn, seste kesinti sayacı 33 → 37 |
| A37, Oyun / sunum (TV 2,4 GHz) | 51,8 ms | 69,4 / 134,0 ms | 22,6 ms | 429 ms | ≈ 2,4 Mbit/sn, yazmada ~75 ms beklemeler |

Kapı ölçütü (Oyun / sunum medyan ≤ ~72 ms, p95 ≤ 100 ms): **tablet karşılıyor; A37 medyanda karşılıyor, p95'te bir
koşuda aşıyor.** TV'nin kayıt tamponu küçük olduğu için her ölçümde yalnız son ~30 sn'nin (5–6 pencere) gecikme
satırları alınabildi; gönderici satırları bütün süreyi kapsıyor.

**A37'nin yavaşlığı açık bulgu, kök neden bulunamadı.** Bilinenler: TV hangi bantta olursa olsun sürüyor; aynı TV'ye
tablet tam hızda gönderiyor; A37'nin Wi-Fi sayaçlarında gönderimde %10–27 yeniden deneme var (sinyali −50 dBm);
A37 modeme ping'te normal (ort. 8 ms). Aynı telefon 22 Aralık'ta ofis ağında / Grundig'de sorunsuzdu (0.9.1).
Ayırt edici deneme yapılmadı: A37 → tablet alıcı (TV devre dışı) ve A37'yi USB kablosuz / başka konumda denemek.

Tabletteki "video oynamıyor" sorunu çözüldü: YouTube açılışta "yakındaki cihazlar" izni soruyor, pencere videoyu
kapatıyordu. "İzin verme" seçildi (tablette YouTube için bu izin artık reddedilmiş durumda).

## 6. Siyah ekran düzeltmesi ve D, Beko'da

| Senaryo (durağan içerik: Feyluno ekranı) | Sonuç |
| --- | --- |
| A37, Oyun / sunum; yansıtırken TV'de Ana ekran → 5 sn → geri | +1 sn'deki ilk görüntüde telefon ekranı var; gönderici kaydında anahtar kare isteği |
| A37, Oyun / sunum; TV ekran koruyucuda → "Yansıt" → kumandada Tamam | ana ekranda "TV ekran koruyucuda: kumandada Tamam (OK) tuşuna basın."; Tamam'dan sonra +1 sn'de görüntü ve "bağlandı" bildirimi |
| Tablet; TV ekran koruyucuda, alıcı donmuş (48 sn'de dondu) → "Yansıt" | 5 sn sonra "Yansıtma durdu / TV yanıt vermiyor… / **Yeniden dene**"; Tamam + "Yeniden dene" → yansıtma başladı, TV'de görüntü |

Beko'da geliştirici seçeneklerindeki "Uyanık kal" açık olduğu için ekran koruyucu hiç başlamıyordu; testte geçici
kapatıldı, sonra yeniden açıldı (ekran koruyucu süresi de 10 dk'ya geri alındı).

## 7. Keşif ve bant birleşimleri (madde 3; **eksik**)

Ölçülebilen tek birleşim (TV'yi modem kendisi 2,4 GHz'e taşıdığında):

| TV | Gönderici | Keşif |
| --- | --- | --- |
| 2,4 GHz | A37 5 GHz | çalıştı; uygulama sıfırdan açıldıktan ≤ 6 sn sonra "HAZIR TV" |
| 2,4 GHz | tablet 5 GHz | çalıştı; ≤ 5 sn |
| 5 GHz | A37 / tablet 5 GHz | çalıştı (bütün tur) |

Yani **bu modemde** bantlar arası keşif çalışıyor; ofis modeminde (tablet 2,4 / TV 5 GHz) çalışmamıştı. Ofisteki
gözlem: liste boş kalınca "Eşleşmiş, şu an ağda görünmüyor" + soluk "TV aranıyor" düğmesi; 8 sn sonra "Yine de
bağlanmayı dene" ve yardım satırı; düğmeyle bağlantı kuruldu. "Gönderici 2,4 GHz" birleşimleri bu ağda ölçülemedi:
cihazı belli bir banda bağlamak için ya Wi-Fi şifresi ya da modemde ayrı ağ adı gerekiyor.

## 8. Diğer kontroller

- **A metni:** yansıtırken TV'nin Wi-Fi'si 40 sn kapatıldı; telefonda "BAĞLANTI BEKLENİYOR" + "TV'ye ulaşılamıyor,
  yeniden deneniyor…" + dört öneri satırı (ekran koruyucu satırı dahil). TV dönünce kendiliğinden "YANSITILIYOR".
  Görüntü: `docs/ekranlar/yeni/tel-33-baglanti-oneri-listesi.png`. Görsel not: madde işaretli satırlar ortalanmış,
  okunuyor ama dağınık duruyor.
- **İzin reddi (A37):** ses kaydı ve bildirim izinleri sıfırlanıp ikisi de reddedildi. Yansıtma başladı (TV'de
  görüntü var); ekranda "Ses: kapalı. Ses izni verilmedi; yalnızca görüntü gidiyor. …" + "Ayarları aç". Bildirim
  panelinde yansıtma bildirimi yok (izin reddedildiği için); uygulamadaki "Durdur" çalıştı, çökme yok. İzinler
  testten sonra geri verildi. Görüntü: `tel-34-ses-izni-reddedildi.png`.
- **Döndürme (A37):** 10 çevirmede TV boyutu 1920×880 ↔ 880×1920, her seferinde görüntü var, çökme 0.
- **Devralma:** tablet yansıtırken A37 başladı → tablette "Yansıtma [ad] tarafından devralındı." + "Yeniden bağlan",
  servis 0, kendiliğinden yeniden deneme yok; ters yönde de aynı.

## 9. Görseller (madde 5)

- **telefon-1 (Film modu):** A37'de yeniden çekildi (`docs/ekranlar/yeni/tel-35-ana-ekran-film-beko.png`), mağaza
  görseline **işlenmedi**: Samsung demo mod komutlarını uygulamadı (saat ve bildirim simgeleri değişmedi) ve ekranda
  TV adı olarak "Beko Google UHD TV" yazıyor.
- **telefon-0 ve tv-1:** çekilmedi; kendi çektiğimiz yatay içerik gerekiyor.
