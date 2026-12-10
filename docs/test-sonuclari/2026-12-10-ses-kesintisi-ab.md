# Ses kesintisi artışının nedeni: A/B ölçümü

Tarih: 10 Aralık 2026. **Gönderici:** Galaxy A37 (SM-A376B, Android 17). **Alıcı:** Grundig Google TV
UHD+ (Android 14), TV hoparlörü. **Ağ:** aynı Wi-Fi, 5 GHz (5320 MHz); telefon RSSI −57…−60 dBm,
TV −65…−66 dBm (adım 2 ile aynı). TV kablosuz adb ile bağlı (log akışı da aynı Wi-Fi'den geçti).
Tüm koşular TLS 1.3, **Film** modu. Tablet sonucu yoktur.

## Soru
Adım 2 raporunda dakikada 5–8 kesinti vardı, FAZ 3'te dakikada ~2. Artış 2. adımdaki bağlantı
katmanından mı (`StreamClient`/`StreamServer`), yoksa başka bir şeyden mi?

## Yöntem
- Sayım: `tools/ses_kesinti_analizi.py` (alıcının `Latency` logu; ilk 10 sn hariç; kesintinin olduğu 5 sn'lik
  aralıkta ağ maks > 150 ms ise "takılmalı" sayılır). Ağ = yakalama → TV'ye varış (kodlama dahil).
- Kaydırma: telefonda Ayarlar listesi, `adb shell input swipe` ile 190 sn boyunca aralıksız yukarı/aşağı
  (betik her koşuda aynı). Adım 2'deki kaydırma elle/başka ekranda yapılmıştı; bugünkü daha yoğun olabilir.
- Durağan: telefon ana ekranında bekler (yalnızca saat çubuğu değişir).

## Betik doğrulaması (ilk gerçek log, koşu A)
| | Elle sayım | Betik |
|---|---|---|
| Kesinti (ilk 10 sn sonrası) | 79 − 5 = 74 | 74 |
| Ölçülen süre | 200,66 − 10 = 190,66 sn | 191 sn |
| Dakikada | 23,3 | 23,3 |
| Takılmalı aralıkta | 71 (takılmasız: 13:09:41 +1 ağ maks 106 ms, 13:10:47 +2 ağ maks 111 ms) | 71 / 74 |

Betik elle sayımla aynı sonucu veriyor.

## Sonuçlar
| Koşu | Kod | Ekran | Ölçülen süre | Kesinti | Dakikada | Takılmalı aralıkta |
|---|---|---|---|---|---|---|
| A | güncel (adım 2), release | sürekli kaydırma | 191 sn | 74 | **23,3** | 71 / 74 |
| B | güncel (adım 2), release | durağan | 136 sn | 1 | **0,4** | 0 / 1 |
| C | FAZ 3 (`57721bb`), debug, iki uygulama | sürekli kaydırma | 186 sn | 84 | **27,2** | 84 / 84 |

- A ile C aynı mertebede (C biraz daha kötü): **artış 2. adımdaki bağlantı katmanından gelmiyor.**
  Kod incelemesi de bunu destekliyor: ses gönderim yolu değişmedi (bkz. docs/yapilacaklar.md).
- A ile B arasındaki fark ~60 kat: **neden ekran içeriği**. Yoğun hareket (büyük görüntü kareleri)
  sırasında hemen her 5 sn'lik aralıkta ağ maks 200–390 ms'ye çıkıyor ve kesintilerin %96–100'ü bu
  aralıklarda. Ses aynı TCP bağlantısında görüntü karelerinin arkasında bekliyor.
- FAZ 3'teki "90 sn'de 3" test sinyali ekranıyla (az görüntü verisi) ölçülmüştü; B ile uyumlu.
  Adım 2'deki 5–8/dk ise daha hafif bir kaydırmayla ölçülmüştü. Üç ölçüm birbirini tutuyor;
  karşılaştırmayı bozan, içeriğin farklı olmasıydı.
- B'de alıcı rapor satırını yalnız yeni kare gelince yazdığı için aralıklar ~60 sn; takılma eşleştirmesi
  bu koşuda kaba.
- `watchForClose` için 4. koşuya gerek kalmadı (A, C'den kötü değil).

## Değerlendirme
Bu bir **ürün sorunu**: hareketli içerikte (oyun, hızlı kaydırma, aksiyon sahnesi) ses dakikada
20'den fazla kesilebilir. FAZ 3 dinleme onayı bu içerikle alınmamıştı. FAZ 4 kapısındaki ses dinleme
testi hareketli içerikle de yapılmalı. Olası çözümler (karar proje sahibinin; uygulanmadı):
1. Gönderici kuyruğunda sese öncelik (ses, bekleyen görüntü karelerinin önüne geçer).
2. Ağ takılınca görüntü bit hızını geçici düşürme (hareketli içerikte kare boyutu küçülür).
3. Takılma görülünce alıcıda ses tamponunu büyütme (Film modunda görüntü de o kadar bekler).
4. Ses için ayrı bağlantı (TCP'de görüntünün arkasında beklemez; protokol değişikliği).
TCP→UDP geçiş ölçütü (protokol bölüm 8, soru 4) FAZ 8'de ölçülecek; bu sonuç oraya da girdi olur.
