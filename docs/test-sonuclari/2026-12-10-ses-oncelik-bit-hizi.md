# Ses önceliği + görüntü bit hızı düşürme: önce/sonra ölçümü

Tarih: 10 Aralık 2026. **Gönderici:** Galaxy A37 (Android 17), **alıcı:** Grundig Google TV UHD+
(Android 14); ikisi de release. Aynı Wi-Fi, 5 GHz (5320 MHz); telefon RSSI −58…−61, TV −65…−67 dBm.
TV kablosuz adb ile bağlı (log akışı aynı Wi-Fi'den). Tablet sonucu yoktur.

## Hedef (proje sahibi, 10 Aralık 2026)
- Sürekli kaydırma, Film modu, 3 dk: dakikada **en fazla 1** ses kesintisi.
- Oyun / sunum modunda görüntü gecikmesi p95 **≤ 100 ms**.

## Yapılan (android-sender)
1. **Ses önceliği** — `stream/PriorityMediaQueue.kt`: ses, bekleyen görüntünün önüne geçer; bayat görüntü
   atılınca ses artık atılmaz (eskiden tek kuyruk temizlenince bekleyen ses de gidiyordu). TCP gönderme
   tamponu 128 KB'tan 32 KB'a (Linux'ta ~256 → ~64 KB): eskiden ağ takılmasında ~250 ms'lik görüntü
   çekirdekte birikiyor, ses onun arkasında kalıyor ve gönderici takılmayı hiç görmüyordu.
2. **Bit hızı düşürme** — `stream/BitrateGovernor.kt`: görüntü yazması > 30 ms bloke kalırsa, kare
   yazılırken > 100 ms yaşlıysa veya bayat kare atılırsa bit hızı ×0,7 (en az %25, en sık 0,5 sn'de bir);
   3 sn sıkışma olmazsa saniyede %10 geri çıkar. Kodlayıcıya `PARAMETER_KEY_VIDEO_BITRATE` ile uygulanır.
3. Teşhis: `stream/SendStats.kt` (5 sn'lik gönderim özeti, `adb logcat -s SendStats`).
Birim testleri: telefon 31/31 (yeni 10).

## Yöntem
`tools/ses_kesinti_analizi.py` (ilk 10 sn hariç). Kaydırma: Ayarlar ana listesi, aynı betik, 190 sn.
Önce (= commit 37f1b96) ve sonra APK'ları **dönüşümlü** koşturuldu; ağ koşudan koşuya çok değişti.
İki koşu geçersiz sayıldı ve aşağıda yok: Ayarlar yanlış sayfada açıldı / hiç açılmadı, görüntü
0,05–0,12 Mbit/sn kaldı (gönderim özetiyle fark edildi; betik düzeltildi ve artık bunu kontrol ediyor).

## Sonuçlar — Film, sürekli kaydırma
| Sıra | Koşu | Kesinti / dk | Takılmalı aralıkta | Görüntü ort. | Not |
|---|---|---|---|---|---|
| 1 | önce-2 | 11,3 | 31 / 35 | 7,63 Mbit/sn | ses yaşı maks 84 ms, yazma blokajı maks 24 ms |
| 2 | sonra-1 | 2,9 | 9 / 9 | 7,17 Mbit/sn | yazma blokajı maks 309 ms, 10 bayat atma |
| 3 | önce-3 | 3,6 | 10 / 11 | — | |
| 4 | sonra-2 | 3,2 | 10 / 10 | 7,19 Mbit/sn | yazma blokajı maks 345 ms, 9 bayat atma |

**Hedef karşılanmadı.** Ağ sakinleşince eski kod da 3,6'ya indi; sonraki iki koşuda iki kod arasında
ölçülebilir fark yok (2,9 / 3,2 ile 3,6). Kalan kesintilerin hepsi ~20–25 sn'de bir gelen tek tek
200–400 ms'lik ağ takılmalarında (her biri 1–2 kesinti). Bit hızı düşürme bunlarda devreye giriyor
(0,70'e iniyor, 3 sn sonra geri çıkıyor) ama takılmayı önleyemiyor: takılma yükten bağımsız.

## Sonuçlar — Oyun / sunum, sürekli kaydırma
| Koşu | Görüntü medyan / p95 | Geç atlanan | Görüntü ort. | Ses kesintisi / dk |
|---|---|---|---|---|
| sonra-oyun-1 | **52,5 / 70,9 ms** | 44 | 3,83 Mbit/sn (21 bayat atma) | 27,0 |
| önce-oyun-1 | 59,0 / 79,5 ms | 0 | — | 28,8 |

- Gecikme hedefi (p95 ≤ 100 ms) karşılanıyor; yeni kodla biraz daha düşük.
- Bedeli: bu koşuda bit hızı ortalaması 3,83 Mbit/sn'ye indi (hareketli içerikte görüntü kalitesi düşer).
- **Ayrı, önceden var olan sorun:** Oyun modunda ses dakikada 27–29 kez kesiliyor (eski kodda da). Bunların
  çoğu ağ takılmasıyla aynı aralıkta değil (eski kodda 1/87). TV'de ses varış p95'i takılmasız
  aralıklarda da 125–215 ms, ses donanımı gecikmesi 35–98 ms arasında oynuyor (Film'de sabit ~98).
  FAZ 3'teki Oyun modu dinleme onayı az görüntülü içerikle alınmıştı. Nedeni henüz araştırılmadı.

## Takılmaların kaynağı (kod yazmadan yapılan ölçümler)
- Wi-Fi taraması değil: ölçüm aralığında telefonda ve TV'de birkaç tarama var (13:50, 13:52, 14:01),
  20 sn'de bir değil.
- 2 dk ping, saniyede 5, yansıtma kapalı:

| Yön | p95 | maks | > 150 ms |
|---|---|---|---|
| Telefon → ağ geçidi | 16 ms | 23 ms | 0 |
| TV → ağ geçidi | 4,2 ms | 14 ms | 0 |
| Telefon → TV (1. ölçüm) | 100 ms | 271 ms | 3 |
| Telefon → TV (2. ölçüm) | 99 ms | 143 ms | 0 |

  TV kendi başlattığı trafikte hızlı, kendisine gelen trafikte p95 ≈ 100 ms (beacon aralığı 102,4 ms):
  **TV'nin Wi-Fi güç tasarrufunun** tipik izi (erişim noktası paketleri TV uyanana dek bekletir). Henüz
  kanıtlanmadı: `cmd wifi force-low-latency-mode` adb kullanıcısına kapalı (TV'de hiçbir ayar değişmedi);
  doğrulamak için TV uygulamasında `WifiLock` (WIFI_MODE_FULL_LOW_LATENCY) gerekir.
- UDP bu takılmaları çözmez: paketler havada/erişim noktasında bekliyor; TCP'nin sırayı koruması burada
  sorunun kaynağı değil (gönderici ses yaşı ≤ 150 ms; takılma TV'ye varışta).

## Değerlendirme
İki çözüm kodda kalıyor: Oyun modunda gecikmeyi iyileştirdiler, Film'de zararları görülmedi ve takılmada
sesin uygulama kuyruğunda öne geçmesini sağlıyorlar. Ancak Film hedefi (≤ 1/dk) bu ağda bunlarla
karşılanamıyor. Sonraki adım proje sahibinin kararına bırakıldı (kod yazılmadı).
