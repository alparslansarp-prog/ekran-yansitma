# Arayüz yenileme, adım 3: kapalı test öncesi düzeltmeler ve cihaz turu (22 Aralık 2026)

Yalnız görünüm ve düzen değişti; protokol ve bağlantı mantığına dokunulmadı.
APK'lar (yerel release, debug anahtarıyla imzalı): gönderici sha1 `9490a550…`, alıcı `e36df816…`; cihazlarda doğrulandı.
`testDebugUnitTest assembleRelease check` iki uygulamada geçti (release kontrolü dahil).

## Düzeltmeler

1. **Alt kenar.** Ana ekran ve Ayarlar'da kaydırma alanı gezinme çubuğunun üstünde biter; içerik çubuğun
   altına girmez. Üç düğmeli ve hareketle gezinmede denendi (`tel-01`, `tel-01c`, `tel-02`, `tel-02c`).
   Önceki görüntülerdeki "kesik" görünüm, sayfanın ekrandan uzun olup kaymasından geliyordu; 2. madde ve
   aşağıdaki kısaltma ile ilk açılış ve hazır ekranı A37'de kaydırmadan sığıyor.
   Sığmayan tek durum: eşleşmiş TV ağda yokken "Yine de bağlanmayı dene" çıktıktan sonra en alttaki
   küçük not kaydırınca görünür (`tel-29b`).
2. **"Oynatma modu"** eşleşmiş TV yokken gizli; ilk eşleşmeden sonra görünür. İlk açılışta ağdaki TV'ler ve
   "PIN ile eşleş" kaydırmadan görünüyor; yazı tipi 1,3 katında da (`tel-01b`).
3. **Eşleşmiş TV ağda yokken** düğme soluk, etiketi "TV aranıyor", basılamaz; TV bulununca kendiliğinden
   "Yansıt" olur. Eski davranış (cihazda görüldü): "Yansıt"a basınca paylaşım penceresi açılıyor, yakalama
   başlıyor, son bilinen adres deneniyor ve "TV'deki Feyluno TV uygulaması kapalı…" uyarısıyla TV açılana
   kadar bekliyordu.
   **Ek (onay bekliyor):** 8 sn sonra düğmenin altında "Yine de bağlanmayı dene" çıkar. Neden: bazı modemler
   TV'nin ağ yayınını geçirmez; orada TV listede hiç görünmez ama QR ile eşleşilip bağlanılabilir. Düğme
   yalnız keşfe bağlanırsa bu ağlarda eşleşmiş TV'ye hiç yansıtılamaz.
4. **Başlık.** Bağlantı yokken "BAĞLANTI BEKLENİYOR", gelince "YANSITILIYOR" (`linkWaiting`, birim testli).
   TV uygulaması kapalı ve telefon Wi-Fi'si kapalı durumlarında cihazda görüldü (`tel-20`, `tel-23`).
   İlk bağlantı kurulurken de kısa süre "BAĞLANTI BEKLENİYOR" görünür.
5. **Eşleşme penceresi:** başlık "Eşleşti", gövde "Yansıtmak için Yansıt'a basın." (PIN ve QR; `tel-28`).

## Küçük işler (hepsi yapıldı)

- Ayarlar'ın altında yardım satırı ve sürüm: "Yansıtırken açılan pencerede “Tüm ekranı paylaş”ı seçin; yoksa
  TV'de yalnızca tek bir uygulama görünür." / "Sürüm 0.9.0 (1)". Sürüm kodu 1 duruyor (Play'e hiç yüklenmedi).
- QR taramada ortada 240 dp turkuaz kare çerçeve (yalnız yol gösterir; kod her yerde okunur) (`tel-04`).
- TV'de PIN gösterilirken "Kameranız yoksa PIN…" notu gizli (`tv-04`).
- Ses izni yok uyarısında "Ayarları aç": telefonun uygulama ayarları sayfasını açar (`tel-26`). İzin
  verildikten sonra sesin o oturumda kendiliğinden başlayıp başlamadığı denenmedi.
- PIN'de altıncı hane girilince kendiliğinden denenir; "Eşleş" düğmesi de durur. Yanlış ve doğru PIN'le görüldü.

## Cihaz turu: Galaxy A37 5G → Grundig Google TV (ofis Wi-Fi, 5 GHz)

| Madde | Sonuç |
|---|---|
| PIN | Yanlış PIN reddedildi ("Kalan deneme: 2"), doğru PIN eşleşti |
| Yansıt / mod değişimi | Çalıştı; iki modda oturum açıldı |
| "Durdur" (5 durum: ön planda düğme, ön planda bildirim, başka uygulama öndeyken bildirim, ana ekranda bildirim, arka plandan dönüp düğme) | 5/5: servis ve ekran yakalama kaydı 0, TV'de sonrasında yeni bağlantı yok |
| Wi-Fi 10 sn kapat-aç (kaydırılan içerik) | 6 koşu: 6,71 / 0,10 / 0,08 / 0,21 / 0,14 / ~0 sn. **5/6 ≤ 5 sn.** |
| Ekran döndürme | 10/10 doğru oran, çökme yok |
| Gecikme, Oyun / sunum (YouTube, 150 sn) | Görüntü medyan 49,4 ms (pencereler 42–55), p95 medyanı 56,8 ms; ağ medyan 15,5 ms |
| Gecikme, Film (YouTube, 150 sn) | Görüntü medyan 276 ms, ses 286 ms, ses-görüntü farkı medyan 9,6 ms (en çok 40) |

Gecikme rakamları panel hariçtir (TV'nin kod çözücü çıkışına kadar).

- **Wi-Fi ilk koşu 6,7 sn (ölçüt ≤ 5 sn):** o anda ağ yavaştı; TLS el sıkışmaları 1,2 sn sürdü (olağan
  koşularda oturum 0,1–0,2 sn'de açıldı), ardından ~15 sn "bayat kare" uyarıları geldi. Sonraki beş koşu
  sorunsuz. Bağlantı kodu bu adımda değişmedi; yine de kapalı testten önce bir kez daha bakılmalı.
- Oyun / sunum'da bir pencerede p95 3,9 sn (başlangıç penceresi). Ses kesinti sayacı 150 sn'de Oyun 14,
  Film 8 (FAZ 8 ses maddesi; kulakla dinlenmedi).

## Yapılamayanlar

- **Tablet → TV ve devralma:** yeni gönderici tablete kuruldu, ama tablet adb dokunuşlarını işlemedi ve
  uygulamalar öne gelmedi (takılı "RecentsTransitionOverlay" penceresi; Feyluno'ya özgü değil, Ayarlar da
  açılmadı). Tablet yeniden başlatılınca denenecek. Tablette görülen tek şey: ilk açılış ekranı yatayda
  düzgün yerleşiyor.
- **QR ile eşleşme:** kamerayla okutma proje sahibinde.
- Kulakla dinleme, ekran kilidi, ekran koruyucu uyarısı bu turda yok.

## Test sırasında değişen ve geri alınan cihaz ayarları

Telefon: yazı tipi ölçeği (1,3 → 1,0), gezinme türü (hareket → üç düğme), "şarjdayken ekran açık" (açıldı →
kapalı), kamera/ses izni (geri verildi), Wi-Fi (açık). Eşleşme iki tarafta silinip PIN ile yeniden kuruldu.
Tablet: "şarjdayken ekran açık" (geri kapalı); TV ile eşleşmedi.

## Görüntüler

`docs/ekranlar/yeni/`: yenilenen `tel-01`, `tel-02`, `tel-03`, `tel-04`, `tel-10`, `tel-20`, `tel-23`,
`tel-26`, `tel-28`, `tel-29`, `tv-04`; yeni `tel-01b` (büyük yazı), `tel-01c` ve `tel-02c` (hareketle
gezinme), `tel-29b` ("Yine de bağlanmayı dene").
