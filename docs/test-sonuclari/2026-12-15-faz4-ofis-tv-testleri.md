# FAZ 4 — Ofiste Grundig TV ile kapı testleri (15 Aralık 2026)

Durum: **kapı testlerinin hepsi düzeltmeli (yayınlanacak) alıcıyla yinelendi ve geçti** (aşağıda "İkinci tur"). Proje sahibi
QR'ı kamerayla okudu ve iki modda dinledi: "tatmin edici" (15 Aralık 2026). **Kapı kapatılmadı; karar proje sahibinde.**
Aşağıdaki ilk tablo düzeltmeden önceki alıcıyla yapılan ilk turdur.

- Alıcı: Grundig Google TV UHD+ (Android 14), tv-receiver **R8'li release**.
- Gönderici: Galaxy A37 (SM-A376B, Android 17) ve Galaxy Tab S10+ (SM-X820, **Android 17**; güncellenmiş), android-sender R8'li release.
- Ağ: ofis modemi, üç cihaz aynı 5 GHz erişim noktasında (5260 MHz). TV ↔ telefon ping ort. 2,9–6,1 ms.
- İçerik: Ayarlar ana sayfası sürekli kaydırıldı (gönderici ~7,3–7,8 Mbit/sn yolladı).
- Gecikmeler TV'nin kendi ölçümüdür, **panel gecikmesi hariç**.

## Sonuçlar

| Kapı maddesi | Test | Sonuç |
|---|---|---|
| PIN | A37 ve tablet: yanlış PIN ("Kalan deneme: 2", iki ekranda), sonra doğru PIN | **geçti**, ikisi de eşleşti |
| Gecikme | A37 → TV, Oyun / sunum, 130 sn, ~6.500 kare | **geçti**: medyan 49–59 ms, p95 63–67 ms (26 pencerenin hepsi), en yavaş kare 94 ms. Ölçüt: medyan ≤ ~72, p95 ≤ 100 |
| Yeniden bağlanma: Wi-Fi 10 sn kapalı | A37 → TV, 3 koşu | **3/3**: IPv4 sonrası 0,14 / 0,15 / 0,06 sn. Yeniden eşleşme yok. Ölçüt ≤ 5 sn |
| Yeniden bağlanma: TV uygulaması kapatılıp açıldı | A37 → TV, 3 koşu | **3/3**: 1,35 / 0,94 / 1,02 sn. Yeniden eşleşme yok |
| Ekran döndürme | A37 → TV, 10 çevirme | **10/10**: benzerlik yatay 0,970, dikey 0,947 (sınır 0,90) |
| Ekran döndürme | Tablet → TV, 10 çevirme | **10/10**: benzerlik yatay 0,965, dikey 0,956 |
| Durma: "Durdur" | Uygulama önde düğmeden; Ayarlar öndeyken bildirimden; ana ekrandayken bildirimden | **3/3**: servis ve sistem yakalama kaydı kapandı, TV "kullanici durdurdu" aldı, 15 sn'de yeni bağlantı yok |
| Durma: ekran kilidi | Yansıtırken ekran kapatıldı | **geçti**: "Ekran kilitlendiği için Android yansıtmayı durdurdu…" + "Yeniden bağlan" (çalıştı) |
| Tek gönderici | Telefon ↔ tablet devralma, iki yön | **geçti**: "Yansıtma [ad] tarafından devralındı" + "Yeniden bağlan"; yakalama kapandı; 20 sn'de kendiliğinden dönüş yok |
| Tablet | Tablet → TV: "Unut" → PIN ile eşleşme → yansıtma → ses akışı | **geçti**: Film, A/V farkı 12–20 ms |
| Film gecikmesi (ofis listesi) | A37 → TV, Film, 10 dk, ~31.000 kare | **tırmanma yok**: medyan 210 ms; iki ağ takılmasında ~300–356 ms'ye çıkıp 1–2 dk'da geri indi. A/V farkı 9–16 ms, 10 dk'da 6 ses kesintisi |

Hiçbir cihazda çökme kaydı yok. İlk turda ses yalnız ölçümle doğrulandı; dinleme için "İkinci tur"a bakın.

### Geçersiz sayılan ilk koşular
İlk gecikme, Wi-Fi (3/3) ve TV'yi yeniden açma (2/2) koşularında telefonda "Geliştirici seçenekleri" sayfası açıktı. Android bu
sayfayı ekran paylaşımında **siyah** gösteriyor, yani TV'ye neredeyse boş görüntü gitti. Bu koşular sayılmadı; tablodaki sonuçlar
gerçek içerikle yinelenen koşulardır.

## Bulunan hata: devralmadan sonra TV bekleme ekranına düşüyor ve TDLS temizliği atlanıyor — GİDERİLDİ

**Belirti.** Tablet → telefon devralmasıyla başlayan 10 dk'lık oturumun sonunda telefonda Wi-Fi kapatılıp açıldı. Telefon TV'ye
**10 dakikadan uzun** ulaşamadı ("No route to host", iki yönde ping yok, ikisi de 5 GHz). TV'nin Wi-Fi'si kapatılıp açılınca
hemen düzeldi. TV logunda `TdlsCleaner` satırı yoktu. Ayrıca devralmadan ~7 sn sonra alınan TV görüntüsünde, akış sürerken
"Yansıtma bekleniyor / Son bağlantı: Socket closed" ekranı (QR ile) vardı.

**Neden.** `StreamServer`'da eski göndericinin "ayrıldı" bildirimi ile yeni göndericinin "bağlandı" bildirimi ayrı iş
parçacıklarında, sırasız çalışıyordu. TV'de "ayrıldı" işlemi yavaş (kod çözücü kapatma ~300 ms); yeni cihaz bu sırada
bağlanınca eski işlem bitişte yeni oturumun kaydını siliyordu. O oturum bitince adres bilinmediği için TDLS temizliği yapılmıyordu.
Adım 7'de not edilen "el değiştirirken ~1 sn bekleme ekranı" bu hatanın hafif görünüşüydü.

**Düzeltme.** `tv-receiver/.../stream/StreamServer.kt`: iki bildirim tek kilitle (`mediaEvents`) sıraya sokuldu. Yeni birim testi
(`StreamServerTest`: "devralmada eski oturumun ayrilmasi yeni oturumun baglanmasindan once biter") düzeltmeden önce başarısız,
sonra başarılı. tv-receiver 56/56; `assembleRelease` ve release kontrolü geçti. Yeni kütüphane yok.

**Cihazda doğrulama (düzeltmeli alıcı).**
- Devralma iki yönde: TV her seferinde yeni cihazın oturumunu gösterdi, ayrılan cihaz için "TDLS bozma isteği: kabul=true".
- Aynı senaryo (devralmayla başlayan oturum, Film, 7 dk, Wi-Fi 10 sn kapalı): TDLS temizliği yapıldı, **0,13 sn**'de bağlandı.

Yukarıdaki tablodaki koşular düzeltmeden **önceki** alıcıyla yapıldı; hepsi düzeltmeli alıcıyla yinelendi ("İkinci tur").

## TDLS hakkında öğrenilenler
- Grundig TV de TDLS kullanıyor: yoğun trafikte gönderici için `TDLS: Creating peer entry` logluyor.
- Adım 7'deki ofis sonucu (telefon 0/6) bununla açıklanıyor; "ofis modemi" yargısı yanlıştı. `TdlsCleaner`'lı alıcıyla ofis modeminde
  devralma içermeyen oturumlarda 3/3; devralma hatası giderildikten sonra devralmalı oturumda 1/1. İkinci telefonun
  hotspot'unda test gerekmedi.

## Test sırasında görülenler
- **Tablet kendiliğinden 2,4 GHz'e geçti** ve TV'ye ulaşamadı (modemin bilinen 2,4 ↔ 5 GHz sorunu). Uygulama 15 sn sonra bant
  ipucunu içeren doğru mesajı gösterdi; tablet 5 GHz'e dönünce kendiliğinden bağlandı.
- **"Geliştirici seçenekleri" ekran paylaşımında siyah.** Uygulamadaki "bazı ekranlar siyah görünür" açıklamasıyla uyumlu.
- **Tablet betik dokunmalarını kabul etmedi** ("Input event injection failed"; uygulamadan bağımsız). Tablet yeniden başlatılınca
  düzeldi.
- Bildirimden durdurmada TV bir kez "Gonderici ayrildi: Protokol hatası: Baglanti cerceve ortasinda kesildi" logladı. Oturum
  doğru kapandı ("kullanici durdurdu"); yalnız TV'nin "Son bağlantı" satırındaki metin yanıltıcı (FAZ 5).
- Oyun / sunum modunda ~6 dk'da 4 ses kesintisi sayıldı (dinleme testinde bakılacak).

## İkinci tur: düzeltmeli alıcıyla bütün kapı testleri (15 Aralık 2026, 17:30–18:40)

Proje sahibinin talimatı: kapı yayınlanacak sürümle geçilmeli. Bu turdaki her test şu derlemelerle yapıldı:

- Alıcı: tv-receiver R8'li release, commit `4bfbe56` (devralma düzeltmesi dahil), APK sha1 `c3968ca2…` (TV'de kurulu dosyayla aynı).
- Gönderici: android-sender R8'li release, APK sha1 `52b62210…` (telefonda ve tablette aynı).
- İki APK da şimdilik yerel debug anahtarıyla imzalı (Play imzası ayrı karar).
- Cihazlar, ağ ve içerik ilk turla aynı (5 GHz 5260 MHz; Ayarlar ana sayfası kaydırıldı; ~7,4–7,7 Mbit/sn).

| Kapı maddesi | Test | Cihazlar | Sonuç |
|---|---|---|---|
| PIN | 2 yanlış ("Kalan deneme: 2", "1", iki ekranda) → 3. yanlışta "3 kez yanlış girildi. TV'de yeni bir PIN gösteriliyor", TV'de PIN değişti → eski PIN reddedildi → yeni PIN "Eşleşti" | A37 → TV | **geçti** |
| PIN: kamera izni reddedilmiş | "QR tara" → izin reddedildi → "Kamera izni verilmedi… QR olmadan da eşleşebilirsiniz" → PIN ile eşleşme → yansıtma | A37 → TV | **geçti** |
| QR: izin zamanı | Uygulama verisi silinip açıldı: kamera izni istenmedi (`granted=false`, kullanıcı bayrağı yok); izin yalnız "QR tara"da soruldu | A37 | **geçti** |
| QR: eşleşme | TV'nin tanımadığı cihaz, QR bağlantısıyla ("QR ile eslesti") | Tablet → TV | **geçti**. Kamerayla okuma: proje sahibi yaptı, onayladı |
| QR: kullanılmış | Aynı QR, TV'nin tanımadığı ikinci cihazdan | A37 → TV | **reddedildi**: "QR kodunun süresi dolmuş veya kullanılmış…" |
| QR: süresi dolmuş | Hiç kullanılmamış, 335 sn'lik QR | A37 → TV | **reddedildi** |
| Yetki: eşleşmemiş cihaz | TV'nin tanımadığı telefon (uygulama verisi silinmiş, yeni kimlik) kullanılmış ve süresi dolmuş QR ile denedi; TV'de oturum açılmadı | A37 → TV | **reddedildi** (iki denemede de) |
| Yetki: TV'de eşleşme silindi | Telefonun kaydı TV'deki dosyadan çıkarıldı → "Bağlan" | A37 → TV | **reddedildi**: TV "Eslesmemis gonderici reddedildi", telefon "Oturma Odası bu telefonu artık tanımıyor; eşleşme TV'den silinmiş. Yeniden eşleşin." Yakalama başlamadı. PIN ile yeniden eşleşince yansıtma çalıştı |
| Yerel kayıt | Üç cihazın uygulama verisi dosya dosya incelendi (aşağıda) | A37, tablet, TV | **geçti**: PIN, QR anahtarı, özel anahtar yok; geçmiş 50 |
| Gecikme | Oyun / sunum, 130 sn, 6.670 kare | A37 → TV | **geçti**: medyan 51,7–59,2 ms, p95 61,7–70 ms, en yavaş kare 85 ms (ölçüt: medyan ≤ ~72, p95 ≤ 100). Panel hariç |
| Yeniden bağlanma: Wi-Fi 10 sn kapalı | 3 koşu + Film oturumunun sonunda 1 koşu | A37 → TV | **4/4**: IPv4 sonrası 0,29 / 0,13 / < 0,1 / < 0,1 sn. Yeniden eşleşme yok |
| Yeniden bağlanma: TV uygulaması yeniden açıldı | 3 koşu | A37 → TV | **3/3**: 0,94 / 1,11 / 1,09 sn. Yeniden eşleşme yok |
| Ekran döndürme | 10 çevirme | A37 → TV | **10/10** (benzerlik 0,970 / 0,947) |
| Ekran döndürme | 10 çevirme | Tablet → TV | **10/10** (0,964 / 0,956) |
| Durma: "Durdur" | 5 durum (aşağıda ayrı tablo) | A37 → TV | **5/5** |
| Durma: ekran kilidi | Yansıtırken ekran kapatıldı | A37 → TV | **geçti**: "Ekran kilitlendiği için Android yansıtmayı durdurdu…" + "Yeniden bağlan" (çalıştı); 15 sn'de kendiliğinden bağlantı yok |
| Tek gönderici | Devralma iki yönde | A37 ↔ tablet → TV | **geçti**: "Yansıtma [ad] tarafından devralındı" + "Yeniden bağlan"; yakalama kapandı; 20 sn'de dönüş yok; TV'de "ayrıldı" → "bağlandı" sırası doğru |
| Tablet | QR ile eşleşme → Film → ses akışı (70 sn) | Tablet → TV | **geçti**: medyan 199–213 ms, A/V farkı 7,8 ms, ses kesintisi 0 |
| Film 10 dk (ofis listesi) | Film, 10 dk, ~33.500 kare | A37 → TV | **tırmanma yok**: medyan 206–213 ms. İki ağ takılmasında 452 ve 338 ms'ye çıktı, ~1 dk'da geri indi. A/V farkı 10–23 ms, toplam 5 ses kesintisi (takılma anlarında) |
| Ses | Ölçümle: iki modda ses akışı var. Kulakla: proje sahibi iki modda, düzeltmeli alıcı kurulduktan (16:20) sonra dinledi | A37 → TV | **proje sahibi onayladı** ("tatmin edici") |

Hiçbir cihazda çökme kaydı yok.

### Güvenlik: release kontrolü düzeltmeli derlemeyle (16 Aralık 2026)

| Deneme | Sonuç |
|---|---|
| Alıcının release kaynağına (`src/release`) bilerek şifresiz debug sınıfı `DebugTcpServerSockets` kopyalandı ve release `Transport`'tan çağrıldı (R8 silmesin diye) | **derleme reddedildi**: `checkReleaseApk FAILED`, "mapping.txt: com.ekranyansitma.receiver.stream.DebugTcpServerSockets" |
| Deneme geri alındı (`git status` temiz), `assembleRelease check` | **geçti**; yeni APK'nın sha1'i TV'de test edilen APK ile aynı (`c3968ca2…`): kapı testleri bayt bayt bu dosyayla yapıldı |

Sınıf debug klasörü dışına taşındığında da ad parçası kuralı (`DebugTcp`) yakaladı. Göndericide aynı deneme adım 10'da yapıldı
(gönderici kodu o günden beri değişmedi).

### "Durdur": üç durum ayrı ayrı (A37 → TV, düzeltmeli alıcı)

Her koşuda bakılanlar: yakalama servisi kaydı, sistemin ekran yakalama kaydı, TV logu, sonraki 15 sn'de TV'ye yeni bağlantı,
göndericide yeniden deneme, çökme kaydı.

| Durum | Nasıl durduruldu | Servis / yakalama | TV | Yeni bağlantı, deneme |
|---|---|---|---|---|
| **Uygulama ön planda** | Ekrandaki "Durdur" | 1/1 → 0/0 | "kullanici durdurdu" | 0, 0 |
| **Uygulama ön planda** | Bildirimdeki "Durdur" | 1/1 → 0/0 | "kullanici durdurdu" | 0, 0 |
| **Uygulama arka planda** (Ayarlar önde) | Bildirimdeki "Durdur" | 1/1 → 0/0 | "kullanici durdurdu" | 0, 0 |
| **Uygulama arka planda** (ana ekran) | Bildirimdeki "Durdur" | 1/1 → 0/0 | "kullanici durdurdu" | 0, 0 |
| **Arka plandan dönüş** (20 sn ana ekranda, sonra uygulama) | Ekrandaki "Durdur" | 1/1 → 0/0 | "kullanici durdurdu" | 0, 0 |

Uygulama arka plandayken yansıtmayı durdurmanın tek yolu bildirimdir (ekrandaki düğme görünmez); "arka plan" ve "bildirim"
durumları bu yüzden aynı koşularda sınandı. Her koşudan sonra uygulama "Bağlan" ekranına döndü.

### Yerel kayıt incelemesi

R8'li release hata ayıklanabilir olmadığı için uygulama verisi dışarıdan okunamaz. Dosyaları okumak için **yalnız araç olarak**
aynı kodun hata ayıklanabilir derlemesi geçici olarak üzerine kuruldu (veriyi release yazdı), dosyalar kopyalandı, sonra gerçek
release geri kuruldu ve sha1'i doğrulandı. Depoda değişiklik yok.

| Cihaz | Dosyalar | Bulgular |
|---|---|---|
| TV (alıcı) | `files/datastore/eslesmeler.json` (8 KB), `shared_prefs/discovery.xml` (alıcı kimliği), profil dosyaları, derleme önbelleği | Alanlar: cihazlar `fingerprint, name, pairedAtMs`; geçmiş `atMs, fingerprint, name`. 7 cihaz, **geçmiş tam 50** (ilk kayıtlar silinmiş: en eski 12.12 17:14). |
| A37 (gönderici) | `eslesmeler.json`, `shared_prefs/sender.xml` (mod, son TV adı/kimliği/adresi + TV parmak izi), profil dosyaları | Veri silinmeden önce **geçmiş tam 50** (12.12–15.12); test sonunda 1 cihaz, 17 kayıt. |
| Tablet (gönderici) | aynı | 1 cihaz, 2 kayıt. |

Üç cihazın bütün dosyalarında arananlar: bugün TV'de gösterilen 3 PIN, bugünkü 3 QR'ın anahtarı (ham ve çözülmüş), özel anahtar
işaretleri (`PRIVATE`, `BEGIN`, `privateKey`, `secret`, `"pin"`, `"key"`, `"k"`). **Hiçbiri veri dosyalarında yok.** Parmak
izleri dışında 6 haneli sayı yok. (Telefonun derleme önbelleğinde — `base.art`, uygulama kodunun derlenmiş görüntüsü — `"k"`
metni geçiyor: QR alan adı, anahtar değeri değil.) Parmak izi gizli değildir (sertifikanın özeti).

### Bu turda bulunan: TV'nin tanıdığı cihaz QR yolunda QR denetimine girmiyordu — 16 Aralık'ta GİDERİLDİ

TV'nin zaten eşleşmiş olduğu bir cihaz herhangi bir QR bağlantısını (kullanılmış olsa bile) açınca telefonda "Eşleşti"
görünüyor; TV QR'ı ne denetliyor ne de tüketiyor. Neden: QR yolu `hello.pairing` göndermiyor (PIN yolu gönderiyor), TV cihazı
tanıdığı için doğrudan kabul ediyor. **Yetki açığı değil** (cihaz zaten eşleşmiş; tanınmayan cihaz kullanılmış ve süresi dolmuş
QR ile reddedildi), ama PIN yoluyla tutarsız. Protokol v1.0.9 ile giderildi: docs/test-sonuclari/2026-12-16-faz4-qr-tanidik-cihaz.md (kapı tablosu da orada).

### Yöntem notları
- "TV'de eşleşme silindi" testi: TV'de silme arayüzü yok (FAZ 5). Kayıt, yukarıdaki araç derlemesiyle TV'deki dosyadan
  çıkarıldı; **ret kararını gerçek release alıcı verdi** (sha1 doğrulandı).
- "Kullanılmış QR" ilk denemede TV'nin tanıdığı cihazlarla yapıldı ve geçersiz sayıldı (yukarıdaki bulgu). İki göndericinin
  uygulama verisi silinerek yinelendi.
- Wi-Fi koşularının ikisinde süre "< 0,1 sn" yazıldı: oturum, IPv4'ü yoklayan betikten önce açıldı.
- Test için telefon ve tablet göndericinin uygulama verisi silindi: eski eşleşmeler (evdeki tablet alıcı dahil) ve cihaz adı
  ayarı gitti; ikisi de TV ile yeniden eşleşti. Evde tablet alıcıyla yeniden eşleşmek gerekir.

## Yapılmayanlar
- "Durdur" ve ekran kilidi tablet göndericiyle TV'de denenmedi (telefonla denendi).
- 3 yanlış PIN, kamera izni reddi, kullanılmış/süresi dolmuş QR tablet göndericiyle yinelenmedi (telefonla yapıldı).
- TV'deki "[ad] bağlandı" yazısı bu turda ekrandan okunmadı (logdan doğrulandı; düzeltmeden hemen sonra ekrandan görülmüştü).