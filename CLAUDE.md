# Ekran Yansıtma Uygulaması – Proje Talimatları

Bu dosya Claude Code için kalıcı proje hafızasıdır. Her oturumun başında oku ve kurallara uy.

## Ürün

Ticari ekran yansıtma uygulaması (rakipler: LetsView, 1001TVs). Kullanıcı telefonunu birkaç adımda TV'ye bağlayabilmeli. Ürün ücretsiz + premium (abonelik ve ömür boyu satın alma) modelde olacak.

- FAZ 1 fizibilite raporu: https://claude.ai/artifact/TVaLFB59J5Xg7ctMxdpP6Q
- Proje sahibi: Alparslan. Yazılım geliştirme deneyimi sınırlı; her adımda yönlendirme istiyor. Türkçe yaz.

## Verilen kararlar (8 Aralık 2026)

- **MVP kapsamı:** Android telefon ve tabletten Android TV / Google TV'ye ekran + ses yansıtma. iPhone, iPad, AirPlay, Miracast, backend ilk etapta YOK.
- **Geliştirme ortamı:** Yalnızca VS Code (Windows). Android Studio KURULMAYACAK. Android SDK komut satırı araçları (sdkmanager, avdmanager, emulator, adb), Gradle wrapper ve VS Code eklentileri kullanılacak.
- **Test cihazları:** Windows PC, Android tablet (Samsung Galaxy Tab S10+, SM-X820, Android 17 (15 Aralık 2026'da görüldü; önce 16), adb seri no R52YA03HZ6A), gönderici telefon (Samsung Galaxy A37 5G, SM-A376B/DS, Android 17), Android telefonlar, Google TV: Grundig Google TV UHD+ (Android 14 / API 34, 4K panel, kablosuz adb ile bağlanır; 9 Aralık 2026'dan beri). Alıcı uygulama tablette de çalışacak şekilde yazılır; FAZ 3 kapı ölçümleri TV'de yapılır.
- **Google Play:** Bireysel hesap (yayından önce 12 testçiyle 14 gün kapalı test zorunlu).
- **İlk sürüm kapsamı (12 Aralık 2026, proje sahibi):** yalnızca Android telefon/tablet → Android TV. Windows alıcısı, medya aktarımı, çoklu cihaz ve iOS/iPadOS **ikinci sürüme** kalır.

## Ad ve marka (19 Aralık 2026, proje sahibi — kalıcı karar)

- Uygulama adı: **Feyluno**. Cihazda görünen ad: telefonda **Feyluno**, TV'de **Feyluno TV**.
- Mağaza adı (öneri, onay bekliyor): "Feyluno: TV'ye Ekran Yansıtma" / "Feyluno TV: Ekran Alıcısı".
- Alan adları satın alındı: **feyluno.com** (ana), **feyluno.com.tr** (yönlendirme). Gizlilik politikası: https://feyluno.com/gizlilik (yayında, 21 Aralık 2026). destek@feyluno.com kuruldu (21 Aralık; mevcut adrese yönlenir). Mağaza destek adresi **destek@feyluno.com** (24 Aralık 2026; Play Console'da iki uygulama oluşturuldu, mağaza metinleri, kategori, site ve gizlilik adresi kaydedildi).
- applicationId: `com.feyluno.sender` / `com.feyluno.receiver` (onaylandı ve uygulandı, 19 Aralık 2026; ilk Play yüklemesinden sonra değişmez). İç paket adları (namespace, Kotlin paketleri, protocol-spec grubu) `com.ekranyansitma` kalır.
- Simge: docs/marka/ (kaynak `feyluno-simge-kaynak.jpeg`; turkuaz `#29F8DE`, lacivert `#020459`; üretici `uret.py`). Onaylandı, uygulamalarda (19 Aralık).
- Protokol v1.1.0: `_feyluno._tcp`, `feyluno://pair`. Barındırma: Cloudflare Pages + E-posta Yönlendirme (docs/alan-adi-kurulumu.md; sayfa site/gizlilik.html).
- Güncel APK'lar: gönderici sha1 `9de2dcb3…`, alıcı `f2139b76…` (21 Aralık: `singleTask` + çözücü hatasında çökmeme, docs/test-sonuclari/2026-12-21-tv-cift-kopya-ve-cozucu-hatasi.md; tablette hâlâ `2d4e99ec…`; yeni alıcıyla QR, konuşmalı videoyla iki mod ve "Durdur" geçti, **kod donduruldu (21 Aralık)**: docs/test-sonuclari/2026-12-21-yukleme-oncesi-tur.md; sıradaki adım proje sahibinin `playBundle` ile imzalı paketi üretmesi; çözücü uyarı metni onay bekliyor; TV görüntü vermezse önce TV'yi yeniden başlat) (Film senkronu 44 dk ölçüldü: docs/test-sonuclari/2026-12-19-film-senkron-uzun-oturum.md) (docs/test-sonuclari/2026-12-19-feyluno-telefon-turu.md; yalnız Oyun / sunum dinlemesi bekliyor). Yükleme listesi: docs/play/yukleme-oncesi-kontrol.md; **onaysız Play'e yükleme yok**.
- **İlk sürüm tamamen ücretsiz (21 Aralık 2026, proje sahibi):** premium ve Google Play Billing **ikinci sürüme** kaldı.
- **Arayüz yenileme, kapalı testten önce (21 Aralık 2026, proje sahibi):** yön "C · Turkuaz vurgu" (turkuaz `#29F8DE`, lacivert `#020459`, beyaz; ikincil metin `#474C7C` / `#C5CAF5`; segment `#EEF1F7`; başlık Space Grotesk 700, gövde Inter, ikisi de OFL ve gömülü, lisanslar docs/lisanslar/). Tarif bağlayıcı; protokole ve bağlantı mantığına dokunulmaz. Kod dondurması kalktı; **0.9.0-1 imzalı paketleri yüklenmeyecek**, arayüz bitince telefon turu yinelenip paketler yeniden üretilecek. Telefon ana ekranı ve TV bekleme ekranı düzeltmelerle onaylandı (21 Aralık): **rakam içeren her metin Inter** (PIN tabular), Space Grotesk yalnız harfli başlıklarda (`headingFamily`). Kalan ekranlar onaylandı (22 Aralık; üç yeni metin, pencere başlıkları Inter, "Son bağlantı" satırı dahil). Kapalı test öncesi düzeltmeler yapıldı (22 Aralık): eşleşmiş TV yokken mod gizli, TV ağda yokken düğme "TV aranıyor" (+ 8 sn sonra "Yine de bağlanmayı dene"), bağlantı yokken "BAĞLANTI BEKLENİYOR", "Eşleşti" penceresi, ayarlarda sürüm + yardım, QR çerçevesi, PIN altıncı hanede kendiliğinden deneme, "Ayarları aç". "Yine de bağlanmayı dene" onaylandı; karanlık oda parlaklığı kapandı (ton değişmez). **Sürüm 0.9.2 / versionCode 3 (24 Aralık).** Güncel APK'lar: gönderici sha1 `4fe959a3…`, alıcı `e823833b…` (yerel release; tablette ve TV'de kurulu, **telefonda değil**). 22 Aralık tam turu (0.9.1) geçmişti: docs/test-sonuclari/2026-12-22-tam-tur-ve-magaza-gorselleri.md. **Bulgu kararı (24 Aralık, proje sahibi): A + C yapıldı, B yapılmayacak** (Android 14+ uygulamaya TV'yi uyandırtmıyor; B kullanıcının işini değiştirmez, ek Play beyanı getirir). C: göndericide TLS el sıkışmasına 5 sn zaman aşımı; ilk bağlantıda aşılırsa yansıtma durur, "TV yanıt vermiyor…" + "Yeniden dene"; oturum açıldıktan sonraki yeniden bağlanmalarda yalnız yeniden denenir. 0.9.2 tablet → TV turu geçti (PIN, QR bağlantısı, "Durdur", Wi-Fi 10/10 ≤ 0,21 sn, Oyun / sunum medyan 62,5 ms / p95 78,6 ms tabletle; Film ölçülemedi). **Telefon turu 0.9.2 ile YAPILMADI:** bağlı telefon Redmi Note 15 Pro idi, `adb install`'ı reddetti ("USB üzerinden yükle" kapalı). **Bekleyen kararlar:** D (ekran koruyucu durumu mDNS TXT `ss`; cihazda denendi, çalışıyor; dal `d-ekran-koruyucu-txt`, protokol v1.1.1 olur), ekran koruyucudan çıkınca siyah ekran (durağan içerikte ≥ 42 sn, yeniden üretildi; düzeltme öneriliyor), yeni metin "…yansıtma kendiliğinden devam eder". Mağaza metinlerinde "Bağlan" → "Yansıt" ve yardım satırı onaylandı; öne çıkan görseller, banner, telefon-2/3 onaylandı; telefon-0 (yan yana taslak), telefon-4, tv-2 onay bekliyor; telefon-1 ve tv-1 telefonla yeniden çekilecek. Play Console metinleri: docs/play/play-console-metinleri.md. Play hesabı etkin (24 Aralık). **`playBundle` tur temiz çıkınca proje sahibince; onaysız yükleme yok.** Cihaz testi dersi: JVM birim testi geçse de soket/TLS değişikliği cihazda denenmeden bitmiş sayılmaz. Rapor: docs/test-sonuclari/2026-12-24-el-sikisma-zaman-asimi-ve-tablet-turu.md. Görüntüler docs/ekranlar/yeni/. Eski görüntüler: docs/ekranlar/. Raporlar: docs/test-sonuclari/2026-12-21-arayuz-yenileme-adim1.md, -adim2.md, 2026-12-22-arayuz-yenileme-adim3-ve-tur.md.
- Testçiler: Google Grubu feyluno-testileri@googlegroups.com (davetle; hedef 15–20, bir kısmı Android TV sahibi).
- Gizlilik metni **onaylandı** (19 Aralık): veri sorumlusu Alparslan Sarp, yazışmalar en fazla 2 yıl; hukuki inceleme mağaza öncesine (FAZ 10).

## Mimari (MVP)

İki uygulama, aynı Wi-Fi, arada sunucu yok, görüntü internete çıkmaz.

- **Gönderici (Android telefon/tablet):** Kotlin, Jetpack Compose. MediaProjection ile ekran, AudioPlaybackCapture ile ses yakalama. MediaCodec donanım H.264 + Opus ses (protokol 6.1). Android 14+ için `mediaProjection` tipinde ön plan servisi.
- **Alıcı (Android TV, tablette de çalışır):** Kotlin, Compose for TV. MediaCodec + SurfaceView, düşük gecikme modu (`KEY_LOW_LATENCY`, Android 11+). LEANBACK_LAUNCHER, 320x180 banner, D-pad gezinme, dokunmatik "gerekli değil".
- **Keşif:** mDNS / DNS-SD (NsdManager). Servis tipi örn. `_ekranyansit._tcp`.
- **Eşleştirme ve güvenlik:** TV ekranında QR + 6 haneli PIN. QR tek kullanımlık anahtar taşır. Oturum TLS 1.3 ile şifreli. Eşleşme olmadan hiçbir akış kabul edilmez.
- **Aktarım:** TCP; uzunluk önekli H.264/Opus paketleri + ayrı JSON kontrol kanalı. Zayıf Wi-Fi testleri kötü çıkarsa ileride UDP/RTP.
- **Yedekleme kapalı (16 Aralık 2026 kararı):** iki uygulamada `allowBackup=false`; `dataExtractionRules` ile bulut yedeği ve cihaz aktarımı hariç.
- **Yerel veri (9 Aralık 2026 kararı):** DataStore — yalnızca gizli olmayan bilgiler (eşleşmiş cihaz adı, sertifika parmak izi, eşleşme tarihi, son bağlantı). Gizli anahtarlar yalnızca Android Keystore'da; QR anahtarı ve PIN diske yazılmaz. Bağlantı geçmişi en fazla 50 kayıt. Room kullanılmaz. Analitik varsayılan kapalı.
- **QR (9 Aralık 2026 kararı):** ZXing + CameraX. Kamera izni yalnızca kullanıcı "QR tara"ya bastığında istenir; reddedilirse PIN ile bağlanma çalışmaya devam eder.
- **Şifresiz bağlantı (9 Aralık 2026 kararı):** yalnızca debug derlemesinde, ölçüm için. Release APK'da debug bağlantı sınıflarının ve test sinyali ekranının bulunmadığını otomatik bir kontrol doğrular: `build-logic/` eklentisi, her `assembleRelease`'ten sonra ve `./gradlew check` içinde çalışır; yasak sınıf varsa derleme başarısız olur (FAZ 4 adım 1, docs/test-sonuclari/2026-12-09-faz4-adim1-release-kontrolu.md).
- **Hedef API:** Telefon uygulaması API 36 (Android 16), TV uygulaması en az API 34.
- Gecikme hedefi 150 ms altı — bu bir HEDEF; ölçülmeden "düşük gecikme" iddia etme.

## Planlanan klasör yapısı (monorepo)

```
EkranYansitma/
  CLAUDE.md
  docs/            -> protokol belgesi, karar kayıtları, test sonuçları
  protocol-spec/   -> ortak protokol tanımı (Kotlin modülü)
  android-sender/  -> telefon/tablet gönderici uygulaması
  tv-receiver/     -> Android TV alıcı uygulaması
```

Yapı FAZ 2'de kesinleşecek; değişiklik olursa bu dosyayı güncelle.

- `android-sender`, `tv-receiver` ve `protocol-spec` üç ayrı Gradle projesi (her birinin kendi `gradlew`'ü var). `protocol-spec` saf Kotlin/JVM kütüphanesi (ağ/şifreleme yok, yalnızca çerçeve kodlama + saat farkı hesabı); iki uygulamaya `includeBuild("../protocol-spec")` ve `implementation("com.ekranyansitma:protocol-spec")` ile bağlı. Testleri: `protocol-spec\gradlew.bat test`.
- kotlinx-serialization 1.11.0'da kalınmalı: 1.12+ Kotlin 2.4 istiyor, projeler Kotlin 2.3.20.
- Uygulama kimlikleri: `com.ekranyansitma.sender` (minSdk 29), `com.ekranyansitma.receiver` (minSdk 30). Play'e ilk yüklemeden önce değiştirilebilir, sonra değiştirilemez.
- "TV uygulaması en az API 34" kararı hedef (targetSdk) olarak yorumlandı; minSdk 30 tutuldu ki alıcı Android 11+ tabletlerde de çalışsın.

## Geliştirme ortamı (9 Aralık 2026 itibarıyla kurulu)

- Proje konumu: `C:\Projeler\EkranYansitma` (OneDrive dışında; Gradle derlemeleri OneDrive senkronuyla çakışmasın diye).
- JDK 21 (Microsoft OpenJDK): `C:\Program Files\Microsoft\jdk-21.0.13.103-hotspot`, kullanıcı düzeyinde `JAVA_HOME`.
- Android SDK: `C:\Android\Sdk`, kullanıcı düzeyinde `ANDROID_HOME`. Kurulu: platform-tools 37.0.3, platforms/android-36, build-tools/36.1.0. Emülatör henüz yok.
- `sdkmanager` artık yeni Android CLI'ye (`android.exe`) yönleniyor: paket adları `/` ile yazılır (`platforms/android-36`). Her komutta `--no-metrics` kullan.
- Android CLI'nin `empty-activity` şablonu varsayılan olarak compileSdk 37 (henüz indirilemiyor) ve `jvmToolchain(17)` (ek JDK indirir) yazıyor; yeni projede ikisini de düzelt.
- Gradle'daki "SDK XML version 4" uyarısı zararsız (Android CLI yeni biçimde yazıyor, AGP 9.0.1 eski biçimi biliyor).
- VS Code eklentileri: JetBrains.kotlin-server (resmi, ön sürüm, ~1,1 GB), vscjava.vscode-gradle.

## Fazlar ve geçiş kapıları

Bir faz kapısı geçilmeden sonraki faza geçme.

1. Fizibilite — TAMAMLANDI
2. Mimari ve ortam — TAMAMLANDI (9 Aralık 2026, proje sahibi onayladı). Protokol taslağı v0.1 (`docs/protokol.md`), ortam kuruldu, iki boş uygulama Galaxy Tab S10+ (SM-X820, Android 16) tablette çalıştı. Protokoldeki açık sorular FAZ 3'e devredildi.
3. Uçtan uca prototip — TAMAMLANDI (9 Aralık 2026, proje sahibi kapıyı onayladı). Protokol v1.0 yayımlandı; Grundig Google TV'de görüntü medyan ~60 ms / p95 ~75–82 ms (panel hariç), TLS maliyeti yok; ses dinlenip onaylandı (iki mod da sorunsuz). Kapı (hepsi gerekli, hepsi karşılandı):
   - Gerçek cihazda görüntü akışı çalıştı ve gecikme ölçüldü (gerçek Google TV cihazında; tablet ölçümü tek başına yetmez).
   - **Protokol v1.0 yayımlandı:** `docs/protokol.md` bölüm 8'deki 4 açık sorunun her biri karara bağlandı ve belgeye işlendi: (1) PIN yolu için PAKE kütüphanesi, (2) TLS 1.3 + kendinden imzalı sertifika + parmak izi doğrulaması (özel TrustManager), (3) ses/görüntü senkronu yaklaşımı, (4) TCP yetersiz kalırsa UDP/RTP'ye geçiş ölçütü. Protokol v1.0 olmadan FAZ 3 kapanmaz.
   - **Ses kesintileri giderildi ve ses kulakla dinlenip proje sahibince onaylandı** (proje sahibinin 9 Aralık 2026 şartı). Ölçümde kesinti sayısının düşmesi tek başına yetmez.
   - Ses/görüntü senkron kararı (9 Aralık 2026, proje sahibi): iki mod — "Film" (ses-görüntü senkron, varsayılan) ve "Oyun / sunum" (en düşük görüntü gecikmesi).
4. Android gönderici — **TAMAMLANDI (16 Aralık 2026, proje sahibi onayladı).** Kapı tablosu: docs/test-sonuclari/2026-12-16-faz4-qr-tanidik-cihaz.md. **Not (proje sahibinin şartı):** yeni gönderici (sha1 `1890227e…`, protokol v1.0.9) telefonda denenmedi; kapalı test APK'sı telefonla gecikme, kulakla dinleme, PIN ve "Durdur" turundan geçmeden yüklenmeyecek. Kapsam proje sahibince onaylandı (9 Aralık 2026, ekleriyle). Amaç: release derlemesiyle, IP yazmadan, güvenli eşleşmeyle telefon/tabletten TV'ye yansıtma. Kapsam: gönderici uygulama + TV'de yalnızca eşleşmenin gerektirdiği en az iş (mDNS yayını, QR/PIN gösterimi, eşleşmiş cihaz kaydı, TLS kabulü). Kapsam dışı: TV D-pad arayüzü ve kalite listesi (FAZ 5), zayıf Wi-Fi ve UDP (FAZ 8), kalite/çözünürlük ayarı (FAZ 9), iOS.
   Adımlar (her biri ayrı test, rapor, commit):
   1. Release APK otomatik kontrolü — TAMAM (docs/test-sonuclari/2026-12-09-faz4-adim1-release-kontrolu.md).
   2. Release bağlantı katmanı — TAMAM (docs/test-sonuclari/2026-12-09-faz4-adim2-release-baglanti.md): TLS 1.3 + parmak izi (mTLS), tek port + oturum belirteci; şifresiz bağlantı yalnız debug. Geçici: hedef "IP#parmakizi" elle, TV her parmak izini kabul ediyor (adım 4'e kadar); release APK debug anahtarıyla imzalı.
   3. Keşif: mDNS (TV yayınlar, telefon listeler) — TAMAM (docs/test-sonuclari/2026-12-10-faz4-adim3b-tv-yayini.md, 2026-12-10-faz4-adim3c-telefonda-kesif.md). Protokol v1.0.2: servis adı `<ad> (<id öneki>)`, görünen ad TXT `n` (Android 14 ad çakışması). Parmak izi adım 5'e kadar elle (proje sahibinin A kararı, 10 Aralık 2026).
   4. Yerel kayıt: DataStore (bölüm 3.5), eşleşmemiş cihaz reddi, birim testleri. — TAMAM (docs/test-sonuclari/2026-12-12-faz4-adim4-yerel-kayit.md; 6 cihaz testi A37 + Tab S10+ → TV'de geçti, 12 Aralık 2026). Uyarlanır ses tamponu cihazda ölçüldü ve proje sahibi iki modu hareketli içerikle dinleyip onayladı (2026-12-10-wifi-kilidi-uyarlanir-tampon.md, 12 Aralık 2026). Ofis modemi 2,4↔5 GHz istemcileri arasında trafik geçirmiyor: cihazlar 5 GHz'te değilse Wi-Fi'yi kapatıp aç. Debug derlemesinde TV'ye adb ile eşleşme ekleme/silme (`DebugPairingReceiver`) test için duruyor.
   5. PIN eşleşmesi: J-PAKE entegrasyonu, 3 yanlışta yeni PIN. — TAMAM (docs/test-sonuclari/2026-12-12-faz4-adim5-pin-eslesmesi.md): A37 ve Tab S10+ → TV'de doğru/yanlış PIN, 3 yanlışta yenileme, eski PIN reddi; PIN uygulama verisinde yok. Yeni TV yalnız eşleşmeyle kaydedilir (elle parmak izi dönemi bitti). Kamera izni reddedilmiş durum adım 6'da denenecek (uygulama şu an kamera izni istemiyor). TV'deki PIN cihaz testinde uiautomator ile ekrandan okunur, loglanmaz.
   6. QR eşleşmesi: ZXing + CameraX; kamera izni yalnız "QR tara"da, reddedilirse PIN yolu; tek kullanımlık, 5 dk. — TAMAM (docs/test-sonuclari/2026-12-12-faz4-adim6-qr-eslesmesi.md): uygulamadaki tarayıcı ve telefonun kendi kamerası (`ekranyansit://pair`, önce onay; https App Link'e taşıma lansman öncesi şart), kullanılmış/süresi dolmuş QR reddi, izin reddedilmiş telefonda PIN. QR süresi dolmadan 15 sn önce yenilenir. Yansıtma başında ses kesintisi yığılması bulundu ve giderildi (2026-12-12-ses-baslangic-kesintisi.md). Kamera gerektiren cihaz testlerinde proje sahibinin el ile tarama yapması gerekir.
   7. Yeniden bağlanma: Wi-Fi kopması ve TV uygulamasının yeniden açılması sonrası kendiliğinden devam. — KOD TAMAM, kapı maddesi ofiste TV ile denenecek (docs/yapilacaklar.md, "Ofiste Grundig TV ile") (docs/test-sonuclari/2026-12-12-faz4-adim7-yeniden-baglanma.md): belirteç tek kullanımlık + 10 sn; parmak izi her denemede; bağlantı Wi-Fi'ye bağlı, Wi-Fi gelince hemen deneme, 4 sn sessizlik = kopma. TV yeniden açılınca tablet ve telefon ~1,2–1,5 sn'de devam; tablette Wi-Fi 10 sn kapat-aç sonrası 0,8 sn. Telefon Wi-Fi'ye dönünce alıcıya ulaşamama sorununun nedeni bayat TDLS bağlantısı (ofis modemi değil; eski yargı yanlıştı): alıcıda `TdlsCleaner` giderir, tablet alıcıda kaydırılan içerikle 6/6 (düzeltmesiz 1/6). TV'de ve ofiste doğrulanmadı. Film gecikmesinin tırmanması da giderildi (`InputPtsQueue`; docs/test-sonuclari/2026-12-12-film-gecikmesi-ve-tdls.md). Ağ ve gecikme testleri **kaydırılan içerikle** yapılır; durağan ekran bu sorunları gizler. TV arka planda 60 sn kalınca sunucu + yayın kapanır, dönünce açılır (`BackgroundShutdown`). Tek gönderici: son bağlanan kazanır (`hello.takeover`, `replaced`; protokol v1.0.7), yerinden edilen cihaz yakalamayı durdurur ve yalnız "Yeniden bağlan" ile döner. "Ekran kilitlenince/bildirimden durdurma" adım 9'da test edilir.
   8. Ekran döndürme: telefon/tablet yatay-dikey çevrilince yeni çözünürlükle yapılandırma + anahtar kare; TV'de görüntü bozulmadan uyum sağlar. — KOD TAMAM (docs/test-sonuclari/2026-12-12-faz4-adim8-ekran-dondurme.md): telefon → tablet 10/10; TV'de ve tablet göndericiyle ofiste denenecek.
   9. Durma durumları ve telefon arayüzü: ekran kilitlenince veya yansıtma bildirimden/sistemden durdurulunca çökmeden durur ve anlaşılır mesaj gösterir; "Durdur" her durumda (uygulama ön planda, arka planda, bildirimden) yansıtmayı kesin olarak durdurur (proje sahibinin 12 Aralık 2026 eki, gizlilik); yeniden bağlanma uzun sürerse ne yapılacağını söyleyen mesaj; cihaz listesi, eşleş, bağlan/kes, mod, ses durumu, hata mesajları; FLAG_SECURE ve sesini paylaşmayan uygulamalar için yalnız açıklama. — KOD TAMAM, telefon → tablet testleri geçti (docs/test-sonuclari/2026-12-12-faz4-adim9-durma-ve-arayuz.md). Protokol v1.0.8 (`hello.pairing`).
   10. Release'te R8; sonra adım 1 kontrolü ve tüm testler yeniden. — KOD TAMAM, telefon → tablet testleri geçti (docs/test-sonuclari/2026-12-12-faz4-adim10-r8.md): APK gönderici ~4,0 MB, alıcı ~2,0 MB. Release kontrolü `mapping.txt`'yi de tarar (R8 sınıfları yeniden adlandırır/gömer). Her yayında `mapping.txt` saklanmalı. TV gecikmesi ve dinleme ofiste.
   **Ofis TV testleri (15 Aralık 2026, docs/test-sonuclari/2026-12-15-faz4-ofis-tv-testleri.md):** adım 7–10'un TV'de bekleyen otomatik testleri geçti (gecikme Oyun / sunum medyan 49–59 ms, p95 63–67 ms; Wi-Fi kapat-aç 3/3 ofis modeminde; döndürme telefon ve tabletle 10/10; "Durdur" 3/3; devralma; tablet → TV; 10 dk Film). Devralmada bulunan hata giderildi (`StreamServer.mediaEvents`: "ayrıldı"/"bağlandı" bildirimleri sıralı). Aynı gün bütün kapı testleri düzeltmeli alıcıyla (commit `4bfbe56`, R8'li release) TV'de yinelendi ve geçti: 3 yanlış PIN + eski PIN reddi, kamera izni reddinde PIN, kullanılmış/süresi dolmuş QR reddi, TV'de eşleşme silinince ret, yerel kayıt incelemesi (üç cihaz), gecikme medyan 52–59 / p95 62–70 ms, Wi-Fi 4/4, TV yeniden açma 3/3, döndürme 10/10 (telefon ve tablet), "Durdur" 5 durum, ekran kilidi, devralma, tablet → TV, 10 dk Film. Proje sahibi QR'ı kamerayla okudu ve iki modda dinledi ("tatmin edici"). **Kapı henüz kapatılmadı: karar proje sahibinde.** 16 Aralık 2026: tanınan cihazın QR yolunda QR denetimine girmemesi giderildi (protokol v1.0.9, QR istemcisi de `hello.pairing` gönderir; yalnız gönderici değişti, alıcı APK'sı aynı); yeni gönderici (sha1 `1890227e…`) tabletle TV'de QR, bağlanma, ses, Wi-Fi ve "Durdur" testlerinden geçti. Güncel kapı tablosu: docs/test-sonuclari/2026-12-16-faz4-qr-tanidik-cihaz.md. Release uygulama verisi, aynı kodun hata ayıklanabilir derlemesi geçici olarak üzerine kurularak okunur (yalnız araç; sonra gerçek release geri kurulup sha1 doğrulanır). Test notları: "Geliştirici seçenekleri" sayfası ekran paylaşımında siyah görünür, kaydırma testinde kullanılmaz; TV'nin Wi-Fi'si kapatılıp açılınca kablosuz adb `adb connect <TV IP>:5555` ile yeniden bağlanır.
   Kapı (hepsi gerekli; release derlemesi, Grundig Google TV; her biri test sonucu belgesine yazılır):
   - Güvenlik: release kontrolü otomatik çalışıyor ve geçiyor, bilerek eklenen debug sınıfı yakalanıyor; release'te şifresiz bağlantı yok.
   - PIN: doğru PIN eşleşir, yanlış reddedilir, 3 yanlıştan sonra PIN yenilenir; kamera izni reddedilmiş telefonda PIN yolu çalışır.
   - QR: eşleşme çalışır; süresi dolmuş ve kullanılmış QR reddedilir; kamera izni "QR tara"dan önce istenmez.
   - Yetki: eşleşmemiş cihaz bağlanamaz; TV'de eşleşme silinince bağlantı reddedilir.
   - Yerel kayıt: geçmiş 50 kaydı aşmaz; uygulama verisinde özel anahtar, QR anahtarı veya PIN yok (dosyalar incelenerek).
   - Ses: release'te TV'de çalışır, iki modda proje sahibinin dinleme onayı. Dinleme hareketli içerikle de yapılır (sürekli kaydırma ve oyun veya aksiyon videosu; proje sahibinin 10 Aralık 2026 eki). Durağan/az hareketli içerikle alınan onay yetmez.
   - Yeniden bağlanma: telefonda Wi-Fi 10 sn kapatıp açınca ağ geldikten sonra ≤ 5 sn'de kendiliğinden devam; TV uygulaması yeniden açılınca da; ikisinde de yeniden eşleşme istenmez.
   - Ekran döndürme: 10 kez yatay/dikey çevirmede çökme veya donma yok; TV'de görüntü her seferinde doğru en-boy oranıyla gelir.
   - Durma: ekran kilitlenince ve yansıtma bildirimden durdurulunca uygulama çökmez, kullanıcıya anlaşılır mesaj gösterilir. "Durdur" uygulama ön plandayken, arka plandayken ve bildirimden basıldığında yansıtmayı kesin olarak durdurur: yakalama servisi kapanır, TV'ye akış gitmez, yeniden bağlanma denemesi olmaz (her biri cihazda, loglarla doğrulanır).
   - Tek gönderici: ikinci cihaz bağlanınca son bağlanan kazanır; yerinden edilen cihaz kendiliğinden yeniden bağlanmaz, "Yansıtma [ad] tarafından devralındı" + "Yeniden bağlan" gösterir; TV'de "[ad] bağlandı"; el değiştirme döngüsü yok (adım 7'de telefon + tabletle denendi).
   - Tablet: kapı testlerinden en az biri (eşleşme + yansıtma + ses) Galaxy Tab S10+ → TV ile yapılır.
   - Gecikme: Oyun / sunum modunda TV medyanı FAZ 3'e göre en fazla +10 ms (≤ ~72 ms), p95 ≤ 100 ms.
   Ertelenen işler: `docs/yapilacaklar.md`.
   FAZ 4 bitince (kapı geçilince) kapalı teste uygun bir release sürümü hazırlanır (proje sahibinin 12 Aralık 2026 talimatı). Yükleme anahtarı ve Play imzası güvenlik kararıdır: o noktada durulup proje sahibine sorulur.
5. Android TV alıcı — **ŞU AN BURADAYIZ** (16 Aralık 2026). Kapı: D-pad, TV kalite listesi geçti. FAZ 5, Google'ın TV kalite listesinin zorunlu ("TV Ready") maddeleriyle başlar (docs/kapali-test-hazirligi.md, 3h); alıcı, bu maddeler bitmeden Play'in TV kanalına gönderilmez. **19 Aralık 2026:** adım 1 (ekran yalnız yansıtmada açık; ekran koruyucuda bağlanan görüntü kumandada tuşa basılınca görünür) ve adım 2 (arka planda ses kısılır) tamam (docs/test-sonuclari/2026-12-19-faz5-*.md). Adım 3 (TV'de eşleşmiş cihazları silme paneli) tamam. Adım 4 (bekleme ekranı TV güvenli alanı, yansıtma sırasında "Geri") tamam; alıcı APK `b219469b…`. **Kapalı testten önce:** ekran koruyucu uyarısı (docs/yapilacaklar.md). Alıcı APK'sı (`7409e667…`) ve gönderici kodu (mod notu) telefon turundan sonra değişti: yüklemeden önce tur yinelenecek.
   **Kapalı test hazırlığı (docs/kapali-test-hazirligi.md, proje sahibi 16 Aralık 2026'da onayladı):** iki ayrı uygulama, ücretsiz, Play App Signing; gönderici kapalı testi FAZ 5 ile paralel başlar; PIN'de artan bekleme kapalı testten önce yapılır. **Uygulama kimliği kararı verilene kadar Play'e hiçbir yükleme yapılmaz.** Yükleme anahtarını proje sahibi kendisi oluşturur; anahtar ve şifresi depoya, OneDrive'a ve Claude'a girmez. Release imzası `EKRANYANSITMA_ANAHTAR` / `EKRANYANSITMA_ANAHTAR_SIFRESI` ortam değişkenlerinden okunur; Play paketi `gradlew playBundle` ile üretilir (debug imzalı paketi reddeder). **PIN'de artan bekleme yapıldı (16 Aralık 2026, protokol v1.0.10):** 3 yanlıştan sonra 30 sn / 60 sn / 5 dk PIN kilidi, QR açık kalır; tablet → TV'de denendi, telefonla denenmedi (docs/test-sonuclari/2026-12-16-pin-artan-bekleme.md). Güncel APK'lar (yedekleme kapalı + ses açıklaması; A37'de PIN, gecikme, "Durdur" geçti; QR ve iki modda dinleme de geçti (19 Aralık), telefon şartı bu APK'lar için tamam; yeni APK'da tur yinelenir; docs/test-sonuclari/2026-12-16-telefon-turu.md): gönderici sha1 `226739f7…`, alıcı sha1 `d596eb4e…`; FAZ 4 kapısından geçen APK'lar bunlarla değişti, yükleme öncesi telefon turu son sürümle yapılır.
6. iOS/iPadOS — ikinci sürüm.
7. Windows alıcı — ikinci sürüm. Kapı: Android → Windows senaryosu geçti.
8. Performans ve güvenlik — Kapı: zayıf Wi-Fi + 2 saatlik yayın testi.
9. Arayüz (medya aktarımı ikinci sürümde). Kalite/çözünürlük ayarı (kullanıcının çözünürlük, kare hızı, bit hızı seçmesi) bu fazda yapılır (proje sahibinin 9 Aralık 2026 kararı); o zamana kadar gönderici ekran boyutuna göre sabit ayar kullanır (en fazla 1080p, 60 fps, 8 Mbit/sn).
10. Mağaza ve lansman. Ön şartlar: docs/yapilacaklar.md, "lansman öncesi şart" maddeleri (https App Link). PIN'de artan bekleme yapıldı (aşağıda).

## Çalışma kuralları (proje sahibinin talimatları)

- Bir anda çok fazla kod üretme. Önce ne yapacağını ve nedenini kısaca açıkla, sonra küçük bir adım uygula.
- Her dosyanın hangi klasörde olduğunu ve görevini belirt.
- Her adımın sonunda test et (derleme, birim testi veya cihazda çalıştırma) ve sonucu dürüstçe bildir.
- Çalışan kodu bozmadan ilerle; her çalışan adımdan sonra anlamlı bir Git commit öner.
- **Kalıcı kural (16 Aralık 2026, proje sahibi):** her commit'ten sonra `git push` yap (origin/main). Push başarısız olursa `git remote -v` çıktısıyla birlikte dur ve bildir.
- Hata olursa önce nedenini araştır, sonra çözüm üret.
- Çalışmayan kodu başarılı gibi gösterme. Gerçek cihazda test edilmemiş özelliği test edilmiş gibi sunma; "emülatörde çalıştı" ile "tablette çalıştı" farkını açıkça yaz.
- Yazılım indirmeden veya kurmadan önce (JDK, Android SDK, sistem imajı, VS Code eklentisi) ne indirileceğini, nereden ve yaklaşık boyutunu söyle ve onay al.
- **Kalıcı yetki (12 Aralık 2026):** Google veya Maven Central'dan gelen, açık kaynak ve 10 MB altındaki kütüphaneler sormadan eklenebilir; yalnızca raporda (ad, sürüm, lisans, boyut) belirtilir. Şu durumlarda dur ve sor: faz kapıları, güvenlik ve ödeme kararları, ürün kapsamını etkileyen konular, kod dışı indirmeler (SDK, sistem imajı vb.).
- Otomatik cihaz testleri sürerken proje sahibi cihazlara dokunmaz (12 Aralık 2026); el ile adım gerekiyorsa açıkça istenir.
- Sistem ayarlarını (ortam değişkenleri, PATH) değiştirmeden önce ne değişeceğini açıkla.
- Yönetici (UAC) izni gerektirmeyen yolu tercih et: `winget install --scope user`, zip olarak gelen araçları (JDK, Android SDK komut satırı araçları) `%LOCALAPPDATA%` veya `C:\Android` gibi kullanıcının yazabildiği bir klasöre aç, ortam değişkenlerini yalnızca kullanıcı düzeyinde (`[Environment]::SetEnvironmentVariable(..., 'User')`) ayarla. Yönetici izni gerçekten kaçınılmazsa nedenini önceden söyle.
- Her komutu tek tek onaya sunma yükünü azaltmak için benzer işleri tek bir komutta topla; ama silme, sistem ayarı değiştirme ve indirme işlemlerini her zaman açıkça söyle.
- Temiz kod, modüler yapı, güvenlik ve sürdürülebilirlik ilkelerine uy.
- DRM içeriği, FLAG_SECURE ekranlar ve ses yakalamayı kapatan uygulamalar yansıtılamaz; bunları özellik gibi vaat etme.
- **Şifresiz TCP prototip kodu yalnızca debug derlemesinde bulunur**, release derlemesine girmez (kaynak `src/debug/` altında; release APK'da sınıfların olmadığı derleme sonrası kontrol edilir).
- **Tablet alıcıda ölçülen gecikme TV gecikmesi olarak raporlanmaz.** Her gecikme sonucunda alıcı cihaz, gönderici cihaz ve ağ koşulu açıkça yazılır.
