# Telefon turu — Galaxy A37 5G → Grundig Google TV (16 Aralık 2026)

**Sonuç (19 Aralık 2026): tur tamamlandı. PIN, "Durdur", gecikme, QR ve iki modda dinleme geçti.** Telefon şartı
bu APK'lar (`226739f7…` / `d596eb4e…`) için karşılandı. 16 Aralık'taki ilk turda QR ve dinleme
doğrulanamamıştı (aşağıda); 17 Aralık sonuçları belgenin sonunda.

- Gönderici: A37 (R6GL700148A, Android 17), temiz kurulum, sha1 `226739f7…`.
- Alıcı: Grundig Google TV, sha1 `d596eb4e…`. İkisi de R8'li release, debug anahtarıyla imzalı.
- Ağ: ofis Wi-Fi, 5 GHz (5260 MHz). Telefona yükleme proje sahibinin onayıyla yapıldı.

| Konu | Sonuç |
| --- | --- |
| PIN: 3 yanlış | Geçti: "Kalan deneme 2 / 1", sonra "30 sn bekleyin"; TV'de uyarı ve geri sayım |
| PIN: bekleme sırasında | Geçti: reddedildi ("14 sn daha kilitli") |
| PIN: bekleme sonrası doğru PIN | Geçti ("PIN ile eslesti") |
| Ses izni açıklaması, ses ve bildirim izni, ekran paylaşımı onayı | Geçti |
| Gecikme, Oyun / sunum, kaydırılan içerik (90 sn) | Geçti: medyan 54,7 ms (pencereler 53–56), p95 medyanı 60,6 ms (57,5–80); 18 pencere, 4853 kare; p95 > 100 ms yok. Panel gecikmesi hariç |
| "Durdur" 1: uygulama önde, düğme | Geçti |
| "Durdur" 2: uygulama önde, bildirim | Geçti |
| "Durdur" 3: Ayarlar önde, bildirim | Geçti |
| "Durdur" 4: ana ekran, bildirim | Geçti |
| "Durdur" 5: arka plandan dönüş, düğme | Geçti |
| Beş durumda ortak | Servis ve ekran yakalama kaydı 0; TV'ye yeni bağlantı yok; çökme yok |
| QR (kamerayla) | **Doğrulanamadı** |
| Dinleme (Film ve Oyun / sunum) | **Doğrulanamadı** |

## QR ve dinleme neden "doğrulanamadı"

Proje sahibi iki kez yapıldığını ve sesin iyi olduğunu bildirdi. Bağlı A37'nin kayıtları bunu göstermiyor: kamera izni
hiç verilmemiş ve kamera kullanılmamış, telefon TV ile eşleşmemiş (listede "Yeni TV"), 14:54'ten sonra ekran paylaşımı
başlamamış. İkinci istekten sonra canlı alınan TV ve telefon logları boş. Tablette de o sürede yansıtma yok. Başka bir
telefonla yapılmış olabilir; bilmiyorum. Kayıtla doğrulanmadığı için "geçti" sayılmadı.

## Notlar

- "Durdur" bildirim durumlarında `uiautomator`, Samsung'un bildirim gölgesini okuyamadı; dokunuşlar ekran görüntüsündeki
  konumdan yapıldı.
- Bildirimden durdurmanın iki durumunda (2 ve 4) TV logunda yalnız "Gonderici ayrildi: normal kapanis" var; diğerlerinde
  ayrıca "oturumu kapatti: kullanici durdurdu". Yansıtma her durumda kesildi. Gönderici "durdur" mesajını "elinden
  gelirse" gönderiyor (`StreamClient.kt`); neden incelenmedi.
- Gecikme ölçümünde ses çalmıyordu (Ayarlar listesi); ses sayıları bu turdan değerlendirilmez.
- Bildirim gölgesi açıkken telefonun kişisel bildirimleri de TV'ye yansıdı (ekran yansıtmanın doğası).
- Uygulama simgesi hâlâ Android'in varsayılan simgesi (karar 1b bekliyor).

## 17 Aralık 2026: QR, dinleme ve "1 saniye gecikme"

Aynı APK'lar, aynı ağ (ofis, 5 GHz 5260 MHz; telefon RSSI −58, tablet −55 dBm).

- **QR:** proje sahibi A37 ile TV'deki kodu okuttu; TV logunda 09:10:59 "QR ile eslesti". Geçti.
- **Dinleme, Film:** proje sahibi YouTube ile dinledi: "ses kalitesi iyi, kesinti duymadım".
- **Dinleme, Oyun / sunum:** proje sahibi 1 dakika dinledi (19 Aralık'ta bildirdi): kesinti yok, sesin geride gelmesi
  rahatsız etmedi. Bu oturum logdan doğrulanmadı (kayıtlar silinmişti); proje sahibinin beyanıdır.
- **Bildirilen sorun:** Film modunda TV'de ses ve görüntü yaklaşık 1 sn geride (gözle tahmin).

### Ölçümler

Aynı video (YouTube, "Big Buck Bunny"), her biri 150 sn, tek tur, 30 adet 5 sn'lik pencere. Ağ ve telefon aynı;
turlar art arda ama aynı anda değil. Gecikmeler panel ve TV'nin kendi görüntü/ses işlemesi hariç.

| | A37 → TV, Film | A37 → TV, Oyun / sunum | Tab S10+ → TV, Film |
| --- | --- | --- | --- |
| Görüntü gecikmesi, medyan | 563,5 ms | 52,8 ms | 467,6 ms |
| Görüntü p95 (pencere medyanı) | 571,8 ms | 64,3 ms | 483,9 ms |
| Ses gecikmesi, medyan | 563,5 ms | 474,2 ms | 474,1 ms |
| Ses − görüntü | 0,4 ms | **421,8 ms** (ses geride) | 4,5 ms |
| Takılma payı | 300 ms (tavan) | 213–219 ms | 203–214 ms |
| Ses kesintisi (tur boyunca yeni) | 6 | 0 | 0 |
| Telefonda/tablette bayat kare atma | 10 | 0 | 4 |
| Ağ süresi > 150 ms tek kare görülen pencere | 21 / 30 | 8 / 30 | 12 / 30 |
| Ses yakalama → okuma, medyan | 94,9 ms | 94,9 ms | 94,9 ms |

- Film gecikmesi sabit kaldı, tırmanmadı. İki bileşen: uyarlanır tamponun takılma payı (200–300 ms) ve YouTube çalarken
  ses yakalamasının ~31 ms'den ~95 ms'ye çıkması. İkincisi tablette de aynı, yani telefona özgü değil.
- Film modunda ses ile görüntü birbiriyle uyumlu, ikisi birlikte geride. Oyun / sunum'da görüntü önde, ses ~0,4 sn
  geride (bu modun tasarımı; bu içerikte fark büyük).
- Proje sahibinin gördüğü ~1 sn ile ölçülen ~0,56 sn arasındaki fark açıklanmadı.

### Takılmanın kaynağı

Tablet **tam temiz çıkmadı**: yeni ses kesintisi yok ama takılma payı ~210 ms'de kaldı; yani ~200 ms'lik takılmalar
tablette de var. Telefondaki Film turunda takılmalar daha sık ve büyüktü. Aynı telefonun Oyun / sunum turu çok daha
temizdi, bu yüzden tek turluk ölçümlerle fark kesin olarak telefona bağlanamaz (ağ durumu turdan tura değişmiş olabilir).

Telefonda olası nedenler (**hiçbiri denenmedi**, kod değiştirilmedi):

1. Wi-Fi güç tasarrufu: gönderici uygulama Wi-Fi kilidi almıyor (yalnız alıcı alıyor).
2. Arka plan Wi-Fi taraması veya Samsung'un "akıllı Wi-Fi" işlevleri.
3. Bluetooth ile Wi-Fi'nin anten paylaşımı.
4. Telefonun konumu ve sinyali (tabletten 3 dB zayıf).
5. TDLS doğrudan bağlantısı (bu projede daha önce sorun çıkardı; alıcıdaki temizlik her durumu kapsamayabilir).
