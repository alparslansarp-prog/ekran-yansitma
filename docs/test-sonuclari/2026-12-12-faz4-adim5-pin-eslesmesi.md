# FAZ 4 adım 5: PIN ile eşleşme

Tarih: 12 Aralık 2026. Durum: **tamam.** Kod, birim testleri ve cihaz testleri bitti. Kamera izninin
*reddedildiği* durumdaki deneme adım 6'da yapılacak (aşağıda "Kamera izni").

## Ne yapıldı
Protokol v1.0.3, bölüm 3.3.

- **`protocol-spec/.../pairing/PinGate.kt`:** Alıcının PIN durumu.
  - PIN yalnızca bellekte tutulur ve 5 dk geçerlidir.
  - 3 yanlıştan sonra yeni PIN üretilir; doğru denemeden sonra PIN silinir.
  - Aynı anda tek eşleşme denemesi yapılabilir.
- **`protocol-spec/.../pairing/PinExchange.kt`:** J-PAKE turlarının kontrol kanalındaki sırası. İki
  uygulama da bunu kullanıyor.
- **TV:**
  - `StreamServer`: Eşleşmemiş TLS göndericisi `pair_request(pin)` gönderirse PIN akışı başlar. İstek
    için 10 sn, PIN girişi için en fazla 2 dk beklenir. Şifresiz (debug) bağlantıda eşleşme hiç önerilmez.
  - `SecureReceiver`: Başarılı eşleşmede gönderici kaydedilir. PIN hiçbir loga yazılmaz.
  - Ekranda PIN paneli: istekte bulunan cihazın adı, PIN ve 1. yanlıştan sonra kalan deneme.
- **Telefon:**
  - `PinPairingClient`: Eşleşme bağlantısını açar. Yalnızca bu bağlantıda TV'nin her sertifikası kabul
    edilir; güven J-PAKE onayından gelir, çünkü onaya iki tarafın TLS'te gördüğü parmak izleri katılıyor.
  - `PinPairingController`: Ekran akışı. Yanlış PIN'de ve yeni PIN'de kendiliğinden yeniden bağlanır.
  - Listede eşleşmemiş TV "(eşleşmek için dokunun)" diye görünür ve dokununca PIN penceresi açılır.
    Başarıda TV kaydedilir, hedef kayıtlı parmak iziyle dolar.
- **Telefon kaydı:** Yeni TV artık yalnızca eşleşmeyle eklenir. Adım 4'teki geçici "ilk doğrulanmış
  bağlantı eşleşme sayılır" kuralı (A kararı) bitti; parmak izini elle girmeye gerek kalmadı.
- `DebugPairingReceiver` (yalnız debug, adb ile) test kolaylığı için duruyor. Release'te olmadığını otomatik
  kontrol doğruluyor.

## Birim testleri
| Proje | Sonuç | Yeni |
|---|---|---|
| protocol-spec | 86/86 | 11: `PinGateTest` 6; `PinExchangeTest` 5, gerçek TLS 1.3 üzerinde |
| tv-receiver | 38/38 | 1: şifresiz bağlantıda eşleşme başlamaz |
| android-sender | 45/45 | 9: `PinPairingControllerTest` 8, `PairingStoreTest` 1 |

Testlerin denetledikleri:
- doğru PIN eşleşir ve iki tarafa doğru parmak izleri kaydedilir;
- yanlış PIN reddedilir ve kalan hak bildirilir; 3. yanlışta PIN yenilenir; eski PIN artık geçmez, yenisi
  geçer;
- parmak izi uyuşmazlığı (araya giren uç) doğru PIN'le de reddedilir;
- meşgul durumu;
- PIN girişi uzun sürüp bağlantı koparsa yeniden bağlanılır;
- kayıt hata verirse eşleşmiş sayılmaz.

`assembleRelease` ve `check` iki uygulamada da geçti (release APK kontrolü dahil).

**Testte bulunan:** Java'nın TLS 1.3 uygulaması soketi kapatırken karşı tarafın kapanış bildirimini okuma
zaman aşımına kadar bekliyor. TV, eşleşmeden sonra kapatmadan önce zaman aşımını 1 sn'ye indiriyor; böylece
bağlantı iş parçacığı uzun süre bloklanmıyor.

## Cihaz testleri (12 Aralık 2026)
- Gönderici: Galaxy A37 5G (SM-A376B, Android 17) ve Galaxy Tab S10+ (SM-X820, Android 16).
- Alıcı: Grundig Google TV UHD+ (Android 14).
- Hepsi release. Ağ: ofis Wi-Fi'ı, 5 GHz (5320 MHz), üç cihaz aynı erişim noktasında.
- Başlangıç: TV'deki eski eşleşmeler silindi, telefon ve tabletin uygulama verisi temizlendi. Bu yüzden
  Keystore'daki TLS kimlikleri de yenilendi.
- TV'deki PIN, ekran ağacından (uiautomator) okundu, loglardan değil.

| # | Test | Cihaz | Sonuç |
|---|---|---|---|
| 1 | Eşleşme isteği | A37 | **Geçti.** Eşleşmemiş TV'ye dokununca telefonda PIN penceresi açıldı. TV "SM-A376B eşleşmek istiyor" yazıp 6 haneli PIN'i gösterdi. |
| 2 | Yanlış PIN, 3 yanlışta yenileme | A37 | **Geçti.** 1. ve 2. yanlışta telefon "PIN yanlış. Kalan deneme: 2" ve "1" gösterdi; TV aynı PIN'le aynı kalan hakkı gösterdi. 3. yanlışta telefon "3 kez yanlış girildi. TV'de yeni bir PIN gösteriliyor" dedi, TV'deki PIN değişti. İki ayrı koşuda tekrarlandı. |
| 3 | Yenilemeden sonra eski PIN | A37 | **Geçti.** Eski PIN reddedildi ("Kalan deneme: 2", yani yeni PIN'in 1. denemesi sayıldı). Yeni PIN'le "Eşleşti" geldi ve TV'deki PIN paneli kayboldu. |
| 4 | Eşleşmeden sonra yansıtma | A37 | **Geçti.** TV telefonu kabul etti ("Eslesmis gonderici kabul edildi"); görüntü ve ses oturumu açıldı. Telefon listede TV'yi "(kayıtlı)" gösteriyor. |
| 5 | Tablet: eşleşme + yansıtma + ses | Tab S10+ | **Geçti.** Bir yanlış PIN (kalan 2), ardından doğru PIN ile eşleşti. 60 sn Film ölçümü: ses kesintisi 0, ses parçası 3.451, görüntü toplam medyan 204 ms. |
| 6 | Uygulama verisinde PIN yok | TV, A37 | **Geçti.** İki cihazda tüm dosyalar listelendi ve TV'de gösterilmiş iki gerçek PIN arandı: hiçbir dosyada yok. Kayıt dosyalarında yalnız bilinen alanlar var. TV verisi testler boyunca silinmediği için TV'deki arama anlamlı. Telefonun verisi testler arasında temizlendi, oradaki arama daha zayıf bir kanıt. |
| 7 | Kamera izni | A37, Tab S10+ | **Kısmen.** Uygulama kamera iznini hiç istemiyor (`dumpsys package`: CAMERA yok), PIN yolu kameraya hiç dokunmuyor ve iki cihazda çalıştı. İznin *reddedildiği* durum ancak QR (adım 6) CAMERA iznini ekleyince denenebilir; orada yapılacak. |

**Süre:** Telefonda ölçülen J-PAKE alışverişi (TV'deki hesap dahil, PIN gönderildikten sonuca kadar)
296–526 ms, 7 deneme. Tablette 324 ve 371 ms. Kullanıcının bekleyeceği süre bunun yanında önemsiz.

**Testler sırasında görülen:** İki koşuda cihazlara elle de dokunuldu; proje sahibi aynı anda elle de
deniyordu. Telefon logunda insan dokunuşu (~100 ms basma) ve ardından pencerenin kapanması görülüyor. Bu
koşularda doğru PIN elle girildi ve eşleşme oldu. Otomatik betiğin kendi denemesi ayrıca, kimse dokunmadan
tekrarlandı ve beklendiği gibi çıktı (test 2 ve 3).

## Kapsam dışı, sonraki adımlar
- Eşleşmeyi TV'de veya telefonda arayüzden silme: adım 9 (telefon) ve FAZ 5 (TV). Şimdilik TV'de yalnız debug
  komutu var.
- TV eşleşmeyi silmiş ama telefonda kayıt varsa telefon "eşleşmemiş" hatası gösteriyor; yeniden PIN akışı
  önermiyor. Adım 9'a not edildi.
- Kaba kuvvet: her denemede tek tahmin, PIN başına 3 deneme. Üst üste yenilenen PIN'lerle uzun süreli
  deneme yine de mümkün (her deneme yeni bir TLS bağlantısı ve ekranda görünen PIN demek). Bekleme süresi
  (geri çekilme) eklemek FAZ 8 güvenlik incelemesine not edildi.
