# Kapalı test hazırlığı 2e, 2f, 1c — imza ayarı, .aab kontrolü, sürüm (16 Aralık 2026)

Durum: **tamam, derleme ve birim testleriyle doğrulandı.** Cihaz testi gerekmiyor: uygulama kodu değişmedi, yalnız
derleme ayarları değişti. Play'e yükleme yapılmadı.

## 2f — Release kontrolü Play paketini (.aab) de tarar

- `build-logic`: dex okuyucu .aab düzenini (`<modül>/dex/classes*.dex`) tanıyor. Yeni görev `checkReleaseBundle`
  `bundleRelease`'ten sonra kendiliğinden ve `check` içinde çalışır; R8 eşlemesini (`mapping.txt`) de tarar.
- Deneme (alıcı): şifresiz debug sınıfı `DebugTcpServerSockets` bilerek release kaynağına konup kullanıldı →
  `checkReleaseBundle FAILED` ("mapping.txt: …DebugTcpServerSockets"). Geri alındı (`git status` temiz) → geçti.
- Temiz paketler: alıcı .aab 2,5 MB, gönderici .aab 5,1 MB; ikisinde de yasak sınıf yok.

## 2e — Yükleme anahtarıyla imza

- İki uygulamanın `app/build.gradle.kts` dosyası: release imzası `EKRANYANSITMA_ANAHTAR` (anahtar dosyasının yolu) ve
  `EKRANYANSITMA_ANAHTAR_SIFRESI` ortam değişkenlerinden okunur. Anahtar takma adı: `yukleme`. Değişkenler yalnız proje
  sahibinin o anki terminalinde verilir; depoya, bir dosyaya veya kalıcı ayara yazılmaz.
- Değişkenler yoksa release APK yalnız cihaz denemesi için debug anahtarıyla imzalanır (önceki gibi).
- Yeni görev `playBundle` (`build-logic`, `PlayBundleTask` + `PlaySigning`): .aab'yi üretir, yasak sınıf kontrolünü
  çalıştırır, imzayı denetler. Paket imzasızsa, kısmen imzalıysa, farklı anahtarlarla imzalıysa veya **debug
  anahtarıyla** imzalıysa reddeder. Geçerse dosyanın SHA-256'sını ve yükleme sertifikasının parmak izini yazar (Play
  Console'daki değerle karşılaştırmak için).
- `.gitignore`: `*.p12`, `*.pfx`, `*.pem` eklendi (`*.jks`, `*.keystore` zaten vardı). Depodaki birim testi deneme
  sertifikaları istisna.

| Deneme | Sonuç |
|---|---|
| Anahtarsız `playBundle` (alıcı ve gönderici) | **reddedildi**: "debug anahtarıyla imzalı" |
| Geçici deneme anahtarıyla (scratchpad'de üretildi, rastgele şifre, sonra silindi) `playBundle` | **kabul**: imzalayan "CN=Deneme Anahtari silinecek", parmak izi yazıldı |
| Anahtar yolu verilmiş, şifre verilmemiş | derleme durdu: "EKRANYANSITMA_ANAHTAR verildi ama EKRANYANSITMA_ANAHTAR_SIFRESI yok" |
| Değişkenler kaldırıldıktan sonra `assembleRelease` | APK yine debug imzalı (cihaz denemeleri değişmeden sürer) |

**Bulunan hata (giderildi).** İlk sürümde debug sertifikası tanınmadı ve `playBundle` debug imzalı paketi **geçirdi**.
Neden: Türkçe sistem dilinde `"Android".toUpperCase()` → "ANDRİD" (noktalı İ). `Locale.ROOT` ile düzeltildi. Birim
testi (`PlaySigningTest`) hatayı yakaladı.

## 1c — Sürüm

İki uygulamada `versionName = "0.9.0"`, `versionCode = 1`. Play'e her yüklemede `versionCode` bir artar.

## Testler
build-logic 15/15, android-sender 71/71, tv-receiver 57/57. `check` iki uygulamada geçti (APK ve .aab kontrolleri,
öz-sınama dahil).

## Kalan (proje sahibinde)
- 2b: yükleme anahtarını oluşturmak (komut ayrıca verildi), 2c: yedek yeri.
- İlk Play paketi, uygulama kimliği kararı ve telefon duman testi (madde 7) sonrası proje sahibinin terminalinde
  `playBundle` ile üretilir.
