# FAZ 3 — İlk uçtan uca gecikme ölçümü (telefon → tablet, Wi-Fi)

> **GERÇEK CİHAZ · TABLET ALICI · Wi-Fi**
> Bu sonuçlar **TV gecikmesi değildir** ve öyle raporlanamaz. FAZ 3 kapısı aynı ölçümün
> gerçek bir Google TV cihazında yapılmasını istiyor.

- **Tarih:** 2026-12-09
- **Derleme:** debug (şifresiz TCP prototipi, port 47800)

## Düzen

| Rol | Cihaz | Android | Kod çözücü / kodlayıcı |
|---|---|---|---|
| Gönderici | Galaxy A37 5G (SM-A376B/DS), 192.168.16.121 | 17 | donanım H.264 kodlayıcı |
| Alıcı | Galaxy Tab S10+ (SM-X820), 192.168.16.111 | 16 | `c2.mtk.avc.decoder`, düşük gecikme modu yok |

- **Ağ:** aynı paylaşımlı ofis Wi-Fi'si (5 GHz, 802.11ac). İki cihaz da USB ile PC'ye bağlı, ama USB yalnızca adb ve kayıt için kullanıldı.
- **Akış:** 880×1920, 60 fps hedefi, 8 Mbit/sn, 2 sn'de bir anahtar kare.
- **Hareket:** telefon ana ekranında sayfalar arası sürekli kaydırma (`input swipe`, ~0,3 sn arayla).
  - Bu içerikte 60 fps sağlandı (tablet sayacı 61 fps).
  - Önceki testte uygulama çekmecesi kaydırılırken 35–53 fps ölçülmüştü; düşüşün nedeni büyük olasılıkla içerik ya da telefonun kendisi, ağ değil.

## Yöntem (docs/protokol.md bölüm 7)

1. **Saat eşitleme.**
   - Alıcı, kontrol bağlantısı üzerinden önce 10 hızlı ping, sonra saniyede bir ping gönderir.
   - Son 10 örnek içinden en kısa gidiş-dönüşlü olan seçilir; saat farkı ve hata sınırı (RTT/2) ondan hesaplanır.
2. **Zaman noktaları.** İki cihazda da aynı tür monotonik saat (`System.nanoTime`) kullanılır.
   - **Yakalama:** göndericideki VirtualDisplay karesinin zaman damgası (pts).
   - **Alındı:** kare alıcıya tamamen ulaştı.
   - **Teslim:** kod çözücü kareyi ekrana verdi.
   - **Gösterim:** kod çözücünün "gösterildi" bildirimi.
3. **Raporlanan bölümler.**
   - **toplam** = gösterim − yakalama
   - **ağ** = alındı − yakalama (göndericide kodlama ve kuyruk dahil)
   - **çözme** = teslim − alındı
4. **Doğrulama.** Gönderici, yakalamadan kodlayıcı çıkışına geçen süreyi ayrıca ölçer: medyan 20 ms, p95 ~30 ms, hep pozitif. Bu, pts'nin gerçekten `System.nanoTime` saatinde olduğunu gösterir.

### Ölçümün sınırları
- **Ekranın kendi gecikmesi dahil değil.**
  - Tabletin kod çözücüsü "gösterildi" bildiriminde gerçek zaman yerine `pts×1000` gönderiyor.
  - Bu yüzden bildirimin geldiği an kullanıldı. Bu an "teslim" ile neredeyse aynı çıktı.
  - Sonuçlar bu nedenle **alt sınırdır**: panel en az bir yenileme süresi (60 Hz'de ~17 ms) daha ekler.
  - Ayrıca telefonun kendi çizim süresi (dokunma → telefon ekranı) de ölçüme dahil değil.
- **Saat farkı hatası.** Tahminin hatası en fazla ±5–13 ms (o andaki en iyi RTT'nin yarısı). Sonuçlar bu kadar oynayabilir.
- **Kamera doğrulaması yapılmadı.** "Ekrandan ekrana" kamera ölçümü henüz yok.

## Bulgu 1: TCP gönderme tamponunda gecikme birikiyordu (düzeltildi)

İlk ölçümlerde ağ kötüleşince gecikme saniyelerce birikti.

| Koşu | Süre | toplam medyan | p95 | maks |
|---|---|---|---|---|
| base1 (düzeltmeden önce) | 30 sn | 4472 ms | 9824 ms | 10446 ms |

- Gönderici kuyruğu en fazla 0,5 sn tutabiliyor ve "kuyruk dolu" atmaları da oldu. Yine de 10 sn birikti.
- Demek ki kareler işletim sisteminin TCP gönderme tamponunda bekliyordu.

**Düzeltme** (`PlainTcpSender`, yalnızca debug):
- Gönderme tamponu küçültüldü: 128 KB (Linux bunu ~256 KB'ye çıkarıyor).
- Yakalanalı **150 ms'den eski** kareler gönderilmeden atılıyor ve yeni anahtar kare isteniyor. Kötü ağda görüntü gecikmek yerine kısa süre donar.

## Bulgu 2: Düzeltmeden sonraki sonuç (fix1, 60 sn)

| Ölçüm | n | medyan | p95 | min | maks |
|---|---|---|---|---|---|
| **toplam** (alt sınır, panel hariç) | 3390 | **78,3 ms** | **188,8 ms** | 15,1 ms | 7989,7 ms |
| ağ (kodlama + kuyruk + ağ) | 3390 | 59,4 ms | 169,7 ms | 5,2 ms | 7969,0 ms |
| yakalama → kodlayıcı çıkışı (göndericide) | ~3600 | ~20 ms | ~30 ms | — | — |

- Saat eşitlemesi: RTT 14–26 ms, hata sınırı ≤ 13 ms.
- 5 saniyelik aralıklarda toplam medyan **64–92 ms**, p95 genelde **137–160 ms**. Ağ dalgalanan iki aralıkta p95 251 ms ve 298 ms oldu.
- Alıcıda kod çözme medyanı ~16 ms, p95 ~24 ms.
- **Son aralıkta tek bir uzun takılma oldu: ~7 sn.**
  - Gönderici o sırada art arda "kuyruk dolu" ve "bayat kare" uyarıları verdi, yani ağ birkaç saniye neredeyse tamamen durdu.
  - Ağa çoktan gönderilmiş veriyi TCP geri çekemez. Bu yüzden ağ açılınca eski kareler kısa süre geç de olsa gösterildi.
  - Bu olay maks değerini ve oturum p95'ini yukarı çekiyor.
- Önceki gün yapılan ping ölçümüyle uyumlu: bu ağda boştayken %10 kayıp ve 224 ms'ye varan sıçramalar görülmüştü.

**Değerlendirme**
- Bu tablet ve bu Wi-Fi'de tipik gecikme (alt sınır) yaklaşık **65–90 ms**. Hedef olan 150 ms'nin altında, ama panel gecikmesi eklenmemiş ve TV'de ölçülmedi.
- p95 150 ms civarında. Ağ takılmalarında saniyelerce süren tekil kopukluklar oluyor.
- Bu sonuç **"düşük gecikme" iddiası için yeterli değil**: TV ölçümü ve panel/kamera doğrulaması eksik.

## Bu ölçümün açık sorulara katkısı
- **Soru 4 (TCP→UDP):**
  - Normal koşulda TCP yetiyor: kuyruk boş, gecikme düşük.
  - Ağ birkaç saniye durduğunda TCP eski veriyi yine de teslim ediyor ve takılma uzuyor.
  - Bu ilk veri noktası. Geçiş kriteri FAZ 8 testlerinde ölçülerek belirlenecek.
- **Alıcı tarafı iyileştirme fikri:** çok geç gelen kareleri çöz ama ekrana çizme, yeni anahtar kare iste. Henüz yapılmadı.

## Kayıtlar
Ham kayıtlar geçici klasörde (scratchpad), depoya alınmadı:
- `base1-tablet.log`, `base1-phone.log`
- `fix1-tablet.log`, `fix1-phone.log`

Gecikme satırları tablette `adb logcat -s Latency` ile görülür.

## Ek (aynı gün, sonraki koşular)

### Alıcıdaki değişiklikler
- **Tam ekran.** Sistem çubukları ve Samsung görev çubuğu gizlendi. Bağlantı yokken son kare siyahla örtülüyor.
- **Geç kare atlama.**
  - Yakalanalı 300 ms'den fazla olmuş kareler çözülüyor ama ekrana çizilmiyor.
  - Art arda en fazla 30 kare atlanır; ağ sürekli yavaşsa ekran donmaz.
  - Saat tahmini güvenilmezken (RTT > 100 ms) hiç kare atlanmaz.
  - Atlanan kareler "toplam"a girmez ama raporda `GEC ATLANAN` olarak sayılır.

### fix2 / fix3: tabletin Wi-Fi'si bozulmuştu (geçersiz koşular)
- **fix2'de ağ çok kötüydü.**
  - Saat RTT'si 200–800 ms çıktı; 60 sn'de yalnızca 131 kare gösterilebildi.
  - Bu sırada saat farkı tahmini ±400 ms'ye kadar saptı. Yukarıdaki "RTT > 100 ms ise atlama" koruması bu yüzden eklendi.
- **fix3'te bağlantı hiç kurulamadı.**
- **Sebep: tablet tarafındaki Wi-Fi.**
  - Ölçüme göre tablet 2,4 GHz bandına geçmişti (802.11n, 2422 MHz) ve modeme ping'i ort. 1,7 sn'ydi.
  - Aynı anda telefonun modeme ping'i ort. 7,6 ms'ydi (5 GHz).
  - Tablet bir ara ekranı kapalı ve uyku modunda da bulundu.
- **Çözüm:** tabletin Wi-Fi'si adb ile kapatılıp açıldı (`svc wifi disable/enable`). Tablet 5 GHz'e döndü.
- Bu iki koşunun gecikme değerleri sonuç olarak **kullanılmadı**.

### fix4: iki cihaz da 5 GHz'de (60 sn)

| Ölçüm | n | medyan | p95 | min | maks |
|---|---|---|---|---|---|
| **toplam** (alt sınır, panel hariç) | 3475 | **44,0 ms** | **67,9 ms** | 26,4 ms | 301,0 ms |
| ağ (kodlama + kuyruk + ağ) | 3475 | 28,9 ms | 50,3 ms | 11,8 ms | 284,2 ms |
| geç atlanan kare | 22 | | | | |

- Saat eşitlemesi: RTT 21–25 ms, hata sınırı ≤ 12 ms (oturum sonunda en iyi örnek 9 ms).
- İlk ~10 sn'de p95 112–153 ms; sonrasında her 5 sn'lik aralıkta medyan 41–44 ms, p95 57–62 ms.
- Gönderici 1 kez "kuyruk dolu", 2 kez "bayat kare" uyarısı verdi.

**Not.** Sonuçlar Wi-Fi koşuluna çok bağlı: aynı gün aynı cihazlarla medyan 44 ms ile birkaç saniye arasında değişti. Her ölçümde iki cihazın bandı ve modeme ping'i de kaydedilmeli; bir sonraki ölçüm betiğine eklenecek.
