# El sıkışma zaman aşımı (C), öneri satırı (A), TXT denemesi (D), siyah ekran ve tablet turu (24 Aralık 2026)

Sürüm: **0.9.2 (versionCode 3)**, yerel release (R8'li, debug anahtarıyla imzalı).
Gönderici sha1 `4fe959a34fb8…` (Tab S10+), alıcı `e823833b547d…` (Grundig Google TV).
Ağ: ofis Wi-Fi, 5 GHz. Birim testleri ve release kontrolü: iki projede 0 hata.

**Bu turda telefon yok.** Bilgisayara A37 yerine Redmi Note 15 Pro (Android 15, HyperOS 2) bağlıydı; telefon
`adb install`'ı reddetti (`INSTALL_FAILED_USER_RESTRICTED`: geliştirici seçeneklerinde "USB üzerinden yükle" kapalı).
Aşağıdaki bütün cihaz sonuçları **tablet (Tab S10+) → TV** içindir. Telefon turu, telefon ekran görüntüleri ve
telefonla gecikme ölçümü **yapılmadı**.

## 1. Yapılan değişiklikler (yalnız gönderici)

- **C.** `StreamClient.TlsConnector`: TLS el sıkışmasına 5 sn zaman aşımı.
  - Kullanıcının başlattığı ilk bağlantıda aşılırsa yansıtma durur (yakalama servisi kapanır) ve şu gösterilir:
    "TV yanıt vermiyor. TV ekran koruyucudaysa kumandada bir tuşa basın, sonra yeniden deneyin." + **"Yeniden dene"**.
  - Oturum bir kez açıldıktan sonraki kendiliğinden yeniden bağlanmalarda (Wi-Fi kapat-aç) aşım yalnız yeniden
    denenir, yansıtmayı durdurmaz. O durumda görünen metin (yeni, **onay bekliyor**): "TV yanıt vermiyor. TV ekran
    koruyucudaysa kumandada bir tuşa basın; yansıtma kendiliğinden devam eder."
- **A.** "TV'ye bağlanılıyor…" önerilerine satır: "• TV ekran koruyucudaysa kumandada bir tuşa basın."
- **Yardım satırı** ("Yine de bağlanmayı dene" altında): "Bazı modemler TV'yi listede göstermez. TV açık ve aynı
  Wi-Fi'daysa yine de bağlanabilirsiniz."
- Alıcı kodu değişmedi; yalnız sürüm numarası arttı.

### Testler (önce başarısız, sonra geçen)

| Test (`StreamClientTlsTest`) | Düzeltmesiz | Düzeltmeyle |
| --- | --- | --- |
| İlk bağlantıda el sıkışmaya yanıt gelmezse süresiz beklenmez, "TV yanıt vermiyor" diye durur | başarısız | geçti |
| Oturum açıldıktan sonra el sıkışma zaman aşımı yeniden denenir, alıcı dönünce bağlanır | başarısız | geçti |
| El sıkışma zaman aşımı bağlayıcının döndürdüğü sokette kalmaz | başarısız | geçti |

### Cihazda bulunan hata (düzeltildi)

İlk sürümde (commit `6f75001`) 5 sn'lik zaman aşımı soketin üzerinde kalıyordu. Medya bağlantısının kapanma
izleyicisi, hiç veri gelmeyen okumada 5 sn'de bir zaman aşımına uğrayıp oturumu koparıyordu: yansıtma her ~6 sn'de
bir kopup yeniden kuruluyordu (tablet kaydı: 11:19:22 açıldı, 11:19:27 "Medya bağlantısı koptu", 11:19:28 açıldı …).
Birim testleri görmedi; tablet → TV denemesinde çıktı. JVM'in TLS katmanı bu davranışı göstermediği için test,
bağlayıcının sözleşmesini (dönen sokette zaman aşımı 0) sınayacak biçimde yazıldı. Düzeltme: commit `20b139c`.
Doğrulama: 40 sn'lik oturumda tek "Oturum açıldı" kaydı; Wi-Fi serisi ve gecikme ölçümü bu sürümle yapıldı.

## 2. C senaryosu cihazda (tablet → TV)

TV ekran koruyucu süresi geçici olarak 1 dk yapıldı (sonda 10 dk'ya geri alındı).

| Adım | Sonuç |
| --- | --- |
| Ekran koruyucudayken bağlan (alıcı donmamış) | bağlandı; "TV ekran koruyucuda: kumandada Tamam (OK) tuşuna basın." |
| "Durdur", alıcının donmasını bekle | `isFrozen=true` |
| Donmuşken "Yansıt" | 5 sn sonra "Yansıtma durdu / TV yanıt vermiyor. TV ekran koruyucudaysa kumandada bir tuşa basın, sonra yeniden deneyin. / Yeniden dene"; yakalama servisi kapalı, 8 sn sonra da kapalı |
| Kayıt | `TV el sikismaya 5000 ms icinde yanit vermedi (ilk baglanti=true)` |
| Kumandada Tamam, sonra yeniden başlat | bağlandı (bu adımda yukarıdaki 5 sn hatası görüldü; düzeltmeden sonra oturum kararlı) |

"Yeniden dene" düğmesinin kendisine betikle basıldığı doğrulanmadı: betik ekranda önce gelen "Yansıt" düğmesine
basmış olabilir; ikisi aynı işi başlatır. Düğme ekran metninde görüldü.

## 3. Tablet → TV kısa tur (0.9.2)

| Test | Sonuç |
| --- | --- |
| PIN: yanlış | reddedildi, "Kalan deneme: 2" |
| PIN: doğru (altıncı hanede kendiliğinden) | "Eşleşti" |
| QR bağlantısı (TV ekranındaki QR çözülüp `feyluno://pair` bağlantısı olarak verildi; kamera yok) | onay penceresi → "Eşleşti" (28 ms) |
| Aynı QR ikinci kez | reddedildi: "QR kodunun süresi dolmuş veya kullanılmış" |
| Yansıt | 1920×1200, 60 fps, ses açık; 40 sn tek oturum |
| "Durdur" ön planda (3 kez) | 3/3: servis kapandı, TV'de "kullanici durdurdu", yeni bağlantı yok |
| "Durdur" bildirimden | 1/1 (elle yinelenen denemede): servis kapandı, 15 sn sonra da kapalı |
| Wi-Fi 10 sn kapat-aç, 10 koşu | **10/10**, 0,15–0,21 sn; TLS 30–71 ms; bağlantı hatası yok |
| Gecikme, Oyun / sunum | aşağıda |

"Durdur" betiğinin bildirimden durdurma iki durumunda (başka uygulama öndeyken, ana ekrandayken) yansıtma kapanmadı
göründü. Neden betikti: bildirim listesi kalabalıktı, betiğin bildirimi genişletme hareketi düğmeyi açmadı.
Bildirim elle genişletilip "Durdur"a basılınca kapandı. "Başka uygulama öndeyken bildirimden" durumu bugün ayrıca
yinelenmedi.

### Wi-Fi serisi

| Koşu | Ağ geldi | TLS (ms) | Süre (sn) |
| --- | --- | --- | --- |
| 1 | 11:47:48.744 | 37 / 45 | 0,17 |
| 2 | 11:48:31.521 | 57 / 36 | 0,21 |
| 3 | 11:49:15.128 | 34 / 71 | 0,20 |
| 4 | 11:49:58.595 | 30 / 35 | 0,15 |
| 5 | 11:50:42.128 | 30 / 51 | 0,15 |
| 6 | 11:51:25.734 | 36 / 34 | 0,19 |
| 7 | 11:52:09.262 | 38 / 56 | 0,15 |
| 8 | 11:52:52.745 | 39 / 39 | 0,20 |
| 9 | 11:53:36.297 | 39 / 41 | 0,18 |
| 10 | 11:54:19.889 | 35 / 65 | 0,20 |

### Gecikme (gönderici Tab S10+, alıcı Grundig Google TV, ofis Wi-Fi 5 GHz, YouTube videosu 150 sn)

- **Oyun / sunum:** görüntü medyan **62,5 ms** (pencere aralığı 47,0–64,3), p95 medyanı **78,6 ms**; 30 pencereden
  1'inde p95 138,7 ms. Ağ medyanı 25,9 ms. Kapı sınırları (medyan ≤ ~72 ms, p95 ≤ 100 ms) içinde.
  Ses bu modda görüntünün ~440 ms gerisinde (ses medyan 502 ms; tabletin ses yakalaması 95 ms ve düzensiz).
  Bu, tabletle ölçülen değerdir; A37 ile 22 Aralık'ta ölçülen (medyan 49 ms) ile karşılaştırılamaz.
- **Film: ölçülemedi.** İki denemede de tablette video oynamadı (150 sn'de 112–121 kare); sayılar geçersiz.

## 4. D: ekran koruyucu durumunu mDNS TXT kaydıyla duyurma (deneme; ana dalda yok)

Deneme dalı: `d-ekran-koruyucu-txt` (commit `79f315f`; yalnız keşif katmanı ve kayıt satırı, arayüz yok).
Alıcı, ekran koruyucu açılınca/kapanınca yayını TXT `ss=1` ile yeniler (kaydı silip yeniden kaydeder).
Deneme sürümü TV'ye ve tablete kuruldu, ölçümden sonra ana sürüm geri kuruldu (sha1 doğrulandı).

| Ölçüm (tablet gözlemci, Grundig TV) | Sonuç |
| --- | --- |
| Ekran koruyucu başladı → tablette `ss=true` | ~1 sn (TV kaydı: yayın 0,8 sn'de yenilendi); "Kayboldu" olayı yok, liste titremedi |
| Alıcı donmuşken (`isFrozen=true`) uygulama kapatılıp açıldı, taze arama | `ss=true` geldi: duyuruyu sistem servisi sürdürüyor |
| Kumandada Tamam → tablette `ss=false` | ~2 sn (süreç çözüldü, yayın 1 sn'de yenilendi) |
| Ekran koruyucudan başka bir ekrana çıkılırsa (denemede ekran koruyucunun kendi ayar paneli açıldı) | alıcı donmuş kaldı, TXT `ss=true` kaldı: **bayat kalabiliyor** |

**Sonuç: çalışıyor.** Telefon "Yansıt"tan önce "TV ekran koruyucuda: kumandada bir tuşa basın" gösterebilir.

Kapsam (yapılırsa):

- `protocol-spec` `Discovery`: isteğe bağlı TXT `ss` (yalnız `1` iken yayınlanır) + `Receiver.screensaver`; testleri.
  Protokol **v1.1.1** (geriye uyumlu ek: eski gönderici alanı yok sayar, eski alıcı alanı yayınlamaz).
- Alıcı `DiscoveryAdvertiser.setScreensaver` (denemede var, ~20 satır).
- Gönderici: bulunan TV'nin durumunu ana ekrana taşımak ("Hazır TV" başlığı altında uyarı satırı), 1 yeni metin,
  `HomeTarget` testi. Tahmini toplam ~80–100 satır + testler; bağlantı mantığına dokunmaz.
- Risk: bayat `ss=1` (yukarıdaki son satır). Uyarı yanlış olsa da zararsız: kullanıcı yine kumandaya basar; alıcı
  ekranda değilse C mesajı devreye girer. "Yansıt" düğmesi her durumda etkin kalmalı.
- İki uygulama da değişir: tur yinelenir, sürüm kodu artar.

**Öneri: küçük, yapılmaya değer; kapalı testten önce alınabilir.** Onayınızla dalı tamamlayıp ana dala alırım.

## 5. Ekran koruyucudan çıkınca siyah ekran: hâlâ oluyor (durağan içerikte)

Yöntem: TV ekran koruyucudayken tablet bağlanır, kumandada Tamam'a basılır, TV'den +2, +6, +12, +22, +42 sn'de
ekran görüntüsü alınır. Gönderici Tab S10+, alıcı Grundig TV, 0.9.2 (oturum bu sırada kopmadı: tek "Oturum açıldı").

| İçerik | Sonuç |
| --- | --- |
| **Durağan** (tablette Feyluno ekranı, dokunulmuyor) | +2 sn: siyah zemin üzerinde yalnız "… bağlandı" ve "Film modu" bildirimleri; +6, +12, +22, **+42 sn: tamamen siyah** |
| **Kaydırılan** (Ayarlar sürekli kaydırılıyor) | +2 sn'de görüntü var; +6, +12, +22 sn'de de var |

- Sonuç TV'nin ekran görüntüsünden; panelde gözle doğrulanmadı.
- 42 sn'den sonra ne kadar sürdüğü ölçülmedi. 21 Aralık'taki gözlem: telefonda ekran değişince görüntü geliyor.
- Kök neden bu turda araştırılmadı. Bilinen ilgili madde: yüzey yeniden oluşunca alıcı anahtar kare istemeli
  (`docs/yapilacaklar.md`). Gönderici 100 ms sonra önceki kareyi yineliyor (`KEY_REPEAT_PREVIOUS_FRAME_AFTER`),
  yani durağan ekranda da kare akmalı; neden anahtar kare gelmediği incelenmeli.
- **Kullanıcıya etkisi:** TV ekran koruyucudayken bağlanıp kumandaya basan kullanıcı, telefona dokunmadıkça siyah
  ekran görür. Kapalı testten önce düzeltilmesini öneririm; kod değişikliği gerektirir, başlamadım.

## 6. Görseller

`docs/play/gorseller/` (üretici `uret.py`):

| Dosya | Durum |
| --- | --- |
| `telefon-0-yan-yana-taslak.png` | **Yeni ilk görsel taslağı, onayınız için.** "Telefonunuzdaki her şey, TV'de"; TV ve telefon gerçek görüntülerden. Şimdilik eski (22 Aralık) görüntülerle: TV'de dikey telefon, yanlar siyah. Yatay içerikle yeniden çekilecek |
| `telefon-4.png` | Yenilendi: klavyeli ekran yerine TV'deki PIN ekranı (`tv-04-pin`; görüntüdeki PIN geçersiz), başlık aynı. Onay bekliyor |
| `tv-2-bekleme.png` | Yeni: TV bekleme ekranı (QR + üç adım), 0.9.2 alıcıdan. **QR geçersiz:** görüntüden çözülen bağlantı 1 dk sonra denendi, "süresi dolmuş veya kullanılmış" diye reddedildi |
| `telefon-1.png` (Film modu seçiliyken), `tv-1-yansitma.png` (yatay), demo modlu durum çubuğu | **Yapılmadı: telefon gerekiyor** |

Not: TV 16:9, telefon ekranı yatayda ~19,5:9 – 20:9. Yatay telefon TV'de üstte ve altta ince siyah şeritle görünür;
TV'nin tamamen dolması için içerik değil ekran oranı belirleyici. Tablet (16:10) yanlarda ince şerit bırakır.
`tv-1` için en dolu görüntüyü yatay telefonla alıp sonucu göstereceğim.

## 7. Denenmeyenler

- Telefonla hiçbir şey (kurulum reddedildi): PIN, QR'ın kamerayla okutulması, "Durdur", Wi-Fi, gecikme, dinleme.
- Film modunda gecikme (tablette video oynamadı). Dinleme.
- Yeni metinlerin ("Yine de bağlanmayı dene" yardım satırı, öneri listesindeki yeni satır) ekranda görünüşü:
  derlemede var, ekran görüntüsü alınmadı (tablet görüntüleri depoya alınmıyor).
- Devralma, döndürme, ekran kilidi bu turda yinelenmedi (22 Aralık'ta 0.9.1 ile geçti).

## 8. Cihazlarda değiştirilen ve geri alınan ayarlar

- TV `screen_off_timeout`: 600000 → 60000 → **600000** (doğrulandı).
- Tablet "şarjdayken uyanık kal": açıldı → **kapatıldı**.
- Tablet eşleşmesi iki kez silinip yeniden kuruldu (PIN, sonra QR bağlantısı). TV'de A37'nin eşleşmesi duruyor.
- TV'ye ve tablete deneme (D) sürümü kurulup ana sürüm geri kuruldu. Redmi telefona hiçbir şey kurulmadı.
