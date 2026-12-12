# Yansıtma başlangıcında ses kesintisi yığılması — 12 Aralık 2026

Durum: **giderildi** (cihazda ölçüldü). Dinleme onayı FAZ 4 kapısındaki ses testinde alınacak.

## Belirti

FAZ 4 adım 6 testinde, QR ile eşleşen tablet ilk yansıtmada ilk 16 saniyede 17 ses kesintisi verdi; sonraki
~90 saniyede 1 kesinti oldu. Proje sahibi nedenin araştırılmasını istedi: kullanıcının ilk izlenimi bu ilk
saniyelerde oluşuyor.

## Ölçüm: yeni kurulumda mı, her başlangıçta mı?

Koşullar:
- Galaxy Tab S10+ → Grundig Google TV, release derlemeleri, 5 GHz (5320 MHz), Film modu.
- Tablette içerik oynatılmıyor (sistem arayüzü).
- TV'nin 5 saniyelik ölçüm satırları kullanıldı; kesinti sayısı ses zamanlaması başladıktan sonra sayılıyor.

| Deneme | TV uygulaması | İlk 5 sn kesinti | 10–35 sn arası yeni kesinti | Kırpılan ses | Hedef (5 sn → 10 sn) |
|---|---|---|---|---|---|
| A | yeni açıldı | 103 | 8 (5–10 sn), sonra 0 | 1580–1620 ms | 138 → 194 ms |
| B | aynı süreç, 2. yansıtma | 104 | 4, sonra 0 | 2600–2640 ms | 126 → 206 ms |
| C | aynı süreç, 3. yansıtma | 103 | 3, sonra 0 | 1500–1520 ms | 138 → 195 ms |

Sonuç: yığılma yeni kuruluma özgü değil. **Her yansıtma başlangıcında** oluyor; TV uygulamasının yeni açılmış
olması fark etmiyor. İlk tablet ölçümünde sayının düşük kalması (17) o sırada içerik oynatılıyor olmasından
kaynaklanabilir. Bu doğrulanmadı ve artık önemsiz, çünkü neden giderildi.

## Neden

TV'deki ses zamanlayıcısı (`PlayoutScheduler`) her ses parçasının hoparlöre çıkış anını şöyle planlar:
hedef = ağ gecikmesi p95 + **ses çıkış yolu** + parça süresi (20 ms) + 15 ms pay.

Ses çıkış yolu, TV'nin ses donanımı gecikmesidir (~100 ms). Değeri `AudioTrack.getTimestamp`'ten ölçülür ve
son 250 parçanın (5 saniyenin) **en küçük** değeri kullanılıyordu.

Geçici teşhis kaydı (ilk 300 parça) şunu gösterdi:
- AudioTrack çalmaya başladığı anda zaman damgası birkaç parça kararsız. Çıkış yolu sırasıyla −200, −203,
  **53, 36**, 85, 101, 104… ms okundu; gerçek değer ~100 ms.
- En küçük değer 36 ms olduğu için hedef ~140 ms'de kaldı; gereken ~190–205 ms idi.
- Her parça hedefe göre "geç" görüldü ve kırpıldı. TV'nin ses tamponu 0–8 ms'ye indi ve saniyede ~18 kesinti
  oldu.
- 36 ms'lik ölçüm 250 parça sonra pencereden çıkınca (#270) hedef 191 ms'ye çıktı ve kesintiler bitti.

Bu yüzden belirti tam olarak "ilk ~5 saniye" sürüyordu. Sorun alıcıdadır, göndericiye bağlı değildir. Telefon
ve tablet için de, Film ve Oyun / sunum modları için de geçerliydi.

## Düzeltme

Yalnızca `tv-receiver/.../stream/PlayoutScheduler.kt` değişti:
1. AudioTrack başladıktan sonraki ilk **5 geçerli** çıkış yolu ölçümü (100 ms) atılır.
2. En küçük değer yerine geçerli ölçümlerin **10. yüzdeliği** kullanılır. Tek bir düşük ölçüm hedefi
   düşüremez; takılmalardaki şişmiş değerler de yine dışarıda kalır.
3. Geçerli çıkış yolu ölçümü yokken karar verilmez. Eskiden bu durumda çıkış yolu 0 sayılıyordu ve hedef
   ~100 ms eksik kalıyordu.
4. Çıkış yolu ses döngüsünde hesaplanır, istatistik iş parçacığına `@Volatile` bir alanla yayınlanır. Ortak
   sıralama dizisine iki iş parçacığından yazılmaz.

Birim testi: `PlayoutSchedulerTest` → "AudioTrack baslarken tek bir yanlis zaman damgasi hedefi dusurmez".
Bu test düzeltmeden önce kaldı (3 kesinti), sonra geçti. TV testleri 39/39; `assembleRelease` ve `check`
(release kontrolü dahil) geçti.

## Düzeltmeden sonra ölçüm

Koşullar yukarıdakiyle aynı.

| Deneme | TV uygulaması | Kesinti (0–30 sn) | Kırpılan ses | Hedef (5 sn) |
|---|---|---|---|---|
| E | yeni açıldı | 0 | 60 ms | 208 ms |
| F | aynı süreç, 2. yansıtma | 0 | 40 ms | 207 ms |
| G | aynı süreç, 3. yansıtma | 0 | 40 ms | 207 ms |
| H | son derleme (teşhis kaydı kaldırılmış), yeni açıldı | 0 (0–20 sn) | 60 ms | 208 ms |

- E denemesinin teşhis kaydında AudioTrack'in ham kesinti sayacı ilk parçadan itibaren 0. Sayacın başlamasından
  önceki ilk ~0,3 saniyede de kesinti yok.
- Kalan 40–60 ms kırpma tek seferlik. Saat eşitlenmeden önce yazılan ilk parçaların biriktirdiği fazlalık
  (tampon 115 ms) sesin ilk 0,3 saniyesinde eritiliyor.
- Hedef ~207 ms ve görüntü gecikmesi önceki Film modu ölçümleriyle aynı. Kararlı durumdaki davranış
  değişmedi.

## Açık kalanlar

- **Telefonla (A37 → TV) düzeltme sonrası ölçüm yapılmadı.** Telefon şu an TV ile eşleşmemiş; QR testleri için
  bilerek eşleşmemiş tutuluyor. Sorun alıcı tarafında olduğu için telefonda da düzelmesi beklenir; FAZ 4 kapısının
  ses testinde ölçülecek.
- Önceki dinleme onayları (10–12 Aralık) bu hata varken alındı. İlk 5 saniyedeki kesintiler o dinlemelerde de
  vardı. Kapıdaki dinleme testinde özellikle yansıtmanın ilk saniyelerine dikkat edilmesi önerilir.
