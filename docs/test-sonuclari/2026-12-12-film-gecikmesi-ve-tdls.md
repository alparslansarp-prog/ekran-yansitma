# Film gecikmesinin tırmanması ve telefonun Wi-Fi sonrası ulaşılamaması (12 Aralık 2026)

Durum: **iki sorunun da nedeni bulundu ve giderildi.** Alıcı **tablet**; Grundig TV'de henüz doğrulanmadı.

- Gönderici: Galaxy A37 (SM-A376B, Android 17), release.
- Alıcı: Galaxy Tab S10+ (SM-X820, Android 16), tv-receiver release. Buradaki gecikmeler TV gecikmesi değildir.
- Ağ: ev modemi, iki cihaz aynı 5 GHz erişim noktasında (5180 MHz).
- İçerik: sürekli kaydırılan ekran (durağan ekran bu sorunları göstermiyor).

## 1. Film modunda gecikme neden tırmanıyordu?

**Neden:** tabletin Opus kod çözücüsü (`c2.android.opus.decoder`) ses zamanını bizim verdiğimiz damgadan değil, çözdüğü örnekleri sayarak üretiyor. Ağ takılınca gönderici bayat ses parçasını atıyor. Kod çözücü bu boşluğu bilmediği için her atılan parça, çıkıştaki zamanı 20 ms geri bırakıyordu.
- Film modu görüntüyü sese göre bekletir. Ses "geç kalmış" göründükçe tampon, dolayısıyla görüntü gecikmesi büyüyordu ve geri dönmüyordu.
- Kanıt: sesin ağdan varış gecikmesi ~74 ms'de sabitken zamanlayıcı aynı parçaları 90 → 177 ms geç görüyordu. Eski kayıtta 11 atılan parça × 20 ms = 220 ms; açıklanamayan büyüme 213 ms.
- Aynı hata gizli bir ses-görüntü kaymasına da yol açıyordu; ölçüm de yanlış zamanı kullandığı için "A/V farkı" küçük görünüyordu.

**Düzeltme** (`8cec1fc`): `tv-receiver/.../stream/InputPtsQueue.kt` kod çözücüye giren gerçek zamanları sırayla saklar; `AudioPlayer` çıkışta bunları kullanır. Sapma `kod-cozucu-sapmasi` olarak loglanır. 3 birim testi.

### Ölçüm (Film modu)

| Koşu | Medyan | p95 | En yüksek | Sonda |
|---|---|---|---|---|
| 10 dk sürekli kaydırma | 169,5 ms | 322 ms | 356 ms | tırmanma yok |
| Wi-Fi kapat-aç sonrası 6 dk | 161,7 ms | 296,7 ms | 309 ms | ~154 ms |

- Gecikme **sürekli sabit değil**: ağ takılınca tampon bilerek ~300 ms'ye büyüyor ve ~1 dk içinde ~150–165 ms'ye iniyor. Bu tasarlanan davranış. Giderilen sorun, geri inmeden tırmanmasıydı (önceden 75 sn'de 450–565 ms).
- 10 dk koşusunun sonunda kod çözücü 106 ms sapmıştı; gecikmeye etkisi olmadı.
- 10 dk'da 29 kısa ses kesintisi (tampon boşalması) sayıldı. Kulakla dinleme yapılmadı; ofis listesindeki dinleme testinde bakılacak.

## 2. Telefon Wi-Fi'ye dönünce neden alıcıya ulaşamıyordu?

**Önceki yargım yanlıştı.** Adım 7 raporunda "sorun ofis modemi ile A37'nin birlikteliği" demiştim. Kaydırılan içerikle aynı kopukluk ev modeminde de oluştu (2/2). Evdeki önceki 8/8 geçen koşular durağan ekranla, az trafikle yapılmıştı.

**Neden: TDLS.** Aynı erişim noktasındaki iki cihaz arasında yoğun trafik olunca Wi-Fi yongası modemi atlayan doğrudan bir bağlantı (TDLS) kuruyor. Telefonun Wi-Fi'si kapanınca tablet bu bağlantıyı açık sanıyor ve telefona giden paketleri artık var olmayan yola göndermeyi sürdürüyor.

Kanıtlar:
- Tablet, oturum başında telefonun adresi için `TDLS: Creating peer entry` logladı.
- Kopukken yalnız telefon ↔ tablet tekli (unicast) trafiği geçmiyordu. Yayın trafiği ve iki cihazın modem ve PC ile trafiği normaldi.
- Kendi haline bırakılınca 4 dk'dan uzun, bir koşuda 7,5 dk sürdü.

**Düzeltme** (`98f6d35`): `tv-receiver/.../stream/TdlsCleaner.kt`. Gönderici ayrılınca alıcı, Android'in `WifiManager.setTdlsEnabled(adres, false)` çağrısıyla o cihazla doğrudan bağlantıyı bozar. Ek izin ve kütüphane gerekmedi.

### Karşılaştırma (Wi-Fi 10 sn kapalı, sırayla eski ve yeni alıcı)

| Alıcı sürümü | Kendiliğinden bağlandı | IPv4 sonrası süre |
|---|---|---|
| Düzeltmesiz | 1/6 | — |
| Düzeltmeli | **6/6** | 0,18–0,22 sn |

Kanıtlanmayanlar:
- Ofisteki kopukluğun da TDLS'ten geldiği. Belirtiler aynı (yalnız kablosuz iki cihaz arası, karşı cihaz yeniden bağlanınca düzeliyor), ama ofiste bu kayıtlara bakılmadı.
- Grundig TV'nin TDLS kullanıp kullanmadığı ve düzeltmenin orada çalıştığı. Ofis listesine eklendi.
- Evde bir kez görülen ~40 sn'lik ping/ARP kaybının nedeni.

## Birim testleri
tv-receiver 54/54 geçti; `assembleRelease` ve release kontrolü geçti.
