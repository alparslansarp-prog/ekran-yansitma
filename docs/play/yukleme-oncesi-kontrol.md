# Play Console'a yükleme öncesi son kontrol listesi (19 Aralık 2026)

**Kural: proje sahibi onaylamadan Play'e hiçbir şey yüklenmez.** İlk yüklemeden sonra `com.feyluno.sender` ve
`com.feyluno.receiver` değiştirilemez.

Sıra: A → B → (onay) → C → D → E. F, kapalı testten önce.

## A. Yüklemeden önce

- [x] Oyun / sunum modunda dinleme (proje sahibi, 19 Aralık; logla doğrulandı).
- [x] https://feyluno.com/gizlilik açılıyor (21 Aralık: 200, HTTPS, içerik site/gizlilik.html ile aynı; e-posta gizleme
  betiği kapatıldı, adres düz metin).
- [x] destek@feyluno.com'a yazılan deneme e-postası geliyor (21 Aralık, proje sahibi; MX ve SPF kayıtları görüldü).
- [x] Gizlilik metni, veri sorumlusu adı ve "en fazla 2 yıl" süresi onaylandı (19 Aralık).
- [x] Alıcı 21 Aralık'ta değişti (`f2139b76…`: tek kopya, çözücü hatasında çökmeme). Yeni alıcıyla QR, konuşmalı
  videoyla iki modda izleme ve "Durdur" yinelendi (docs/test-sonuclari/2026-12-21-yukleme-oncesi-tur.md).
- [x] Çözücü uyarı metni onaylandı (21 Aralık, olduğu gibi); dondurulan alıcıda (`f2139b76…`) zaten var, kod değişmedi.
- [x] Kod donduruldu (21 Aralık; gönderici `9de2dcb3…`, alıcı `f2139b76…`): bundan sonra değişiklik olursa telefon
  turunun etkilenen adımları yinelenir.

## B. İmzalı paket (proje sahibi, kendi PowerShell penceresinde)

Şifre Claude'a, depoya veya sohbete yazılmaz. Komutlar Windows PowerShell 5.1'de de çalışır:

```powershell
$env:EKRANYANSITMA_ANAHTAR = 'C:\Anahtarlar\EkranYansitma\yukleme.p12'
$s = Read-Host 'Anahtar sifresi' -AsSecureString
$env:EKRANYANSITMA_ANAHTAR_SIFRESI = [System.Net.NetworkCredential]::new('', $s).Password

cd C:\Projeler\EkranYansitma\android-sender
.\gradlew.bat playBundle
cd ..\tv-receiver
.\gradlew.bat playBundle

Remove-Item Env:EKRANYANSITMA_ANAHTAR_SIFRESI, Env:EKRANYANSITMA_ANAHTAR
```

- [x] İki komut da "Play paketi hazir" yazdı (21 Aralık, proje sahibi). İmzalayan `CN=Alp Sarp,O=Fobe,L=Aydin,ST=Aydin,C=TR`;
  yükleme sertifikası SHA-256 `0D:C9:7A:55:E1:5C:43:35:3D:01:36:7E:06:3A:D8:65:CD:12:13:58:1B:6D:98:12:2B:FE:82:C8:51:78:D6:7F`.
- [x] `.aab` ve `mapping.txt` dosyaları `C:\Yayinlar\Feyluno\0.9.0-1\sender` ve `...\receiver` altında (kopyalar
  özgün dosyalarla SHA-256 olarak aynı). Kaynak commit: `28a9eef` (kod `7f3cedf`'den beri değişmedi).
- [x] Paketler Claude tarafından açılıp kontrol edildi (21 Aralık):

| | Gönderici | Alıcı |
|---|---|---|
| Paket kimliği | `com.feyluno.sender` | `com.feyluno.receiver` |
| Sürüm | 0.9.0 / versionCode 1 | 0.9.0 / versionCode 1 |
| minSdk / targetSdk | 29 / 36 | 30 / 36 |
| `.aab` SHA-256 | `6c3a9f12…06c0c7` | `b71bc167…5a9d04` |
| Paketteki `classes.dex` | denenen APK (`9de2dcb3…`) ile bayt bayt aynı | denenen APK (`f2139b76…`) ile bayt bayt aynı |
| `debuggable` / `testOnly` | yok | yok |

  İmza `jarsigner -verify` ile doğrulandı (4096 bit RSA, geçerlilik 17.12.2026 – 4.05.2054). Alıcı paketinde çözücü
  uyarı metni ve `singleTask` var. Paketin içine commit numarası yazılmıyor (AGP depo kökünü bir üst klasörde
  aramıyor); bağ, çalışma ağacının temiz olması ve dex eşleşmesiyle kuruldu.

Sürüm: 0.9.0, versionCode 1. Aynı uygulamaya her yeni yüklemede versionCode artar.

## C. İç test kanalı (onayınızdan sonra)

Her uygulama için ayrı:

- [ ] **Uygulama oluştur:** ad ("Feyluno: TV'ye Ekran Yansıtma" / "Feyluno TV: Ekran Alıcısı"), dil Türkçe,
  uygulama (oyun değil), **ücretsiz**.
- [ ] **Play App Signing** kabul edilir.
- [ ] **Test → Dahili test:** test eden listesine kendi Google hesabınız eklenir.
- [ ] `.aab` yüklenir; Console'un gösterdiği **paket adı** `com.feyluno.…` mi diye yayınlamadan önce bakılır.
- [ ] `mapping.txt` sürüme eklenir.
- [ ] Alıcı için: **Form faktörleri → Android TV** eklenir. Dahili testten TV'ye kurulabildiği doğrulanır.
- [ ] 16 KB ve 64-bit için paket raporunda uyarı yok.

## D. Ön plan servisi videosu ve beyanlar

Metinler hazır; Console'daki güncel soru adlarıyla eşleştirilecek. Dahili test için hangilerinin zorunlu olduğunu
Console gösterecek; kapalı test için hepsi doldurulur.

- [ ] **Video** (yalnız gönderici): on-plan-servisi-ve-izinler.md'deki 60–90 sn'lik senaryo, yüklenecek sürümle.
  Eşleşme çekimden önce yapılır (PIN/QR görünmez), Rahatsız Etme açık. YouTube'a "liste dışı" yüklenir.
- [ ] **Ön plan servisi beyanı** (mediaProjection): açıklama metni + video bağlantısı.
- [ ] Gizlilik politikası adresi: https://feyluno.com/gizlilik
- [ ] Veri güvenliği formu (veri-guvenligi.md; "toplama" tanımı Console'daki güncel metinle karşılaştırılır).
- [ ] Uygulama erişimi / incelemeci notu (giriş yok; iki cihaz gerekir).
- [ ] İçerik derecelendirme, hedef kitle 18+, reklam yok (icerik-ve-hedef-kitle.md).
- [ ] Kategori Araçlar, destek e-postası.

## E. Play'den inen paketle duman testi

- [ ] Telefon ve TV'deki elle kurulan sürümler kaldırılır, dahili testten kurulur (imza farklı olduğu için şart;
  eşleşmeler yenilenir).
- [ ] PIN, QR, gecikme, dinleme (iki mod), "Durdur".
- [ ] **Zorunlu (proje sahibi, 21 Aralık):** PIN ile eşleşme (doğru PIN, bir yanlış PIN) ve **bildirimden "Durdur"**;
  dondurulan APK'larla (`9de2dcb3…` / `f2139b76…`) denenmediler. "Durdur" sonrası yakalama servisi kapalı ve TV'ye
  akış yok (logla doğrulanır).
- [ ] Play Console'dan **uygulama imzalama** sertifikasının SHA-256'sı not edilir (App Link için).

## F. Kapalı testten önce eksikler

**30 Aralık 2026: 0.9.6 / versionCode 7 imzalı paketleri üretildi ve kontrol edildi: temiz.** Proje sahibi commit `4219259`'dan üretti (depo temizdi); `C:\Yayinlar\Feyluno\0.9.6-7\`, dosyalar 30 Aralık 21:14–21:15, kopyalar derleme çıktılarıyla SHA-256 olarak aynı.

| | Gönderici | Alıcı |
|---|---|---|
| Paket adı | `com.feyluno.sender` | `com.feyluno.receiver` |
| Sürüm | 0.9.6 / 7 | 0.9.6 / 7 |
| `.aab` SHA-256 | `404f1d5f…0c65c2e9` (5 633 873 bayt) | `054e94f4…fc9fcbb0` (3 556 469 bayt) |
| İmza | "jar verified"; sertifika SHA-256 `0D:C9:…:D6:7F`, 0.9.5 ile aynı | aynı |
| Manifest, 0.9.5'e göre | yalnız sürüm satırı değişti | yalnız sürüm satırı değişti; dokunmatik ve leanback `required="false"` |
| İzinler ve özellikler | 0.9.5 ile aynı, yeni yok | 0.9.5 ile aynı, yeni yok |
| `debuggable` / `testOnly` | yok | yok |
| Simge dosyaları | yeni logonun yol verisi var; 0.9.5 paketindeki eski logo yol verisi hiçbir dosyada yok | aynı (banner ve başlık işareti dahil) |
| `classes.dex` | testleri geçen yerel APK (`07dba4d3…`) ile bayt bayt aynı | yerel APK (`8c32c663…`) ile bayt bayt aynı |

0.9.6 gerçek cihazda denenmedi; iki cihaza Play dahili testinden kurulacak (adb ile kurulum yok). **Play'e yükleme proje sahibinin onayını bekliyor.**

**25 Aralık 2026 (dördüncü güncelleme): 0.9.5 / versionCode 6 imzalı paketleri üretildi ve kontrol edildi.** Proje sahibi commit `203d0ef`'ten üretti (kod `1b01c2b` ile aynı), iki `playBundle` da "Play paketi hazir" dedi; kopyalar `C:\Yayinlar\Feyluno\0.9.5-6\sender` ve `...\receiver` altında (`.aab` ve `mapping.txt`, derleme çıktılarıyla SHA-256 olarak aynı). Claude'un kontrolü:

| | Gönderici | Alıcı |
|---|---|---|
| Paket kimliği | `com.feyluno.sender` | `com.feyluno.receiver` |
| Sürüm | 0.9.5 / versionCode 6 | 0.9.5 / versionCode 6 |
| minSdk / targetSdk | 29 / 36 | 30 / 36 |
| `.aab` boyut, SHA-256 | 5 632 836 bayt, `906d673c…a13c2671` | 3 554 178 bayt, `ead76eab…b645a70f` |
| Paketteki `classes.dex` | turu geçen APK (`489edabb…`) ile bayt bayt aynı | turu geçen APK (`85afed30…`) ile bayt bayt aynı |
| `debuggable` / `testOnly` | yok | yok |
| İzinler | FOREGROUND_SERVICE, FOREGROUND_SERVICE_MEDIA_PROJECTION, POST_NOTIFICATIONS, RECORD_AUDIO, INTERNET, ACCESS_NETWORK_STATE, CAMERA | INTERNET, ACCESS_NETWORK_STATE, WAKE_LOCK |

İzinler kaynak manifestlerle ve denenen APK'larla aynı; beklenmeyen izin yok (AD_ID yok; her pakette AndroidX'in kendi imza korumalı `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` izni var). İmza `jarsigner -verify` ile doğrulandı: `CN=Alp Sarp, O=Fobe, L=Aydin, ST=Aydin, C=TR`, 4096 bit RSA, SHA-256 `0D:C9:7A:55:…:D6:7F` (B bölümündeki yükleme sertifikası). **Play'e yükleme proje sahibinin onayını bekliyor.**

**25 Aralık 2026 (üçüncü güncelleme): 0.9.5 / versionCode 6 için `playBundle` HAZIR.** Proje sahibi A37 → Beko'da iki modda dinledi ve onayladı, QR'ı kamerayla okuttu, ekran koruyucudan dönüşü panelde gördü; Oyun / sunum sınırı 150 ms'de kalır (docs/test-sonuclari/2026-12-25-ses-atma-siniri.md, bölüm 6). Paket, kodu `1b01c2b` ile aynı olan temiz çalışma ağacından B bölümündeki komutlarla üretilir; klasör `C:\Yayinlar\Feyluno\0.9.5-6\`. Beklenen: `com.feyluno.sender` / `com.feyluno.receiver`, versionCode 6, versionName 0.9.5, yükleme sertifikası SHA-256 B bölümündeki değer (`0D:C9:7A:55:…:D6:7F`). Üretilen paketler yüklemeden önce açılıp kontrol edilir; **Play'e yükleme ayrıca onay ister.** Aşağıdaki paragraf karar öncesi durumdur.

**25 Aralık 2026 (ikinci güncelleme): paket sürümü 0.9.5 / versionCode 6** (Film'de ses atma sınırı 150 → 400 ms; Oyun / sunum 150 ms, karar bekliyor). Yerel release: gönderici sha1 `489edabb…`, alıcı `85afed30…`. Tam tur A37 + tablet → Beko (kablo) temiz, 3 yanlış PIN dahil: docs/test-sonuclari/2026-12-25-ses-atma-siniri.md. **Durum: hazır değil**; engeller Oyun / sunum sınırı kararı ve iki modda dinleme onayı. `playBundle` çıktısı için klasör önerisi: `C:\Yayinlar\Feyluno\0.9.5-6\` (Oyun / sunum sınırı değişirse sürüm kodu yeniden artar). Aşağıdaki paragraf 0.9.4 içindir.

**25 Aralık 2026 (güncelleme): paket sürümü 0.9.4 / versionCode 5** (anahtar kare aralığı 2 → 10 sn; öneri listesi sola hizalı). Yerel release: gönderici sha1 `d59070c2…`, alıcı `f48263f5…`. Tam tur A37 + tablet → Beko (kablo) temiz: docs/test-sonuclari/2026-12-25-anahtar-kare-araligi-ve-tur.md. **Durum: hazır değil**; tek engel 0.9.4'ün iki modda dinleme onayı. `playBundle` çıktısı için klasör önerisi: `C:\Yayinlar\Feyluno\0.9.4-5\`.

**25 Aralık 2026:** gönderici APK'sı değişti (öneri listesi sola hizalı): yerel release sha1 `da85f98f…`; alıcı aynı (`ddba3e9d…`). Sürüm 0.9.3 (4) değişmedi (Play'e hiç yüklenmedi). Kablolu TV turu: docs/test-sonuclari/2026-12-25-beko-ev-agi-kablolu-tv.md. **Durum: hazır değil**; engel iki modda dinleme onayı (Beko).

**24 Aralık 2026 (güncelleme): paket sürümü 0.9.3 / versionCode 4** (siyah ekran düzeltmesi + D, protokol v1.1.1; klasör `C:\Yayinlar\Feyluno\0.9.3-4\`). `playBundle` henüz çalıştırılmasın: 0.9.3 turu yeni TV (Beko) ve telefonla yapılmadı. Rapor: docs/test-sonuclari/2026-12-24-siyah-ekran-ve-d.md. Aşağıdaki paragraf 0.9.2 içindir.

**24 Aralık 2026:** paket sürümü **0.9.2 / versionCode 3** (iki uygulama); 0.9.0-1 ve 0.9.1-2 yüklenmeyecek,
B bölümü 0.9.2 için yinelenir (klasör `C:\Yayinlar\Feyluno\0.9.2-3\`). **`playBundle` henüz çalıştırılmasın:**
telefon turu yapılmadı, D ve siyah ekran kararı bekliyor (kod değişirse sürüm kodu yeniden artar). Play Console'a
yapıştırılacak metinler tek dosyada: `play-console-metinleri.md`. Görseller `docs/play/gorseller/`; durumları
aşağıda. Rapor: docs/test-sonuclari/2026-12-24-el-sikisma-zaman-asimi-ve-tablet-turu.md.

| Eksik | Kim |
|---|---|
| Öne çıkan görsel 1024×500 (iki uygulama) | **onaylandı (24 Aralık)** |
| Telefon ekran görüntüleri (en az 2) | telefon-2 ve -3 onaylı; -0 (yan yana taslak) ve -4 (TV PIN) onay bekliyor; -1 yeniden çekilecek (telefon gerekli) |
| TV ekran görüntüsü 1920×1080 | tv-2 (bekleme, QR geçersiz) onay bekliyor; tv-1 yatay içerikle yeniden çekilecek (telefon gerekli) |
| TV banner'ı 1280×720 | **onaylandı (24 Aralık)** |
| 12+ testçiyi gruba eklemek (feyluno-testileri@googlegroups.com); 14 gün kesintisiz (uygulama başına) | Proje sahibi |

Hazır: 512×512 simge (docs/marka/play-simge-512.png), mağaza metinleri (magaza-sayfasi.md).
