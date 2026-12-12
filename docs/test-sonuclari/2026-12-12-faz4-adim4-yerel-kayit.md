# FAZ 4 adım 4 — Yerel kayıt ve eşleşmemiş cihaz reddi

Tarih: 12 Aralık 2026. Durum: **tamam.** Kod ve birim testleri sabah, cihaz testlerinin altısı öğleden
sonra yapıldı ve hepsi geçti (bölüm "Cihaz testleri").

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
Bu yüzden depo testleri bellek içi DataStore ile, JSON okuma-yazma ise ayrıca yapıldı. Diske yazma
cihazda doğrulandı (cihaz testi 5 ve 6).

## Release kontrolü
- `assembleRelease` ve `check` iki uygulamada da geçti.
- TV'de `checkReleaseApkSelfTest` geçti: debug APK'da 4 yasak sınıf bulundu, aralarında
  `DebugPairingReceiver` da var (dexdump ile bakıldı).
- Release APK'da `DebugPairing` hiçbir dex dosyasında geçmiyor. Manifest'te yalnızca
  `androidx.profileinstaller.ProfileInstallReceiver` var (aapt2 ile bakıldı).

## Cihaz testleri (12 Aralık 2026)
- Göndericiler: Galaxy A37 5G (SM-A376B, Android 17) ve Galaxy Tab S10+ (SM-X820, Android 16).
- Alıcı: Grundig Google TV UHD+ (Android 14).
- Hepsi release. Eşleştirme için TV'ye geçici olarak debug kuruldu, ardından aynı anahtarla imzalı release
  üstüne kuruldu.
- Ağ: ofis Wi-Fi'ı, 5 GHz (5320 MHz), üç cihaz aynı erişim noktasında.

| # | Test | Cihaz | Sonuç |
|---|---|---|---|
| 1 | Eşleşmemiş cihaz reddi | A37, Tab S10+ | **Geçti.** TV kaydı boşken (LIST: 0 cihaz, dosya yok) iki cihaz da TLS el sıkışmasından sonra reddedildi. TV tam parmak izini logladı, gönderici "Alıcı bu cihazla eşleşmemiş" gösterdi. |
| 2 | Debug ile eşleştir, release ile bağlan | A37, Tab S10+ | **Geçti.** PAIR → release kurulumu → bağlantı kabul edildi ("Eslesmis gonderici kabul edildi"), yansıtma başladı. Kayıt release kurulumundan sonra korundu. |
| 3 | Eşleşme silinince ret | A37 | **Geçti.** UNPAIR'den sonra aynı telefon reddedildi. Geçmiş kayıtları (5) silinmedi; tasarım gereği. |
| 4 | Gönderici kaydı | A37, Tab S10+ | **Geçti.** İlk doğrulanmış bağlantıdan sonra TV listede "Oturma Odası • 192.168.16.130 (kayıtlı)". A37'de hedef alanında yalnız IP bırakılıp TV seçilince parmak izi kayıttan geldi. |
| 5 | Dosya incelemesi | A37, TV | **Geçti.** Aşağıda. |
| 6 | Geçmiş sınırı | A37, TV | **Geçti.** TV'de 54, telefonda 58 kabul edilmiş bağlantıdan sonra iki dosyada da geçmiş tam 50 kayıt; en eski kayıtlar düşmüş (ilk kayıt 11:14'ten 11:53'e kaydı). Dosya boyutu 6,3 KB (TV), 6,5 KB (telefon). |

**Test 5, uygulama verisindeki dosyaların hepsi** (`run-as` ile, debug kurulumunda):
- TV:
  - `files/datastore/eslesmeler.json`: cihaz adı, parmak izi, `pairedAtMs`, `lastConnectedMs`, geçmiş
    (ad, parmak izi, `atMs`).
  - `shared_prefs/discovery.xml`: yalnızca `receiver_id` (mDNS kimliği, UUID).
  - `files/profileInstalled`, `profileinstaller_…dat`, `cache/oat_primary/…/base.art`: derleme/profil
    dosyaları.
- Telefon:
  - `files/datastore/eslesmeler.json`: TV adı, parmak izi, tarihler, `id` (TV'nin mDNS kimliği), geçmiş.
  - `shared_prefs/sender.xml`: oynatma modu ve hedef (`IP:port#TV parmak izi`).
  - `shared_prefs/android.app.ActivityThread.IDS.xml`: sistem sayacı.
  - Profil dosyaları.
- İki cihazda da özel anahtar, QR anahtarı veya PIN yok. TLS özel anahtarları Android Keystore'da duruyor,
  uygulama klasöründe değil. PIN ve QR henüz yok (adım 5 ve 6); o adımlarda bu inceleme tekrarlanacak.
- Geçmişte yalnız TV'nin kabul ettiği bağlantılar var. TV'de ses ölçümü sırasında yalnız kilitli eski sürüm
  kuruluyken yapılan bağlantılar kayıtlı değil (o sürüm kayıt tutmuyor). Telefon ise her doğrulanmış
  bağlantıyı kaydetti; bu doğru.

**Testler sırasında görülenler:**
- **Modem bulgusu:** Ofis modemi 2,4 GHz ve 5 GHz istemcileri arasında trafik geçirmiyor. Test sırasında
  telefon kendiliğinden 2,4 GHz'e geçti; TV listede görünmeye devam etti ama bağlantı "No route to host"
  ile kurulamadı. Wi-Fi kapatılıp açılınca 5 GHz'e döndü ve sorun geçti. `docs/yapilacaklar.md`'ye
  yazıldı (adım 9 mesajı, FAZ 8 2,4 GHz testi).
- **Mesaj tutarsızlığı:** Eşleşmemiş cihazda gönderici "kalıcı hata" logluyor ama ekranda "2 sn sonra
  yeniden denenecek" yazıyor. Yakalama da sürüyor. Adım 9'a not edildi.
- **Tablet:** İlk çalıştırmada bildirim izni soruldu (Android 13+). İzin verildikten sonra paylaşım penceresi
  açıldı. Reddedilince ne olduğu adım 9'da denenecek.

**Kapsam dışı (sonraki adımlar):** Gerçek eşleşme yolu (PIN, QR) adım 5–6'da. Bağlantı sürerken TV'de
eşleşme silinirse açık oturumun kesilmesi bu adımda yok; kontrol yalnız yeni bağlantıda yapılıyor.
