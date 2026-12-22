# Tam tur (tablet, devralma, Wi-Fi serisi, kilit, ekran koruyucu) ve mağaza görselleri (22 Aralık 2026)

Sürüm: **0.9.1 (versionCode 2)**, yerel release (R8'li, debug anahtarıyla imzalı).
Gönderici sha1 `9034210b07cc…` (A37 ve Tab S10+), alıcı `d862a3c221bf…` (Grundig Google TV).
Ağ: ofis Wi-Fi, 5 GHz (5260 MHz); telefon RSSI −48…−50, tablet −55…−56.
Birim testleri ve release kontrolü: iki projede 0 hata.

**Sonuç: tur temiz değil.** Bir bulgu var (bölüm 6): TV ekran koruyucudayken bir oturum kapanırsa alıcı donuyor
ve telefon uyarısız olarak "TV'ye bağlanılıyor…" ekranında kalıyor. Kod değiştirilmedi; karar proje sahibinde.

## 1. Tablet → TV (Tab S10+ gönderici, Grundig alıcı)

| Test | Sonuç |
|---|---|
| PIN: yanlış PIN | reddedildi, "Kalan deneme: 2" |
| PIN: doğru PIN (altıncı hanede kendiliğinden) | "Eşleşti" |
| Yansıt | 1920×1200, 60 fps, ses açık |
| Mod değişimi (Film ↔ Oyun / sunum) | iki yönde TV kaydında |
| "Durdur" (ön plan, arka plan, bildirim; 5 durum) | 5/5: servis kapandı, TV'ye yeni bağlantı yok |
| Döndürme 10 kez | 10/10, çökme yok, en-boy doğru (benzerlik 0,984–0,986) |
| Ekran kilidi | yansıtma durdu, "Ekran kilitlendiği için Android yansıtmayı durdurdu…" + "Yeniden bağlan"; süreç aynı, çökme yok |

## 2. Devralma (A37 ve tablet, aynı TV)

- Tablet telefonu devraldı: telefonda "Yansıtma durdu / … tarafından devralındı / Yeniden bağlan"; servis kapalı,
  20 sn sonra da kapalı (kendiliğinden dönmedi).
- Telefon "Yeniden bağlan" ile geri aldı: tablet durdu ve durmuş kaldı. Döngü yok.

## 3. QR (proje sahibi okuttu) ve dinleme

- Telefon kaydı: `12:55:06 QR eslesmesi sonucu: Paired (28 ms)`, `12:55:22 Oturum acildi (TLS) … mod=FILM`.
  TV'nin kayıt tamponu o saati artık tutmuyordu; doğrulama yalnız telefon kaydından.
- Dinleme (proje sahibi, A37 → TV): 1 dk kesintisiz, dudak uyumu çok iyi, iki mod iyi, kesinti duyulmadı.
- Karanlık odada parlaklık: turkuaz panel rahatsız etmedi; ton değişikliği yok. **Madde kapandı.**

## 4. Wi-Fi 10 sn kapat-aç serisi (22 koşu)

Yöntem: yansıtma açık, ekranda sürekli kaydırma; Wi-Fi 10 sn kapalı, sonra açık. "Ağ geldi" = cihazda IPv4
adresinin göründüğü an. Süre = o andan "Oturum açıldı" kaydına. Saatler gönderici cihazın saati.
TLS sütunu: kontrol ve medya bağlantısının el sıkışma süreleri.

| Cihaz | Koşu | Ağ geldi | TLS (ms) | Süre (sn) |
|---|---|---|---|---|
| A37 | 1 | 13:29:18.442 | 77 / 65 | 0,30 |
| A37 | 2 | 13:30:03.996 | 43 / 113 | 0,08 |
| A37 | 3 | 13:30:54.308 | 55 / 89 | 0,09 |
| A37 | 4 | 13:31:39.659 | 85 / 37 | 0,00 |
| A37 | 5 | 13:32:27.093 | 56 / 48 | 0,16 |
| A37 | 6 | 13:33:13.503 | 44 / 50 | 0,22 |
| A37 | 7 | 13:34:00.661 | 43 / 55 | 0,08 |
| A37 | 8 | 13:34:49.124 | 74 / 61 | 0,27 |
| A37 | 9 | 13:35:34.609 | 73 / 37 | 0,15 |
| A37 | 10 | 13:36:24.177 | 42 / 53 | 0,12 |
| A37 | 11 | 13:37:10.518 | 59 / 64 | 0,21 |
| A37 | 12 | 13:37:59.764 | 39 / 42 | 0,16 |
| Tab S10+ | 1 | 13:49:05.446 | 41 / 95 | 0,25 |
| Tab S10+ | 2 | 13:49:48.273 | 43 / 47 | 0,20 |
| Tab S10+ | 3 | 13:50:31.759 | 66 / 92 | 0,28 |
| Tab S10+ | 4 | 13:51:15.243 | 38 / 45 | 0,18 |
| Tab S10+ | 5 | 13:51:58.858 | 38 / 73 | 0,16 |
| Tab S10+ | 6 | 13:52:42.458 | 61 / 48 | 0,26 |
| Tab S10+ | 7 | 13:53:26.028 | 39 / 69 | 0,14 |
| Tab S10+ | 8 | 13:54:09.803 | 60 / 38 | 0,28 |
| Tab S10+ | 9 | 13:54:53.604 | 41 / 95 | 0,25 |
| Tab S10+ | 10 | 13:55:37.118 | 39 / 37 | 0,17 |

- **Aşım (> 5 sn): 0/22.** En uzun 0,30 sn; TLS 37–113 ms; bağlantı hatası kaydı yok.
- Dünkü 6,7 sn'lik tek koşu (6 koşuda 1) yinelenmedi. O koşuda TLS el sıkışması 1,2 sn sürmüştü; bugünkü seride
  en yükseği 113 ms. Dünle birlikte 28 koşuda 1 aşım. Neden o an ağın yavaş olmasıyla uyumlu; kanıtlanmış değil.
- Süre "ağ geldi" anından ölçüldüğü için 0,00 sn, oturumun IPv4 kaydıyla aynı milisaniyede açıldığını gösterir
  (uygulama ağı sistem geri çağrısından öğrenir; betik adresi 50 ms aralıkla yoklar).
- Tablet serisinin ilk denemesi başlamadı: betik uygulamayı açar açmaz düğmeye baktı, düğme henüz "TV aranıyor"du.
  Birkaç saniye sonra "Yansıt" oldu; seri yeniden başlatıldı. Uygulama hatası değil, betik zamanlaması.

## 5. Ses izni oturum sırasında verilirse

A37'de ses izni reddedilmişken yansıtma başlatıldı, "Ayarları aç" ile izin verildi, uygulamaya dönüldü: 25 sn
sonra da "Ses: kapalı…" (süreç aynı). **Ses aynı oturumda başlamıyor.** Uyarı metni değişti:

> Ses: kapalı. Ses izni verilmedi; yalnızca görüntü gidiyor. İzni telefonun uygulama ayarlarından verin, sonra
> yansıtmayı durdurup yeniden başlatın.

Yeni metin derlemede var; cihaz ekranında ayrıca görülmedi.

## 6. BULGU: ekran koruyucuda alıcı donuyor, telefon uyarısız bekliyor

**Ne oldu:** tablet serisi bittikten sonra telefon "Yansıt"a basınca "BAĞLANTI BEKLENİYOR / TV'ye bağlanılıyor…"
ekranında kaldı (4 dakika). Kumandada tuşa basılır basılmaz bağlandı; bekleyen TLS el sıkışmaları 112 sn ve
241 sn sürmüş olarak kaydedildi.

**Kök neden (doğrulandı):** TV ekran koruyucuya geçince alıcının ekranı görünmez oluyor. O sırada bir oturum
kapanırsa süreç "önbellekte" sayılıyor ve Android onu **donduruyor** (`dumpsys activity processes`:
`cached=true`, `isFrozen=true`). Donmuş süreçte:

- dinleme kapısı (47801) açık kalıyor, TCP bağlantısı kuruluyor ama kabul eden yok (`ss`: bekleyen 2 bağlantı);
- mDNS yayını sistemde sürüyor: telefon TV'yi "Hazır TV · aynı Wi-Fi ağında" gösteriyor;
- alıcı `hello_ack` gönderemediği için telefon "TV ekran koruyucuda" bilgisini alamıyor;
- göndericide TLS el sıkışmasının zaman aşımı yok (`StreamClient.TlsConnector`: `soTimeout` el sıkışmadan sonra
  ayarlanıyor), bu yüzden deneme hata vermeden süresiz bekliyor.

**Ölçümler (TV ekran koruyucu süresi geçici olarak 1 dk yapıldı, sonra 10 dk'ya geri alındı):**

| Durum | Sonuç |
|---|---|
| Ekran koruyucu başladıktan 36 sn sonra bağlanma (süreç donmamış) | bağlandı; telefonda "TV ekran koruyucuda: kumandada Tamam (OK) tuşuna basın." (`tel-31`) |
| Yansıtma sürerken ekran koruyucuda 20 sn | donma yok |
| Ekran koruyucudayken "Durdur" | 36 sn içinde `isFrozen=true` |
| Donmuşken "Yansıt" | 30 sn sonra hâlâ "TV'ye bağlanılıyor…", ekran koruyucu uyarısı yok (`tel-32`) |
| Kumandada tuş | 5 sn içinde süreç çözüldü, telefon bağlandı |
| Hiç oturum açılmadan ekran koruyucuda bekleme | 167 sn'de donmadı (daha uzun süre ölçülmedi) |

**Kullanıcıya etkisi:** yansıtmayı durdurup TV'yi ekran koruyucuda bırakan ve sonra yeniden yansıtmak isteyen
kullanıcı "TV'ye bağlanılıyor…" ekranında kalır; ekrandaki üç öneri (TV açık mı, aynı Wi-Fi mı, TV'nin Wi-Fi'ını
kapatıp açın) çözümü, yani kumandada bir tuşa basmayı söylemiyor. 19 Aralık'ta yapılan ekran koruyucu uyarısı
yalnız süreç donmamışken çalışıyor. Hiç oturum açılmamış TV'nin daha uzun sürede donup donmadığı bilinmiyor.

**Seçenekler (hiçbiri uygulanmadı; bağlantı mantığına dokunuyor, onay gerekir):**

- A. Yalnız metin: "TV'ye bağlanılıyor…" önerilerine "TV ekran koruyucudaysa kumandada bir tuşa basın" satırı.
  Bağlantı mantığı değişmez; sorun sürer ama kullanıcı çözümü görür.
- B. Alıcı, sunucu açıkken sürecin dondurulmasını önler (ör. ekran koruyucuda da çalışan bir ön plan servisi).
  Kök nedeni giderir; Play'de alıcı için ön plan servisi beyanı gerektirir, kapsam ve inceleme etkisi var.
- C. Göndericide TLS el sıkışmasına zaman aşımı (5 sn) ve art arda zaman aşımında "TV yanıt vermiyor; ekran
  koruyucudaysa kumandada bir tuşa basın" mesajı. Küçük bir bağlantı kodu değişikliği; donmayı gidermez,
  süresiz beklemeyi ve belirsizliği giderir.

Öneri: kapalı testten önce A + C; B, FAZ 5'in devamında ayrı değerlendirilsin.

`docs/yapilacaklar.md`'deki "ekran koruyucudan çıkınca siyah ekran" maddesi ayrı bir konu; bu turda bakılmadı.

## 7. Ekran kilidi

- Tablet (kilit: kaydırma): bölüm 1'deki gibi geçti.
- A37: telefonda ekran kilidi **"Yok"** olarak ayarlı (`locksettings get-disabled` = true). Ekran kapanınca
  yansıtma sürdü (servis açık); Android kilit olmadığı için durdurmuyor. Kilitle durma A37'de bu yüzden denenemedi.
  Kilitsiz telefonda ekran kapalıyken yansıtmanın sürmesi beklenen Android davranışı; TV'de o sırada ne
  göründüğüne bakılmadı.

## 8. Mağaza görselleri ve belgeler (hiçbiri yüklenmedi)

`docs/play/gorseller/` (üretici `uret.py`, başsız Edge ile HTML'den):

| Dosya | Boyut | Not |
|---|---|---|
| `one-cikan-gorsel-telefon.png`, `one-cikan-gorsel-tv.png` | 1024×500 | çizim |
| `tv-banner-1280x720.png` | 1280×720 | çizim |
| `telefon-1.png` … `telefon-4.png` | 1080×1920 | gerçek A37 görüntüleri (ana ekran, yansıtılıyor, ilk açılış, PIN), lacivert çerçeve ve üst yazıyla; ham 1080×2340 Play'in 2:1 sınırını aşıyor |
| `tv-1-yansitma.png` | 1920×1080 | gerçek TV'den, A37 yansıtılırken; PIN ve QR yok. Telefon dikey olduğu için yanlar siyah |

- Ön plan servisi videosunun çekim senaryosu yeni arayüze göre yeniden yazıldı:
  `docs/play/on-plan-servisi-ve-izinler.md`.
- Onaylı mağaza ve testçi metinlerinde eski arayüzün "Bağlan" sözcüğü "Yansıt" yapıldı
  (`magaza-sayfasi.md`, `testci-notu.md`, `on-plan-servisi-ve-izinler.md`). **Onaylı metne dokunuldu; onay gerekir.**
- Yeni ekran görüntüleri: `docs/ekranlar/yeni/tel-31-tv-ekran-koruyucuda.png`, `tel-32-tv-donmus-baglaniliyor.png`.
  Devralma ekranı başka birinin cihaz adını gösterdiği için depoya alınmadı.

## 9. Denenmeyenler

- 0.9.1 ile A37 → TV gecikme ölçümü yinelenmedi (dünkü ölçüm `9490a550…`/`e36df816…` ile; aradaki fark bir
  uyarı metni ve sürüm numarası).
- 0.9.1 ile dinleme yinelenmedi (proje sahibinin dinlemesi önceki derlemeyle).
- Ekran koruyucudan çıkınca siyah ekran; hiç oturum açılmamış TV'nin uzun sürede donması.
- A37'de kilitle durma (kilit kapalı).
- İmzalı Play paketleri 0.9.1 için üretilmedi (proje sahibi `playBundle`).

## 10. Cihazlarda değiştirilen ve geri alınan ayarlar

- TV `screen_off_timeout`: 600000 → 60000 → **600000** (geri alındı, doğrulandı).
- Telefon ve tablet "şarjdayken uyanık kal": açıldı → **kapatıldı** (0).
- A37: ses (mikrofon) izni test için verildi, verilmiş kaldı. Tablet eşleşmesi silinip PIN ile yeniden kuruldu.
- Üç cihazda yansıtma kapalı; kurulu sürümler yukarıdaki sha1'lerle doğrulandı.
