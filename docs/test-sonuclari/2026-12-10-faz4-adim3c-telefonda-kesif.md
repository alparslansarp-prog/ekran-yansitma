# FAZ 4 adım 3c: Telefonda keşif (TV listesi) ve Android 17 yerel ağ izni

Tarih: 10 Aralık 2026. **Gönderici:** Galaxy A37 (SM-A376B, Android 17 / API 37), **release** APK
(hedef API 36). **Alıcı:** Grundig Google TV UHD+ (Android 14), release APK. Aynı Wi-Fi, 5 GHz.
Tablet bu testte kullanılmadı.

## Ne yapıldı
- `android-sender/.../discovery/ReceiverBrowser.kt`: `NsdManager` ile `_ekranyansit._tcp` arama ve adres
  çözme (Android 14+ `registerServiceInfoCallback`, daha eskide sırayla `resolveService`). Arama yalnızca
  uygulama öndeyken çalışır.
- `android-sender/.../discovery/ReceiverList.kt`: liste kuralları (IPv4 seçimi, güncelleme, kaybolma,
  hedef metni), birim testli.
- Ana ekranda "Ağdaki TV'ler": dokununca adres alanı `IP:port#` olarak dolar; parmak izi alandaki haliyle
  korunur (A kararı: parmak izi adım 5'e kadar elle; keşif yayınında parmak izi yok).
- Android 13 ve altı yolu (`resolveService`) derleniyor ama **hiçbir cihazda denenmedi** (A37 ve tablet 14+).

## Sonuçlar
| Kontrol | Sonuç |
|---|---|
| Birim testleri | Telefon 21/21 (yeni `ReceiverListTest` 5), release kontrolü geçti |
| Arama başlangıcından TV'nin listelenmesine | 0,6 sn; "Oturma Odası • 192.168.16.130" (TXT `n` ile, kimlik eki görünmüyor) |
| Listeden seçme | Alan `192.168.16.130:47801#207b…620c` oldu (port keşiften) |
| Seçilen TV'ye yansıtma | TLS 1.3 (el sıkışma 36–38 ms), oturum açıldı, medya bağlandı |
| Kullanıcı durdurunca | TV: "Gönderici oturumu kapattı: kullanıcı durdurdu" (bkz. aşağıdaki yarış düzeltmesi) |
| TV uygulaması kapatılınca | ~0,4 sn içinde listeden düştü |
| TV uygulaması açılınca | ~1,3 sn içinde listede yeniden göründü |
| Telefon uygulaması arka planda | Arama durdu; öne gelince yeniden başladı ve TV hemen bulundu |
| Çökme | Yok (crash logu boş) |

Süreler bilgisayar saatiyle verilen komut ile telefon logu arasındadır; telefon saati bilgisayardan
3,35 sn (±0,05) geride ölçüldü ve düzeltildi.

## Android 17 yerel ağ izni (cihazda doğrulandı)
- Uygulama `ACCESS_LOCAL_NETWORK` iznini manifestte **bildirmiyor**. Android 17, hedefi API 36 olan
  uygulamaya bu izni kendiliğinden eklemiş ve vermiş: `dumpsys package` →
  `ACCESS_LOCAL_NETWORK: granted=true, flags=[REVOKE_WHEN_REQUESTED|USER_SENSITIVE_WHEN_GRANTED|…]`.
- Keşif, adres çözme ve TLS bağlantısı **hiçbir izin penceresi açılmadan** çalıştı.
- `REVOKE_WHEN_REQUESTED` bayrağı, uygulama hedef API 37'ye çıkıp izni kendisi istediğinde bu otomatik
  iznin geri alınıp kullanıcıya sorulacağını gösteriyor. Hedef API 37'de izinsiz davranış henüz
  denenmedi (yapılacaklar listesinde).

## Bu adımda bulunan ve düzeltilen ayrı hata
`StreamClientTest` "kapatınca alıcıya stop gider" bir koşuda başarısız oldu. Neden: kullanıcı durdurunca
`close()` `stop`'u ayrı iş parçacığında yazarken medya iş parçacığı da kontrol soketini kapatıyordu;
önce davranırsa `stop` alıcıya gitmiyordu (adım 2'den beri vardı). Düzeltildi (commit fb7c23b); test
5/5 koşuda geçti, cihazda da TV "kullanıcı durdurdu" yazdı.
