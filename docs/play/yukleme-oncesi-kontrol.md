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

- [ ] İki komut da "Play paketi hazir" yazdı; imzalayan ve sertifika SHA-256 not edildi.
- [ ] Her uygulama için `app\build\outputs\bundle\release\app-release.aab` **ve**
  `app\build\outputs\mapping\release\mapping.txt` depo dışında bir klasöre kopyalandı
  (ör. `C:\Yayinlar\Feyluno\0.9.0-1\sender` ve `...\receiver`), commit numarası yanına yazıldı.
- [ ] Bana çıktıyı gösterin (şifre çıktıda yer almaz); paketlerin kimliğini ve sürümünü kontrol edeyim.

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

| Eksik | Kim |
|---|---|
| Öne çıkan görsel 1024×500 (iki uygulama) | Claude taslak, onay sizde |
| Telefon ekran görüntüleri (en az 2) | Claude cihazdan alır |
| TV ekran görüntüsü 1920×1080 (PIN ve QR görünmeden) | Claude cihazdan alır |
| TV banner'ı 1280×720 | Claude (mevcut çizimden) |
| 12+ testçiyi gruba eklemek (feyluno-testileri@googlegroups.com); 14 gün kesintisiz (uygulama başına) | Proje sahibi |

Hazır: 512×512 simge (docs/marka/play-simge-512.png), mağaza metinleri (magaza-sayfasi.md).
