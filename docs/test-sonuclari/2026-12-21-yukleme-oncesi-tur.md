# Yükleme öncesi tur: yeni alıcıyla QR ve konuşmalı video (21 Aralık 2026)

Gönderici: Galaxy A37 5G (Android 17), `9de2dcb3…`. Alıcı: Grundig Google TV UHD+ (Android 14), `f2139b76…`
(R8'li release; TV aynı gün yeniden başlatıldı). Ağ: ofis Wi-Fi'si, 5 GHz, aynı erişim noktası. Tablet kullanılmadı.

## Proje sahibinin yaptığı (elle)

| Adım | Proje sahibinin gözlemi | Log |
|---|---|---|
| QR ile eşleşme (uygulamadaki tarayıcı) | Sorun yok | Telefon 13:02:17: `QR eslesmesi sonucu: Paired (33 ms)` |
| Film, röportaj videosu, ~1,5 dk | Dudak uyumu iyi, kayma ve kesinti yok | Ses − görüntü farkı pencerelerde −5…+37 ms; görüntü 200–360 ms, ses 240–360 ms |
| Oyun / sunum, 1 dk (yansıtırken geçiş) | Uyumsuzluk fark edilmedi, kesinti yok | TV 13:03:56: `Oynatma modu: LOW_LATENCY`; görüntü medyan 47–57 ms, p95 55–74 ms; ses ~270 ms (görüntünün ~220 ms gerisinde) |
| Durdurma | — | TV: `kullanici durdurdu`; yakalama servisi 0 |

Kesinti sayacı oturumda 0 → 6 (Film'de 2, Oyun / sunumda 4; eklenen sessizlik toplam ~344 ms). Proje sahibi kesinti
duymadı. Sayaç ile kulak arasındaki fark bilinen FAZ 8 konusu (docs/yapilacaklar.md).

Bu oturumda ses gecikmesi 19 Aralık'takinden (~560 ms) düşük: 240–360 ms. TV yeniden başlatıldıktan sonraki ilk
oturumlar; neden ayrıca incelenmedi.

Log sınırı: TV'nin log tamponu 13:02:31'den önceki satırları tutmuyordu; eşleşme ve oturum başı telefon logundan okundu.

## Mod etiketi ve TV'deki mod bilgisi

Proje sahibi ikisini de fark etmedi. Otomatik deneme (13:10, aynı APK'lar): telefonda durum kartında
"Mod: Oyun / sunum" görünüyor; mod Film'e çevrilince TV'de üstte "Film modu: ses ve görüntü eşzamanlı" çıkıyor
(3 sn). İkisi de çalışıyor; fark edilmemesi bir görünürlük konusu (FAZ 9, arayüz).

## Aynı gün otomatik doğrulananlar (alıcı `f2139b76…`)

docs/test-sonuclari/2026-12-21-tv-cift-kopya-ve-cozucu-hatasi.md: tek kopya, çözücü hatasında çökmeme, TV yeniden
başladıktan sonra görüntü, "Durdur" (servis 0). Alıcıda çökme kaydı yok; süreç 12:37'den beri aynı.

## Bu APK'larla denenmeyenler

PIN ile eşleşme ve yanlış PIN (kod değişmedi; 19 Aralık turunda geçti), bildirimden/arka plandan "Durdur", ekran
döndürme, Wi-Fi kapat-aç, gerçek kumanda, tablet.

## Karar (proje sahibi, 21 Aralık)

- Uzun Film testi yeterli; ses kesintileri ve toplam gecikme FAZ 8'de.
- Kod donduruldu: commit bu raporla aynı. Sonraki değişiklikte etkilenen tur adımları yinelenir.
