# 27 Aralık 2026: Redmi Note 13 Pro → Beko (ikisi de Wi-Fi), mağaza çekimi ve 10 dakikalık yansıtma

Amaç: Play Store için gerçek ekran görüntüleri ve web sitesinin test bölümü için kısa bir kayıt. Uygulama kodu değişmedi.

## Düzen

| | |
| --- | --- |
| Gönderici | Redmi Note 13 Pro (23117RA68G), Android 15; Feyluno 0.9.5 (6), Google Play dahili testinden kurulu (kaynak `com.android.vending`) |
| Alıcı | Beko Google TV, Android 14; Feyluno TV 0.9.5 (6), 25 Aralık'ta adb ile kurulan, turu geçen dosya (Play'den değil) |
| Ağ | ev ağı, iki cihaz da Wi-Fi (TV artık kabloda değil) |
| Mod | Film |

A37 ve tablet bu turda yoktu.

## 10 dakikalık yansıtma

| | |
| --- | --- |
| Başlangıç | 19:33:39 |
| Bitiş (10. dakika) | 19:43:39; yansıtma 19:55:57'de "Durdur" ile kapatılana kadar kopmadan sürdü (22 dk 18 sn) |
| Kopma / yeniden bağlanma | 0 (telefon günlüğünde tek oturum açılışı) |
| TV'de veri akışı | kesintisiz; TV günlüğünde iki kayıt arası en uzun ara 7 sn (olağan 5–6 sn). TV günlüğü 19:33:55'ten itibaren var |
| "Bayat kare" uyarısı (gönderici) | ilk 10 dakikada 44 uyarı, toplam 456 kare atıldı; hepsi 19:40:43'ten önce (hareketli içerik). Durağan görüntüde uyarı yok |
| Görüntü gecikmesi (uygulamanın kendi ölçümü, panel hariç) | 5 sn'lik pencere medyanlarının medyanı 418 ms (pencereler 201–497 ms; 59 pencere, 6741 kare) |
| Ses gecikmesi (aynı ölçüm) | medyan 419 ms (217–502 ms) |
| Ses-görüntü farkı | medyan 6,9 ms (en büyük pencere 70 ms) |
| TV'de ses kesintisi sayacı | 10. dakikada 9 |
| Kulakla dinleme, gözle izleme | yapılmadı |

Sınırlar: içerik sürenin çoğunda durağandı (ana ekran, uygulama ekranı, tam ekran görsel); hareketli içerikle dayanıklılık testi sayılmaz. Gecikme Film modunda ve iki cihaz da Wi-Fi'deyken ölçüldü; 25 Aralık'taki kablolu TV sonuçlarıyla (345–360 ms) karşılaştırılırken bu fark yazılmalı. Oyun / sunum modu ölçülmedi.

## Eşleşme ve güvenlik gözlemleri

- İlk eşleşme PIN ile yapıldı. Eşleşmeden sonra TV'deki QR değişti; eşleşmeden önceki QR'ın bağlantısı telefona gönderildi: "QR ile eşleşilemedi · QR kodunun süresi dolmuş veya kullanılmış", TV'de yeni kayıt oluşmadı.
- Eski PIN: ikinci eşleşmede TV'nin gösterdiği PIN ilk eşleşmedekinden farklıydı (ekrandan karşılaştırıldı). Proje sahibi eski PIN'i yazdı: telefon "PIN yanlış. Kalan deneme: 2" dedi (telefon günlüğü: `wrong_pin, attemptsLeft=2`). Yazılan PIN'in eski PIN olduğu proje sahibinin beyanı. TV günlüğü bu aralıkta yok.
- "Durdur" üç kez: TV "kullanıcı durdurdu / normal kapanış" kaydetti (iki kez TV günlüğüyle, bir kez yalnız telefon günlüğüyle).

## Bulgular (kod değişmedi; docs/yapilacaklar.md, "0.9.6 için")

1. Xiaomi'de Ayarlar'dan değiştirilen cihaz adı uygulamanın okuduğu alana yansımıyor; uygulamanın kendi "Görünen ad" ayarı çalışıyor.
2. TV'deki eşleşme kaydının adı sonraki bağlantılarda güncellenmiyor ("… bağlandı" bildirimi yeni adı gösteriyor, liste eski adı).
3. TV'de PIN ekranının üst satırı uzun adda kesiliyor.
4. Telefon zaten eşleşmiş TV'den başka TV bulamayınca "PIN ile eşleş" penceresinin metni yanıltıcı.
5. PIN alanında klavye "Şifreler" önerisi gösteriyor.

## Görüntüler

Depoda değil: `C:\Yayinlar\Feyluno\magaza-gorselleri\` (telefon, tv, simge). QR veya PIN görünen orijinaller depoya ve siteye konmaz.
