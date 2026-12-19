# Film modunda ses–görüntü farkı: uzun oturum (19 Aralık 2026)

**Sonuç: kayma yok. Daha önce görülen "ses 200 ms önde" bir ölçüm hatasıydı.**

Cihazlar: Galaxy A37 5G (gönderici sha1 `9de2dcb3…`) → Grundig Google TV (alıcı `2d4e99ec…`), release, ofis Wi-Fi'si,
Film modu. İçerik: YouTube (konuşmasız animasyon, ~9,5 dakikada bir baştan). 16:12–16:56: 33 dk video, 5 dk durağan
(video duraklatılmış), 6 dk video. Kesintisiz tek oturum.

## Kök neden

Gecikme raporu yalnız ekrana yeni kare geldiğinde yazılıyordu. Ekran durağanken dakikalarca rapor çıkmıyor; sonraki
rapor, durmadan önceki görüntü ölçümlerini (~430 ms) bütün bekleme süresinin ses ölçümleriyle (~235 ms)
karşılaştırıyordu. Oynatma yolunda hata bulunmadı: görüntü beklemesi her karede sesin o anki hedefini kullanıyor.

Düzeltme: rapor saat ölçümüne (saniyede bir) bağlandı, her rapor tek bir 5 sn'lik aralık. Test `ReceiverReportTest`
eski kodda 200 ms farkla başarısız, yeni kodda geçiyor.

## Uzun oturum (5 sn'lik pencereler; 512 pencere, 470'inde görüntü)

- Ses − görüntü farkı medyanı **0,3 ms**; pencerelerin **%99,6'sında** |fark| ≤ 50 ms.
- 4 dakikalık dilimlerin medyanı baştan sona −0,6 ile +4,7 ms arasında: **zamanla büyümüyor**.
- İstisna iki pencere: oturumun ilk saniyesi (+356 ms; sesin hedefi henüz belirlenmeden görüntü bekletilmiyor) ve
  durağandan videoya geçiş (16:46:04, +84 ms; hedef aralık içinde 349 → 430 ms'ye çıktı).
- Gecikme: görüntü ve ses çoğunlukla ~560 ms (bilinen FAZ 8 maddesi).
- Ses kesinti sayacı 44 dakikada 1 → 20; 13'ü durağan bölümde ve sonrasında. Kulakla dinlenmedi.
- "Durdur" sonunda servis 0, yakalama 0.

## Sınırlar

Ölçüm TV'nin kendi zaman damgalarına dayanır (panel hariç); gözle/kulakla doğrulanmadı. Tek video, tek ağ, tek gün.
