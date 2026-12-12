# FAZ 4 adım 4 — Yerel kayıt ve eşleşmemiş cihaz reddi

Tarih: 12 Aralık 2026. Durum: **kod ve birim testleri tamam, cihaz testleri bekliyor.** Cihazlar şu an
erişilebilir değil; aşağıdaki "Cihazda yapılacak testler" bölümündekilerin hiçbiri henüz yapılmadı.

## Ne yapıldı
- **`protocol-spec/.../pairing/PairingRecords.kt`:** Eşleşmiş cihazlar ve bağlantı geçmişi için ortak
  kurallar (docs/protokol.md 3.5).
  - Yalnızca gizli olmayan alanlar tutulur: ad, parmak izi, eşleşme ve son bağlantı anı, isteğe bağlı mDNS
    kimliği.
  - Geçmiş en fazla 50 kayıt.
  - Bozuk veya elle değiştirilmiş dosyadan geçersiz parmak izi okunmaz.
- **TV, `tv-receiver/.../pairing/PairingStore.kt`:** DataStore 1.3.0, dosya
  `files/datastore/eslesmeler.json`. Bozuk dosya boş kayıtla değiştirilir; bu durumda kimse eşleşmiş
  sayılmaz.
- **TV, `SecureReceiver`:** Kontrol bağlantısında göndericinin parmak izi kayıtlı değilse bağlantı
  reddedilir.
  - Kayıt her bağlantıda diskten okunur, bu yüzden silinen eşleşme hemen etkili olur.
  - Kabul edilen bağlantı geçmişe yazılır.
  - Reddedilen göndericinin tam parmak izi loglanır.
- **TV, yalnız debug, `src/debug/.../pairing/DebugPairingReceiver.kt`:** Adım 5'e kadar geçici
  eşleştirme yolu (proje sahibinin 12 Aralık 2026 kararı).
  - `adb shell am broadcast` ile PAIR, UNPAIR ve LIST işlemleri.
  - `DUMP` izniyle korunuyor; yalnızca adb kabuğu ve sistem gönderebilir.
- **Telefon, `android-sender/.../pairing/PairingStore.kt`:** Parmak izi TLS'te doğrulanmış ve TV'nin
  kabul ettiği her oturumda TV kayda eklenir (yoksa) ve bağlantı geçmişe yazılır. Listede kayıtlı TV
  "(kayıtlı)" diye işaretlenir; seçilince parmak izi kayıttan gelir. İlk seferde parmak izi hâlâ elle
  girilir (A kararı, adım 5'e kadar).

## Birim testleri
| Proje | Sonuç | Yeni |
|---|---|---|
| protocol-spec | 75/75 | 10 (`PairingRecordsTest`) |
| tv-receiver | 37/37 | 6 (`PairingStoreTest`) |
| android-sender | 36/36 | 5 (`PairingStoreTest` 4, `ReceiverListTest` 1) |

Testlerin denetledikleri:
- eşleşmemiş ve şifresiz bağlantı eşleşmiş sayılmaz;
- silinen eşleşme hemen reddedilir;
- geçmiş 50 kaydı aşmaz;
- kayıt dosyasında yalnızca bilinen alanlar var (yeni alan eklenirse test kalır);
- geçersiz parmak izi eşleşmeye giremez;
- bozuk içerik DataStore'a bozulma olarak bildirilir.

**Sınırlama:** Gerçek dosyalı DataStore bu bilgisayarda (Windows JVM) test edilemiyor. DataStore geçici
dosyayı var olan dosyanın üstüne taşıyamıyor ("Unable to rename"); Android'de (Linux) bu sorun yok.
Bu yüzden depo testleri bellek içi DataStore ile, JSON okuma-yazma ise ayrıca yapıldı. **Diske yazma
cihazda doğrulanacak.**

## Release kontrolü
- `assembleRelease` ve `check` iki uygulamada da geçti.
- TV'de `checkReleaseApkSelfTest` geçti: debug APK'da 4 yasak sınıf bulundu, aralarında
  `DebugPairingReceiver` da var (dexdump ile bakıldı).
- Release APK'da `DebugPairing` hiçbir dex dosyasında geçmiyor. Manifest'te yalnızca
  `androidx.profileinstaller.ProfileInstallReceiver` var (aapt2 ile bakıldı).

## Cihazda yapılacak testler (henüz yapılmadı)
Gönderici A37 ve Galaxy Tab S10+, alıcı Grundig TV, release.

1. **Eşleşmemiş cihaz reddi:** TV verisi temizken telefon bağlanır. TV reddeder ve parmak izini loglar,
   telefon "Alıcı bu cihazla eşleşmemiş" gösterir.
2. **Debug ile eşleştirme, release ile bağlantı:**
   - TV'ye debug kurulur; PAIR ile telefonun parmak izi eklenir.
   - Aynı anahtarla imzalı release APK üstüne kurulur; kaydın korunduğu LIST ile ve bağlantıyla
     doğrulanır. LIST yalnız debug'da olduğu için kontrol bir sonraki debug kurulumunda yapılır, ya da
     bağlanabilmek yeterli kanıttır.
3. **Eşleşme silinince ret:** TV'de UNPAIR, ardından yeni bağlantı reddedilir.
4. **Telefon kaydı:** İlk doğrulanmış bağlantıdan sonra TV listede "(kayıtlı)" görünür; parmak izi alanı
   boşken seçilince parmak izi kayıttan gelir.
5. **Dosya incelemesi:** İki cihazda `run-as` (debug) ile `files/datastore/eslesmeler.json` okunur. İçinde
   yalnızca ad, parmak izi, zamanlar ve kimlik olmalı; özel anahtar, QR anahtarı veya PIN olmamalı.
   Uygulama verisindeki diğer dosyalar da listelenir.
6. **Geçmiş sınırı:** 50'den fazla bağlantıdan sonra geçmiş 50 kayıt. Birim testi var; cihazda dosyada
   sayılarak teyit edilir.
