# FAZ 3 — Ses aktarımı ve ses gecikmesi (tablet alıcı, Wi-Fi)

**Tarih:** 9 Aralık 2026
**Önemli:** Alıcı Galaxy Tab S10+ **tablettir, TV değildir.** Bu sonuçlar TV gecikmesi olarak raporlanamaz.

## Düzen
- Gönderici: Galaxy A37 (telefon), debug derlemesi, şifresiz TCP (47800).
- Alıcı: Galaxy Tab S10+ (tablet), debug derlemesi.
- Ağ: paylaşımlı ofis Wi-Fi, iki cihaz da 5 GHz (5320 MHz), RSSI −55…−66 dBm.
- Ses: AudioPlaybackCapture → Opus 48 kHz stereo 128 kbit/sn, 20 ms paket → alıcıda Opus çözücü →
  düşük gecikmeli AudioTrack.
- Kaynak: debug-only test sinyali ekranı (`TestSignalActivity`): her saniyenin başında 100 ms 1 kHz bip,
  bip telefonun hoparlöründen çıktığı anda ekran beyaz yanar. Her koşu 40 sn.

## Ölçüm yöntemleri
1. **pts tabanlı:** alıcıda çalma anı (AudioTrack zaman damgası) − (pts − saat farkı).
   pts'nin doğruluğuna bağlıdır.
2. **Bip tabanlı (pts'den bağımsız):** telefon her bipin hoparlöre çıkış anını kaydeder; alıcı çaldığı
   seste sessizlikten sonraki ilk yüksek örneği bulur, çalma anını saat farkıyla telefon saatine
   çevirir. Fark = uçtan uca ses gecikmesi. Saat farkı hatası ≤ RTT/2 (bu koşuda ≤ ~7 ms).
   Telefonun hoparlör zaman damgasına güvenir; ekrandan/hoparlörden kamera/mikrofonla doğrulanmadı.

## Sonuçlar

| Koşu | Değişiklik | Ses (pts) medyan | Ses (bip) medyan / p95 | Görüntü medyan | Not |
|---|---|---|---|---|---|
| aud2 | ilk sürüm (AudioTrack tamponu 128 ms) | 224 ms | — | 50 ms | tampon 85–98 ms |
| aud3 | kullanılan tampon 100 ms, 80 ms üstü atılır | 143 ms | — | 47 ms | kesinti 0 |
| aud9 | aynı + bip ölçümü | 135 ms | **234 / 256 ms** | — | pts ~100 ms iyimser çıktı |
| aud10 | pts gerçek yakalama anına eşlendi | 166–180 ms | **214 / 241 ms** | 49 ms (p95 68) | kesinti 12 / 40 sn |

Son koşuda bölümler (yaklaşık):
- Telefonda yakalama → uygulamanın okuması: medyan ~89 ms. `AudioRecord` zaman damgası, örneğin
  okunmadan ~70 ms önce sistemde (uzak alt karıştırıcı / remote submix) beklediğini gösteriyor.
  Okuma döngüsü geride kalmıyor (okuma 13–17 ms bekliyor), yani bu birikme uygulamanın değil sistemin.
- Ağ: ~5–15 ms.
- Alıcı: çalma tamponu 20–65 ms + ses donanımı.
- pts tabanlı ile bip tabanlı arasında kalan ~40 ms fark açıklanamadı (sistem zaman damgası kaynaklı
  olabilir); bu yüzden bip tabanlı sonuç esas alınır.

## Bulunan ve düzeltilen hatalar
- AudioTrack en küçük tamponu tablette 128 ms çıktı → kullanılan kısım 100 ms'ye indirildi, birikme
  sınırı 120 → 80 ms. Ses gecikmesi 224 → 143 ms (pts tabanlı).
- `c2.android.opus.encoder` çıkış pts'sini ilk girdinin pts'si + örnek sayısı olarak üretiyor; gerçek
  yakalama zamanından ~100 ms saptı. Çıkış, örnek konumu üzerinden gerçek yakalama anına eşlendi.
- Göndericide eski parçaları atma denendi, geri alındı: kodlayıcının örnek sayacı kaydı (pts 43 sn saptı)
  ve gecikme azalmadı (birikme sistemde, uygulamada değil).

## Değerlendirme
- Ses aktarımı çalışıyor (tabletten bip duyuluyor; 40 sn'de 40/40 bip alındı).
- Ses görüntüden ~165 ms geride (214 − 49). İnsanlar ~125 ms'den fazla gecikmeyi fark eder
  (ITU-R BT.1359); film/video izlerken dudak senkronu bozuk görünür.
- Sesin ~90 ms'si Android'in yakalama hattında; uygulama tarafında en fazla ~30–40 ms daha
  kazanılabilir (alıcı tamponu, kesinti riskiyle). Senkron için görüntünün geciktirilmesi gerekecek.
- Kesintiler: son koşuda 40 sn'de 12 (alıcı tamponu küçüldükçe artıyor). Dinleme testi yapılmadı.

## Açık
- Aynı ölçüm **Google TV** üzerinde (FAZ 3 kapısı).
- A/V senkron kararı (protokol bölüm 8, soru 3).
- Kamera/mikrofonla ekrandan ekrana doğrulama.
