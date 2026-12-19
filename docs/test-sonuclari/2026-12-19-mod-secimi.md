# Oynatma modu seçimi (19 Aralık 2026)

Proje sahibinin bildirimi: "Durdur" → "Oyun / sunum" → "Bağlan" sonrası loglarda mod değişmiyor, iki mod arasında
fark görülmüyor. Cihazlar: Galaxy A37 5G → Grundig Google TV, release, ofis Wi-Fi'si, YouTube videosu.

## Sonuç: seçim TV'ye ulaşıyor; bildirilen hata üretilemedi

- Önceki rapordaki "logda Oyun / sunum yok" tespiti 14:51'de okunan loga dayanıyordu. Proje sahibinin denemeleri
  sonradan yapılmış: 15:04 ve 15:05 oturumları iki tarafta `LOW_LATENCY` ile açılmış, görüntü medyanı ~55 ms
  (Film oturumlarında ~420–480 ms).

| Akış (yinelenen) | TV'ye gelen mod | Görüntü medyanı |
|---|---|---|
| Durdur → Oyun → Bağlan | LOW_LATENCY | 47–54 ms |
| Yansıtırken Film'e geçiş | FILM | 483–489 ms |
| Yansıtırken Oyun'a dönüş | LOW_LATENCY | 44–52 ms |
| Durdur → Film → Bağlan | FILM | 561–569 ms |
| Uygulama tamamen kapatılıp açılınca (Oyun seçiliydi) | LOW_LATENCY | 47–54 ms |

Gecikme TV'ye çizim anına kadardır (panel hariç); gözle görülen fark ayrıca ölçülmedi.

## Bulunan ve düzeltilen dar açık

Mod, bağlantı kurulurken (mod gönderildikten sonra, oturum açılmadan önce) değiştirilirse TV eski modda kalıyordu.
Test `baglanirken degistirilen mod aliciya yine ulasir` önce başarısız, düzeltmeden sonra geçti; tüm birim testleri
ve release kontrolü geçti. Yeni gönderici sha1 `543de2eb…` (telefon ve tablet); telefonda Oyun/Film geçişleri
yeniden denendi. Bu açık, proje sahibinin anlattığı akışta oluşmaz.

## Açık gözlem

15:06'da başlayıp uzun süren Film oturumunda 15:17 ve 15:22 pencerelerinde ses, görüntünün ~200–225 ms önündeydi
(ses ~235 ms, görüntü ~430–460 ms). O sırada kare sayısı azdı (durağan ekran). İncelenmedi.
