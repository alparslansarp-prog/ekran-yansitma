# FAZ 5 adım 1 — TV ekranı yalnız yansıtma sürerken açık (19 Aralık 2026)

**Sonuç: geçti, bir sınırla: ekran koruyucudayken bağlanan telefonun görüntüsü, kumandada bir tuşa basılınca görünür.**

- Cihazlar: Galaxy A37 5G (gönderici, `226739f7…`) → Grundig Google TV (alıcı, sha1 `40aa8cb2…`, R8'li release, debug
  anahtarıyla imzalı). Ofis Wi-Fi.
- Test için TV'nin ekran koruyucu süresi geçici olarak 30–60 sn yapıldı; sonra 10 dakikaya geri alındı.
- Alıcı birim testleri: 58 geçti (yeni: ekran koruyucu açıkken sunucu kapanmaz).

## Değişiklik

- `FLAG_KEEP_SCREEN_ON` artık yalnız yansıtma sürerken pencereye veriliyor (TV kalite maddesi TV-BY).
- Ekran koruyucu açılınca uygulama arka planda sayılıyor. 60 sn sonra sunucu ve keşif yayını kapanıyordu; artık ekran
  koruyucu açıkken kapanmıyor (`Screensaver`, `BackgroundShutdown.keepAlive`).

## Cihaz sonuçları

| Durum | Sonuç |
| --- | --- |
| Boşta bekleme | Ekran koruyucu açıldı |
| Ekran koruyucuda 150 sn, sonra telefondan "Bağlan" | TV listede, bağlantı kuruldu |
| Bağlandı, tuşa basılmadı | TV ekran koruyucuda kaldı, görüntü yok |
| Kumandada tuş | Ekran koruyucu kapandı, görüntü geldi |
| Yansıtma sırasında (60 sn zaman aşımı, 100 sn) | Ekran koruyucu açılmadı |
| "Durdur" sonrası | Ekran bırakıldı; 30 sn zaman aşımıyla ekran koruyucu açıldı |
| Ekran koruyucusuz bağla / durdur, 2 tur | Bayrak yansıtmada var, durunca yok |

## Bulunan sorunlar

1. **Ekran kendiliğinden uyandırılamıyor.** Android 14'ten beri `TURN_SCREEN_ON` izni uygulamalara kendiliğinden
   verilmiyor (TV'de `granted=false`; uyandırma çağrısı etkisiz kaldı). Uyandırma kodu ve izin kaldırıldı. Ekran
   koruyucudayken PIN gerekirse PIN de ancak tuşa basılınca görünür (PIN yolu bu durumda denenmedi).
2. **Ekran tutma bayrağı takılıyordu** (düzeltildi): `View.keepScreenOn` ile, ekran koruyucudayken başlayan yansıtma
   durdurulduktan sonra bayrak pencerede kalıyordu. Pencere bayrağına geçildi. Mekanizma incelenmedi.
3. Boşta beklemede bir denemede (60 sn zaman aşımı, 180 sn) ekran koruyucu açılmadı; nedeni bilinmiyor. Sonraki
   denemelerde 30 sn zaman aşımıyla açıldı.
