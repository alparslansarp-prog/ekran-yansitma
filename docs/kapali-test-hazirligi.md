# Kapalı test hazırlığı

Proje sahibinin 16 Aralık 2026'da onayladığı kontrol listesi ve kararlar. Bir madde bitince durumu ve test belgesi yazılır.

**Kural:** uygulama kimliği kararı verilene kadar Play'e hiçbir yükleme yapılmaz.

**Kural:** kapalı test paketi, telefonla gecikme, kulakla dinleme, PIN ve "Durdur" turundan geçmeden yüklenmez
(FAZ 4 kapanış şartı).

## Verilen kararlar (16 Aralık 2026)

| # | Karar |
|---|---|
| 2a | Play App Signing: **evet**. |
| 3b | Uygulamalar **ücretsiz** (premium ileride uygulama içi satın almayla). |
| 3c | **İki ayrı uygulama**: gönderici ve alıcı ayrı kimlik, ayrı mağaza sayfası. |
| 3d | 12 testçi / 14 gün şartı **uygulama başına** (proje sahibi doğruladı). |
| 4c | Ön plan servisi (mediaProjection) beyanında **video zorunlu**, uygulama içindeki adımları göstermeli (proje sahibi doğruladı). |
| 5b | PIN'de artan bekleme **kapalı testten önce** yapılır. |
| 6c | Gönderici kapalı testi FAZ 5 ile **paralel** başlar. Alıcı, FAZ 5'teki TV kalite listesinin zorunlu maddeleri bitince TV kanalına gönderilir. |

Bekleyenler:
- **1a:** uygulama kimliği `com.feyluno.sender` / `com.feyluno.receiver` **onaylandı ve uygulandı** (19 Aralık).
- **1b:** marka adı **Feyluno** (19 Aralık 2026; "fobe" adayı bırakıldı). Simge onaylandı.
- **3a:** Play geliştirici hesabı açıldı ve doğrulandı (proje sahibi, 17 Aralık 2026).
- **4a:** alan adı **alındı** (feyluno.com, feyluno.com.tr). Gizlilik sayfası henüz yazılıp yayınlanmadı.

## Liste

| # | Madde | Karar veren | Geri dönülebilir mi | Durum |
|---|---|---|---|---|
| 1a | Uygulama kimliği (`com.feyluno.sender` / `.receiver`) | Proje sahibi | **Hayır**, ilk yüklemeden sonra | bekliyor |
| 1b | Mağaza adı, cihazda görünen ad, simge | Proje sahibi | Evet | bekliyor |
| 1c | Sürüm numaraları (0.9.0, versionCode 1) | Claude | Evet | **tamam** (2026-12-16-kapali-test-imza-ve-aab.md) |
| 2a | Play App Signing | Proje sahibi | Açılınca kapatılamaz | **evet** |
| 2b | Yükleme anahtarı: proje sahibi `keytool` ile kendisi oluşturur | Proje sahibi | Evet | anahtar oluşturuldu (17 Aralık; yedeği bilgisayar dışında); imzalı paket henüz üretilmedi |
| 2c | Anahtarın yeri: depo ve OneDrive dışında; şifre parola yöneticisinde; yedek | Proje sahibi | Evet | **tamam** (19 Aralık: şifre parola yöneticisinde, yedek bilgisayar dışında) |
| 2d | Yükleme anahtarı kaybolursa Play destekten sıfırlama | bilgi | — | — |
| 2e | Release imzası ortam değişkeninden; debug anahtarıyla Play paketi üretilemez (`playBundle`) | Claude | Evet | **tamam** (aynı belge) |
| 2f | Release kontrolü .aab'yi de tarar | Claude | Evet | **tamam** (aynı belge) |
| 2g | `mapping.txt` her yüklemede saklanır | Claude | Evet | yükleme zamanı |
| 3a | Bireysel Play geliştirici hesabı | Proje sahibi | Hesap türü değişmez | açıldı ve doğrulandı (17 Aralık) |
| 3b | Ücretsiz uygulama kaydı | Proje sahibi | Ücretsiz → ücretli: **hayır** | **ücretsiz** |
| 3c | İki ayrı uygulama | Proje sahibi | Kayıttan sonra zor | **ayrı** |
| 3e | Mağaza sayfası | Taslak Claude, onay proje sahibi | Evet | **taslak yazıldı**, onay bekliyor (docs/play/magaza-sayfasi.md) |
| 3f | İçerik derecelendirme, hedef kitle, reklam beyanı | Taslak Claude | Evet | **taslak yazıldı** (docs/play/icerik-ve-hedef-kitle.md) |
| 3g | İncelemeci erişimi (TV gerektiği açıklaması + video) | Taslak Claude, video proje sahibi | Evet | **taslak yazıldı** (docs/play/on-plan-servisi-ve-izinler.md) |
| 3h | **Android TV kalite incelemesi** (aşağıda) | — | Evet (düzeltip yeniden gönderilir) | FAZ 5 |
| 4a | Gizlilik politikası URL'si: https://feyluno.com/gizlilik (**uygulama içinde de bağlantı/metin gerekir**) | Proje sahibi (barındırma), taslak Claude | Evet | alan adı alındı; sayfa bekliyor |
| 4b | Veri güvenliği formu | Taslak Claude | Evet | **taslak yazıldı**; bir yorum Play Console'da doğrulanacak (docs/play/veri-guvenligi.md) |
| 4c | Ön plan servisi beyanı + video | Taslak Claude, kayıt proje sahibi | Evet | **metin ve video senaryosu yazıldı**; video çekilmedi (docs/play/on-plan-servisi-ve-izinler.md) |
| 4d | Ses kaydı ve kamera izni gerekçeleri | Claude | Evet | **taslak yazıldı** (aynı belge); ses izni öncesi açıklama **eklendi** (test-sonuclari/2026-12-16-yedekleme-ve-ses-aciklamasi.md) |
| 5a | QR için https App Link (aşağıda) | Claude + proje sahibi | — | kapalı testten sonra, üretimden önce |
| 5b | PIN'de artan bekleme | — | — | **yapıldı** (16 Aralık 2026, tablet → TV'de denendi; telefonla denenecek; docs/test-sonuclari/2026-12-16-pin-artan-bekleme.md) |
| 6a | 12+ testçi, Google Grubu; 14 gün kesintisiz | Proje sahibi | Evet | grup **oluşturuldu** (19 Aralık): feyluno-testileri@googlegroups.com; testçiler ekleniyor, hedef 15–20 |
| 6d | Testçi notu ve geri bildirim kanalı | Taslak Claude | Evet | not grup davetinden sonraki adımlara göre güncellendi; katılım bağlantıları kanal açılınca (docs/play/testci-notu.md) |
| 7 | Dahili test kanalından inen paketle telefon duman testi (gecikme, dinleme, PIN, "Durdur", QR) | Claude + proje sahibi | — | yükleme zamanı |

## 3h. Android TV kalite incelemesi

Kaynak: developer.android.com/docs/quality-guidelines/tv-app-quality (16 Aralık 2026'da okundu; sayfanın son değişiklik
notu Mayıs 2026) ve developer.android.com/training/tv/publishing/distribute.

**Nasıl işliyor:** uygulama Android TV desteğiyle yüklenir. TV mağaza görselleri eklenir: en az bir TV ekran görüntüsü,
1280×720 TV banner'ı ve açıklamada "Android TV". Sonra Play Console → Kurulum → Gelişmiş ayarlar → Form faktörleri →
Android TV eklenir ve inceleme koşulları kabul edilir. Play, uygulamayı yayınlanınca TV kalite ölçütlerine göre inceler;
sonuç "Beklemede / Onaylandı / Onaylanmadı" olur. Onaylanmazsa e-posta gelir, düzeltilip yeniden gönderilir.

**Doğrulanacak (Play Console'da):** incelemenin kapalı test kanalında da uygulanıp uygulanmadığı. Okunan sayfalar
"opt-in yapıp yayınlayınca" diyor, kanal ayrımını yazmıyor. Ayrı bir "TV kanalı" (dedicated TV track) var.

**Tutarsızlık (bilgi):** Google, telefon ve TV uygulaması için **aynı paket adını "kesinlikle" öneriyor.** Bu öneri, aynı
uygulamanın telefon ve TV sürümleri için. Bizim iki uygulamamızın işi farklı (gönderici / alıcı); 3c kararı bununla
çelişmiyor, yalnız alıcının mağaza sayfası ayrı olur.

### Zorunlu taban ("TV Ready", 3. kademe) ve alıcının bugünkü durumu (koda göre, cihazda TV incelemesi yapılmadı)

| Madde | Şart | Bugün | FAZ 5 işi |
|---|---|---|---|
| TV-LM, TV-ML | LEANBACK_LAUNCHER etkinliği, TV ana ekranında simge | **var** (TV'de paket kaydında görüldü, 16 Aralık) | — |
| TV-LB, TV-BN | 320×180 banner (xhdpi) **uygulama adıyla**, ≥160×160 simge | var | ad kararı sonrası banner güncellenir |
| TV-LS | Kurulum, açılış ve testte hata yok | — | TV'de dene |
| TV-LO, TV-OV, TV-TR | Yatay, kenar taşması yok, tam ekran opak | **geçti** (19 Aralık): bekleme ekranı boşlukları düzeltildi (test-sonuclari/2026-12-19-faz5-adim4-kenar-ve-geri.md); PIN paneli TV'de ölçülmedi | PIN ekranında bak |
| TV-DP | Bütün işlevler D-pad'le | **tamam görünüyor** (19 Aralık): eşleşmiş cihaz paneli kumanda tuşlarıyla denendi (adb ile; gerçek kumandayla denenmedi) | gerçek kumandayla bak |
| TV-DM | Menü tuşuna bağımlı değil | bilinmiyor | doğrula |
| TV-DB | Geri tuşu TV ana ekranına götürür | **geçti**: bekleme ekranında (16 Aralık) ve yansıtma sırasında (19 Aralık) | — |
| TV-PS | minSdk ≤ 31 | 30 | — |
| TV-MT | Dokunmatik ekran ve benzeri donanım "gerekli değil" | var | doğrula |
| TV-NP | Uygulamadan çıkınca ses sürüyorsa medya kartı; **video uygulamasında video ve ses duraklamalı** | **tamam** (19 Aralık): arka plana geçince ses kısılır (test-sonuclari/2026-12-19-faz5-adim2-arka-plan-sesi.md) | — |
| TV-BU, TV-BY | Etkin yansıtmada ekran koruyucuyu engelle, boştayken engelleme | **TV-BY tamam** (19 Aralık): ekran yalnız yansıtmada açık (test-sonuclari/2026-12-19-faz5-adim1-ekran-acik.md) | — |
| TV-WB, reklam, oyun, PiP maddeleri | Uygulamada yok | uygulanmaz | — |
| TV-ME | Düşük RAM'li cihazda bellek sınırları | bilinmiyor | FAZ 8 uyumluluk testi |
| TV-G1 | Play'e **.aab** | yalnız APK | 2f ile |
| TV-G6 | 64-bit ve 16 KB sayfa boyutu (1 Ağustos 2026'dan beri) | **uygun görünüyor:** AndroidX'ten gelen yerel kütüphaneler var (alıcı 2, gönderici 4), arm64 sürümleri mevcut, hepsi 16 KB hizalı ve sıkıştırılmamış (APK'dan okundu). 16 KB'lik cihazda çalıştırılmadı | Play Console'un paket raporuyla doğrula |
| TV-G3, TV-G4 | Mağazada anlatıldığı gibi çalışır; en az bir gerçek TV ekran görüntüsü | — | mağaza taslağı |
| TV-G5 | Giriş gerekiyorsa incelemeci bilgisi | giriş yok, ama **gönderici gerekir** | incelemeci notu + video (3g) |

2. ve 1. kademeler (Baseline Profile, 4K görseller, sesli arama, Cast vb.) isteğe bağlı, kapsam dışı.

## 2b. Yükleme anahtarını oluşturma (proje sahibi kendi terminalinde çalıştırır)

Anahtar ve şifresi depoya, OneDrive'a ve Claude'a girmez. Komutları Claude çalıştırmaz.

1. Klasör (OneDrive dışında): `New-Item -ItemType Directory C:\Anahtarlar\EkranYansitma`
2. Anahtar (şifreyi ve ad bilgilerini komut kendisi sorar; şifre parola yöneticisinde saklanır):
   `& "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -v -keystore C:\Anahtarlar\EkranYansitma\yukleme.p12 -storetype PKCS12 -alias yukleme -keyalg RSA -keysize 4096 -validity 10000`
3. Yedek: dosyanın bir kopyası bilgisayar dışında (ör. şifreli USB bellek). Yer kararı: 2c.
4. Play paketi üretirken, yalnız o terminal penceresinde:
   `$env:EKRANYANSITMA_ANAHTAR = 'C:\Anahtarlar\EkranYansitma\yukleme.p12'`
   `$env:EKRANYANSITMA_ANAHTAR_SIFRESI = Read-Host 'Anahtar sifresi' -MaskInput`  (PowerShell 7; eski PowerShell'de `-MaskInput` yok)
   `.\gradlew.bat playBundle`  (`android-sender` ve `tv-receiver` klasörlerinde ayrı ayrı)

Tek şifre: PKCS12 dosyasında dosya şifresi ile anahtar şifresi aynıdır; derleme ayarı da tek şifre bekler.

## Taslaklardan çıkan kararlar (16 Aralık 2026)

1. `allowBackup` kapalı; bulut yedeği ve cihaz aktarımı hariç. **Yapıldı.**
2. Ses izni penceresinden önce açıklama. **Yapıldı.**
3. Mağaza dili yalnız Türkçe, hedef yaş 18+, kategori Araçlar. Destek e-postası destek@feyluno.com (24 Aralık, magaza-sayfasi.md).
4. Play Console açılınca: alıcı **iç test kanalında Android TV'ye dağıtılabiliyor mu** doğrulanacak; elle APK son çare.

## 5a. https App Link (kapalı testten sonra, üretimden önce; henüz uygulanmadı)

1. Site HTTPS ile yayında olmalı (barındırma kararı aşağıda).
2. Uygulamalar Play'e bir kez yüklendikten sonra Play Console → Uygulama bütünlüğü'nden **uygulama imzalama
   anahtarının** SHA-256 parmak izi alınır (yükleme anahtarınınki değil; yerel testte ayrıca debug/yükleme izi eklenebilir).
3. `https://feyluno.com/.well-known/assetlinks.json` yayınlanır (paket `com.feyluno.sender`, yukarıdaki parmak izi).
   Yönlendirmesiz, 200 yanıtı ve `application/json` türüyle gelmelidir. GitHub Pages kullanılırsa `.nojekyll` dosyası gerekir.
4. Göndericiye `https` + `feyluno.com` + `/pair` için `android:autoVerify="true"` niyet filtresi eklenir.
5. QR biçimi `https://feyluno.com/pair#...` olur. **Anahtar ve diğer alanlar `#` sonrasında** taşınır; `?` ile
   taşınırsa, uygulama kurulu olmayan telefonda tek kullanımlık anahtar ve TV'nin yerel adresi web sunucusuna gider.
6. `https://feyluno.com/pair` sayfası: uygulama yoksa Play Store'a yönlendirir; `#` kısmını okumaz, kaydetmez.
7. Protokol 3.2 ve `QrPayload` güncellenir, özel şema kaldırılır; `adb shell pm get-app-links com.feyluno.sender`
   ile doğrulama "verified" görülür; telefonun kendi kamerasıyla cihazda denenir.

## Site barındırma seçenekleri (karar proje sahibinde)

| Seçenek | Maliyet | HTTPS | Kurulum |
|---|---|---|---|
| **GitHub Pages + feyluno.com** (öneri) | Ücretsiz (siteye özel, herkese açık ayrı bir depo; uygulama kodu açılmaz) | Ücretsiz, kendiliğinden | Kolay: alan adı firmasında birkaç DNS kaydı |
| Cloudflare Pages | Ücretsiz | Ücretsiz, kendiliğinden | Orta: alan adının DNS'i Cloudflare'e taşınır; ücretsiz e-posta yönlendirme de sunar |
| Alan adı firmasının barındırması | Genellikle yıllık ücretli | Firmaya göre ek ücretli olabilir | Orta: dosya yükleme (FTP / panel) |

feyluno.com.tr → feyluno.com yönlendirmesi alan adı firmasının "URL yönlendirme" hizmetiyle yapılır (yönlendirmenin
HTTPS'te de çalışıp çalışmadığı firmaya sorulmalı). Fiyat ve koşullar kurulum sırasında doğrulanır.

## 6a. Testçi grubu (19 Aralık 2026)

- Adres: https://groups.google.com/g/feyluno-testileri
- Grup e-postası: **feyluno-testileri@googlegroups.com** (Play Console'da kapalı test kanalı açılınca testçi listesi)
- Ayarlar: yalnız davetle katılım; üyeleri yalnız yöneticiler görür; yalnız yöneticiler yayın yapar.
- Hedef 15–20 kişi, bir kısmı Android TV sahibi. 12 testçi / 14 gün şartı uygulama başına (3d).
- Testçi, gruptaki hesabıyla her iki uygulamanın katılım bağlantısında "Test kullanıcısı ol"a basar.
