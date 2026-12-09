# FAZ 4 adım 1 — Release APK otomatik güvenlik kontrolü

**Tarih:** 9 Aralık 2026
**Amaç:** Şifresiz debug bağlantısının ve test sinyali ekranının release APK'ya girmediğini her release
derlemesinde otomatik doğrulamak (proje sahibinin kararı; FAZ 4 kapı kriteri 1).
Cihaz testi gerekmez; tüm sonuçlar Windows'ta derleme sırasında alındı.

## Nasıl çalışır
- Kod: `build-logic/` (Java ile yazılmış Gradle eklentisi `ekranyansitma.release-apk-check`). İki uygulama
  `settings.gradle.kts` içinde `includeBuild("../build-logic")` ile kullanır.
- `checkReleaseApk`: release APK'daki tüm `classes*.dex` dosyalarının tip tablosunu okur.
  - Yasak liste elle yazılmaz: `src/debug/kotlin` altındaki üst düzey sınıflardan çıkarılır; aynı tam
    adla `src/release`'te de olanlar (`Transport`) hariç. İç sınıflar (`Ad$...`) dahil.
  - Ayrıca adında `DebugTcp`, `PlainTcp` veya `TestSignal` geçen her sınıf yasak (dosya başka klasöre
    taşınsa bile).
  - R8 açılınca (adım 9) `mapping.txt`'deki özgün sınıf adları da taranır.
  - `assembleRelease`'ten sonra kendiliğinden çalışır; yasak sınıf varsa derleme başarısız olur.
    Rapor: `app/build/reports/release-apk-check/release.txt`.
- `checkReleaseApkSelfTest`: aynı kontrolü debug APK'ya uygular ve debug sınıflarını **bulmasını**
  bekler; bulamazsa kontrol bozuk sayılır ve derleme başarısız olur.
- İkisi de `./gradlew check`'e bağlı.

## Sonuçlar

| Deneme | Gönderici | Alıcı |
|---|---|---|
| Normal release derlemesi | geçti, 0 yasak sınıf | geçti, 0 yasak sınıf |
| **Sızıntı deneyi:** debug bağlantı sınıfı geçici olarak ortak koda (`src/main`) kopyalandı | **derleme reddedildi**, 9 sınıf bulundu (`DebugTcpSender` ve iç sınıfları) | **derleme reddedildi**, 7 sınıf bulundu (`DebugTcpReceiver` ve iç sınıfları) |
| Kopya silindikten sonra | geçti | geçti |
| Öz-sınama (debug APK) | 12 yasak sınıf bulundu (`TestSignalActivity`, `DebugTcpSender` ve iç sınıfları) | 7 yasak sınıf bulundu |
| `./gradlew check` (lint + birim testleri + iki kontrol) | başarılı | başarılı |

Birim testleri (`build-logic`, 10 test, hepsi geçti): dex tip tablosu okuma (çok baytlı uzunluk, birden
çok dex dosyası, bozuk dosya reddi), yasak listenin debug/release kaynaklarından çıkarılması, iç sınıflar,
benzer adlı sınıfın yanlışlıkla yasaklanmaması, sahte release APK'ya konan debug sınıfının yakalanması.

## Karşılaşılan sorun
İlk deneme Gradle betiği (`.kts`) olarak yazıldı; Android lint, release derlemesinde betikteki sınıf
tanımını analiz ederken kendi hatasıyla çöktü (`findFirCompiledSymbol only works on compiled declarations`,
"this is a bug in lint"). Kontrol derlenen bir Java eklentisine taşınınca sorun kalmadı.
