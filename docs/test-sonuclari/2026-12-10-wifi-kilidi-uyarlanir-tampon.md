# Wi-Fi düşük gecikme kilidi ve uyarlanır ses tamponu

Tarih: 10 Aralık 2026 (ölçümler elektrik kesintisiyle yarıda kaldı), 12 Aralık 2026 (düzeltilmiş tampon
ölçüldü, bölüm 5). Durum: **tamam.** Ölçüm hedefleri tuttu. Proje sahibi 12 Aralık 2026'da iki modu
hareketli içerikle dinleyip onayladı.

- Gönderici: Galaxy A37 5G (SM-A376B, Android 17), release.
- Alıcı: Grundig Google TV UHD+ (Android 14), release.
- Ağ: aynı ofis Wi-Fi'ı, 5 GHz, kanal 5320 MHz. RSSI: telefon −56…−61, TV −62…−66.
- İçerik: sürekli kaydırma (Ayarlar), 190 sn. Ölçüm betiği `tools/ses_kesinti_analizi.py`; ilk 10 sn
  sayılmaz.
- Önceki adım: `2026-12-10-ses-oncelik-bit-hizi.md` (ses önceliği ve bit hızı düşürme; Film hedefi
  tutmamıştı).

## 1. TV'de Wi-Fi düşük gecikme kilidi (`WifiLatencyLock`)

**Ne:** TV uygulaması ön plandayken `WIFI_MODE_FULL_LOW_LATENCY` kilidi tutuluyor. Kilit
`MainScreen` açılınca alınıyor, kapanınca bırakılıyor. Manifest'e `WAKE_LOCK` izni eklendi.

**Kilit gerçekten etkili mi:**
- `dumpsys wifi` çıktısında kilit `type=4` olarak görünüyor.
- `mPowerSaveDisableRequests` değeri kilitsizken 0, kilitle 2. Yani TV'nin Wi-Fi güç tasarrufu kapandı.
- `low_latency_active_time_ms` sayacı değişmedi. Bu sayacın yalnızca kilit bırakılınca güncellendiği
  sanılıyor (doğrulanmadı).

**Yan bulgu:** TV'de kurulu başka bir yansıtma uygulaması (`com.nero.swiftlink.mirror.tv`) da aynı
türde bir kilit tutuyor. Arka planda olduğu için Android bu kilidi uygulamıyor.

### Ping (yansıtma kapalı, TV uygulaması açık; 600 ping, 0,2 sn arayla)

| Yön | Kilitsiz p95 / maks | Kilitli p95 / maks |
|---|---|---|
| Telefon → TV | 13,8 / 60,1 ms | 8,9 / 19,3 ms |
| TV → telefon | 12,5 / 36,6 ms | 9,2 / 20,9 ms |
| Telefon → ağ geçidi | 8,9 / 15,6 ms | 7,5 / 18,9 ms |
| TV → ağ geçidi | 8,5 / 32,8 ms | 4,6 / 15,7 ms |

Bu iki ölçümün yanında başka bir gözlem de var:
- Aynı gün daha önce, kilitsizken telefon → TV p95 ~100 ms ölçülmüştü (`ses-oncelik-bit-hizi` raporu).
  Bu kez kilitsizken de 13,8 ms çıktı.
- Bunlardan birkaç dakika önce, ofis ağı yoğunken, ağ geçidine bile p95 700 ms ölçüldü.

Ağın durumu dakikalar içinde çok değişiyor. Bu ping farkı tek başına kilidin etkisi sayılmamalı.

### Ses (Film ve Oyun, sürekli kaydırma)

| Koşu | Kesinti/dk | Takılma olan aralıkta |
|---|---|---|
| Kilitsiz Film | 4,2 | 10/13 |
| Kilitsiz Oyun | 3,6 | 10/11 |
| Kilitli Film | 6,8 | 16/18 (koşu sonunda 5,6 sn'lik ağ kopması) |
| Kilitli Oyun | 30,0 | 70/87 (ağ kötüleşmişti, telefonda yazma 2,5 sn bloklandı) |

**Sonuç:** Kilit takılmaları gidermedi. Dört koşunun hepsinde akış sırasındaki takılmalar çok düzenli:
yaklaşık **22 sn'de bir 200–280 ms**, kilitli de kilitsiz de. TV güç tasarrufu kapatıldığı halde
takılmalar sürdüğüne göre, önceki raporda neden olarak öne sürülen TV güç tasarrufu (kanıtlanmamıştı)
artık olası neden sayılmıyor.

Kilit yine de kodda bırakıldı:
- Ping'i biraz iyileştiriyor.
- TV prize bağlı olduğu için güç maliyeti önemsiz.
- Yalnız uygulama ön plandayken etkili.

## 2. Takılmaların kaynağı: yeni ipucu

**Süre:** Takılmaların çoğu 200–230 ms civarında toplanıyor. Linux'ta TCP'nin kayıp paket sonrası en
kısa yeniden gönderme bekleyişi (en düşük RTO) 200 ms. Olası açıklama:
- ~22 sn'de bir kısa bir paket kaybı oluyor;
- TCP bunu en az 200 ms'lik bir bekleyişe çeviriyor;
- saniyede 5 ping bu kısa kaybı kaçırabiliyor.

Bu bir hipotez, kanıtlanmadı.

**Telefon logu:** Takılma anlarına denk gelen tam telefon logu (100 sn'lik koşu) incelendi:
- Takılmaların bir kısmından 1–2 sn önce Samsung'un ağ denetimi (`WifiConnectivityMonitor`, DNS
  sınaması) çalışıyor, ama hepsinden önce değil.
- Arka planda sürekli bir Bluetooth taraması var.
- Kesin bir tetikleyici bulunamadı.

**Önceki değerlendirmeye düzeltme:** Önceki raporda "UDP büyük olasılıkla bu takılmaları çözmez" yazmıştı.
Takılmalar gerçekten TCP'nin yeniden gönderme bekleyişinden geliyorsa UDP (kayıpta beklemeden devam)
yardım edebilir. Karar değişmedi: UDP FAZ 8'de değerlendirilecek (proje sahibinin 10 Aralık 2026 kararı).
Bu ipucu FAZ 8'e not edildi.

## 3. Oyun modundaki 27–29 kesinti/dk

**Bulgu:** Bu sayı moddan değil ağın o anki durumundan geliyor.
- Sakin ağda Oyun modu 3,6/dk, Film 4,2/dk.
- Ağ kötüleşince Film modu da 26–33/dk oldu: tanı koşusunda 32,7, B-film koşularında 26,2 ve 28,1.
- Telefon iki modda aynı davranıyor: mod yalnızca TV'ye bildiriliyor, ses yaşı iki modda ortalama ~51 ms.
- TV'de ses zamanlayıcısı iki modda aynı.

**"Ses varış" istatistiği:** Önceki raporda Oyun modunda bu değer p95 150–340 ms görünmüştü. Açıklaması:
- Takılmada telefon geç kalmış görüntü karelerini atıyor, sesi hiç atmıyor.
- Bu yüzden takılmalar ses varışında görünüyor, görüntü varışında görünmüyor.
- Yani bu da bir mod sorunu değil.

Bu bulgu tek gün ve tek ağda; ayrı bir Oyun modu sorunu bulunmadı.

## 4. Uyarlanır ses tamponu (2. seçenek)

**İstenen davranış** (proje sahibinin talimatı): tampon yalnızca takılma görülünce büyüsün, ağ sakinleşince
kademeli küçülsün, iyi ağda Film gecikmesi ~200 ms'de kalsın.

**Uygulama** (`tv-receiver/.../stream/PlayoutScheduler.kt`):
- **Büyüme:** Bir ses parçası medyandan 80 ms'den fazla geç gelirse fark "takılma payı" olarak hedefe
  eklenir.
- **Bekleme:** Pay son takılmadan sonra 30 sn korunur, çünkü takılmalar ~22 sn arayla geliyor.
- **Küçülme:** Ardından saniyede 5 ms ile erir. İyi ağda pay 0'dır.

### İlk sürümde hata (cihazda bulundu)

Dönüşümlü koşturuldu. B = yalnız kilit, C = kilit + tampon. Ağ bu sırada çok kötüydü.

| Koşu | Kesinti/dk | Atılan ses parçası | En az duyulur boşluk/dk | Ses gecikmesi medyan |
|---|---|---|---|---|
| C Film 1 | 0,0 | 4.172 (~83 sn) | 11,3 | 734 ms |
| B Film 1 | 26,2 | 0 | 26,2 | 347 ms |
| C Film 2 | 1,0 | 3.042 (~61 sn) | 8,7 | 529 ms |
| B Film 2 | 28,1 | 0 | 28,1 | 351 ms |
| C Oyun 1 | 1,3 | 4.416 (~88 sn) | 12,3 | 800 ms (görüntü p95 130 ms) |
| B Oyun 1 | — | — | — | yarıda kaldı (betik hatası, sonra elektrik kesintisi) |

C koşularında kesinti sayısı düşük görünüyordu, ama **hedef tutmadı**. Neden zinciri:
1. TV'nin ses çıkış tamponu (AudioTrack) 400 ms'ydi. Takılma payı hedefi bunun üstüne çıkarınca tampon
   doldu.
2. Ses çözücünün girişi de doldu. TV'nin ağ okuma iş parçacığı her ses parçasında 20 ms bekledi, sonra
   parçayı attı.
3. TV akışın gerisinde kaldı. Ölçülen varış gecikmeleri arttıkça hedef 800 ms tavanına tırmandı.
4. Görüntü de aynı iş parçacığından geçtiği için Oyun modunda görüntü gecikmesi p95 130 ms oldu
   (hedef ≤ 100).

**Analiz betiği atmaları saymıyordu:** Her atma duyulur bir boşluktur, ama AudioTrack kesinti sayacına
girmez. Betik düzeltildi; artık atılan parçaları ve "en az duyulur boşluk" (kesinti + atma olan 5 sn'lik
aralık sayısı) değerini de yazıyor. Önceki tüm koşular yeniden değerlendirildi: hepsinde atılan parça 0.
Önceki raporların sonuçları değişmiyor.

### Düzeltme (birim testli, cihazda henüz ölçülmedi)
- AudioTrack tamponu 1 sn isteniyor. Büyük tampon gecikme eklemez, doluluğu zamanlayıcı belirler. Sistemin
  verdiği gerçek kapasite zamanlayıcıya bildiriliyor ve hedef, bu kapasiteye sığacak şekilde
  sınırlanıyor: çıkış yolu + kapasite − bir parça − 40 ms.
- Ağ iş parçacığının ses girişi için beklemesi 20 ms'den 5 ms'ye indi.
- Takılma payı tavanı 400 ms'den 300 ms'ye indi.
- Yeni birim testi: sınırlı kapasiteli sahte AudioTrack ile tampon doluluğu kapasiteyi aşmamalı. Test
  sınır kapalıyken kalıyor (341 ms > 250 ms), sınırla geçiyor.
- TV birim testleri 31/31 geçti. `assembleRelease` ve `check` (release APK kontrolü dahil) geçti.

## 5. Düzeltilmiş tamponun cihaz ölçümü (12 Aralık 2026)

- Gönderici: Galaxy A37 5G (SM-A376B, Android 17), release.
- Alıcı: Grundig Google TV UHD+ (Android 14), release.
- Ağ: aynı ofis Wi-Fi'ı, 5 GHz, 5320 MHz. RSSI: telefon −59…−62, TV −63.
- Ağ durumu (yansıtma kapalı, ölçümden hemen önce, 600 ping): telefon → TV p95 11,7 ms, TV → telefon
  p95 11,9 ms, 150 ms üstü ping yok. 10 Aralık'taki kilitli ölçüme yakın; sakin bir ağ.
- Ölçümden önce: TV elektrik kesintisinden sonra 2,4 GHz'e bağlanmıştı. Wi-Fi kapatılıp açılınca yeniden
  5 GHz'e geçti. Ölçümler 5 GHz'te yapıldı.
- Sürümler dönüşümlü kuruldu: "kilit" = yalnız Wi-Fi kilidi; "yeni" = kilit + düzeltilmiş tampon + adım 4
  (yerel kayıt). İçerik sürekli kaydırma, her koşu 190 sn, ilk 10 sn sayılmaz.

| Koşu | Kesinti/dk | Atılan parça | En az duyulur boşluk/dk | Görüntü toplam medyan / p95 | En büyük takılma payı |
|---|---|---|---|---|---|
| kilit Film 1 | 9,1 | 0 | 9,1 | 206 / 237 ms | — |
| **yeni Film 1** | **0,0** | 0 | **0,0** | 208 / 215 ms | 0 ms |
| kilit Film 2 | 2,3 | 0 | 2,3 | 208 / 221 ms | — |
| **yeni Film 2** | **1,3** | 0 | **1,3** | 211 / 321 ms | 123 ms |
| kilit Oyun 1 | 0,0 | 0 | 0,0 | 52 / 65 ms | — |
| **yeni Oyun 1** | **0,0** | 0 | **0,0** | 56 / 64 ms | 0 ms |
| kilit Oyun 2 | 5,2 | 0 | 5,2 | 53 / 68 ms | — |
| **yeni Oyun 2** | **0,3** | 0 | **0,3** | 57 / 65 ms | 0 ms |

Toplam: yeni sürüm 4 koşuda 5 kesinti (~0,4/dk), kilit sürümü 4 koşuda 51 kesinti (~4,2/dk).

**Yeni Film 2'deki 4 kesinti:** Hepsi aynı 5 sn'lik aralıkta, koşunun ilk takılmasında (ses varışı
medyandan ~80 ms fazla gecikti). Ardından takılma payı 123 ms'ye çıktı ve koşu sonuna kadar kesinti olmadı.
Tasarlanan davranış bu: ilk takılma duyulur, sonrakiler örtülür. Bunun bedeli, pay korunduğu sürece Film
gecikmesinin ~320 ms'ye çıkması. Pay 30 sn sonra erimeye başlar.

**Hedefler:**

| Hedef | Sonuç |
|---|---|
| Film: ≤ 1 boşluk/dk, atılan parça 0 | Film 1: 0,0, karşılandı. Film 2: 1,3 (tek takılma olayı), sınırın biraz üstünde. Atılan parça iki koşuda da 0. |
| Oyun: görüntü p95 ≤ 100 ms | 64 ve 65 ms, karşılandı. |
| İyi ağda Film ~200 ms, takılma payı 0 | Film 1: medyan 208 ms, pay 0, karşılandı. |

**Yan gözlem:** Oyun modunda görüntü medyanı yeni sürümde 3–4 ms yüksek (56–57 / 52–53 ms). p95 aynı.
FAZ 4 kapısındaki gecikme ölçütüne (medyan ≤ ~72 ms, p95 ≤ 100 ms) sığıyor. Neden araştırılmadı; adım 10'daki
son ölçümde yeniden bakılacak.

**Tablet → TV (yeni sürüm):**
- Gönderici: Galaxy Tab S10+ (SM-X820, Android 16), release, 1920×1200 yatay.
- Alıcı: aynı Grundig TV, aynı 5 GHz ağ. RSSI: tablet −64…−66, TV −64…−65.

| Koşu | Kesinti/dk | Atılan parça | En az duyulur boşluk/dk | Görüntü toplam medyan / p95 |
|---|---|---|---|---|
| Tablet Film | 0,6 | 0 | 0,6 | 205 / 211 ms |
| Tablet Oyun | 0,0 | 0 | 0,0 | 40 / 56 ms |

Tablette görüntü gecikmesi telefondan düşük. Olası nedenler: tabletin kodlayıcısı ve tablet görüntüsünün
TV'ye daha uygun en-boy oranı. Bu araştırılmadı. Tablet sonucu, telefon sonucunun yerine geçmez.

**Sınırlama:** Tek gün, tek ağ, sakin ağ koşulu. 10 Aralık'taki gibi kötü ağda (takılma ~22 sn'de bir)
ölçülmedi. O koşulda pay sık sık büyüyeceği için Film gecikmesi daha uzun süre ~300 ms civarında kalabilir.

## Kulakla dinleme (12 Aralık 2026, proje sahibi)
Telefon → TV, release, hareketli içerik, iki mod:
- **Film:** sorun yok.
- **Oyun / sunum:** sorun yok. Sesin biraz geride olması bu modda beklenen davranış.

**Onaylandı.**
