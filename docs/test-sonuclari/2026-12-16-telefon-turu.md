# Telefon turu — Galaxy A37 5G → Grundig Google TV (16 Aralık 2026)

**Sonuç: tur tamamlanmadı. PIN, "Durdur" ve gecikme geçti; kamerayla QR ve kulakla dinleme doğrulanamadı.**
FAZ 4 kapanış şartı (kapalı test APK'sı yüklenmeden önce telefonla gecikme, dinleme, PIN, "Durdur") henüz karşılanmadı.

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
