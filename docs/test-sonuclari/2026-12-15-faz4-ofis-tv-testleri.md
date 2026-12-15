# FAZ 4 — Ofiste Grundig TV ile kapı testleri (15 Aralık 2026)

Durum: **otomatik testlerin hepsi geçti; bir hata bulundu ve giderildi.** Kalanlar proje sahibinin el ile yapacağı iki test:
QR'ı kamerayla okuma ve iki modda hareketli içerikle dinleme.

- Alıcı: Grundig Google TV UHD+ (Android 14), tv-receiver **R8'li release**.
- Gönderici: Galaxy A37 (SM-A376B, Android 17) ve Galaxy Tab S10+ (SM-X820, **Android 17**; güncellenmiş), android-sender R8'li release.
- Ağ: ofis modemi, üç cihaz aynı 5 GHz erişim noktasında (5260 MHz). TV ↔ telefon ping ort. 2,9–6,1 ms.
- İçerik: Ayarlar ana sayfası sürekli kaydırıldı (gönderici ~7,3–7,8 Mbit/sn yolladı).
- Gecikmeler TV'nin kendi ölçümüdür, **panel gecikmesi hariç**.

## Sonuçlar

| Kapı maddesi | Test | Sonuç |
|---|---|---|
| PIN | A37 ve tablet: yanlış PIN ("Kalan deneme: 2", iki ekranda), sonra doğru PIN | **geçti**, ikisi de eşleşti |
| Gecikme | A37 → TV, Oyun / sunum, 130 sn, ~6.500 kare | **geçti**: medyan 49–59 ms, p95 63–67 ms (26 pencerenin hepsi), en yavaş kare 94 ms. Ölçüt: medyan ≤ ~72, p95 ≤ 100 |
| Yeniden bağlanma: Wi-Fi 10 sn kapalı | A37 → TV, 3 koşu | **3/3**: IPv4 sonrası 0,14 / 0,15 / 0,06 sn. Yeniden eşleşme yok. Ölçüt ≤ 5 sn |
| Yeniden bağlanma: TV uygulaması kapatılıp açıldı | A37 → TV, 3 koşu | **3/3**: 1,35 / 0,94 / 1,02 sn. Yeniden eşleşme yok |
| Ekran döndürme | A37 → TV, 10 çevirme | **10/10**: benzerlik yatay 0,970, dikey 0,947 (sınır 0,90) |
| Ekran döndürme | Tablet → TV, 10 çevirme | **10/10**: benzerlik yatay 0,965, dikey 0,956 |
| Durma: "Durdur" | Uygulama önde düğmeden; Ayarlar öndeyken bildirimden; ana ekrandayken bildirimden | **3/3**: servis ve sistem yakalama kaydı kapandı, TV "kullanici durdurdu" aldı, 15 sn'de yeni bağlantı yok |
| Durma: ekran kilidi | Yansıtırken ekran kapatıldı | **geçti**: "Ekran kilitlendiği için Android yansıtmayı durdurdu…" + "Yeniden bağlan" (çalıştı) |
| Tek gönderici | Telefon ↔ tablet devralma, iki yön | **geçti**: "Yansıtma [ad] tarafından devralındı" + "Yeniden bağlan"; yakalama kapandı; 20 sn'de kendiliğinden dönüş yok |
| Tablet | Tablet → TV: "Unut" → PIN ile eşleşme → yansıtma → ses akışı | **geçti**: Film, A/V farkı 12–20 ms |
| Film gecikmesi (ofis listesi) | A37 → TV, Film, 10 dk, ~31.000 kare | **tırmanma yok**: medyan 210 ms; iki ağ takılmasında ~300–356 ms'ye çıkıp 1–2 dk'da geri indi. A/V farkı 9–16 ms, 10 dk'da 6 ses kesintisi |

Hiçbir cihazda çökme kaydı yok. Ses yalnız ölçümle doğrulandı; **kulakla dinleme yapılmadı**.

### Geçersiz sayılan ilk koşular
İlk gecikme, Wi-Fi (3/3) ve TV'yi yeniden açma (2/2) koşularında telefonda "Geliştirici seçenekleri" sayfası açıktı. Android bu
sayfayı ekran paylaşımında **siyah** gösteriyor, yani TV'ye neredeyse boş görüntü gitti. Bu koşular sayılmadı; tablodaki sonuçlar
gerçek içerikle yinelenen koşulardır.

## Bulunan hata: devralmadan sonra TV bekleme ekranına düşüyor ve TDLS temizliği atlanıyor — GİDERİLDİ

**Belirti.** Tablet → telefon devralmasıyla başlayan 10 dk'lık oturumun sonunda telefonda Wi-Fi kapatılıp açıldı. Telefon TV'ye
**10 dakikadan uzun** ulaşamadı ("No route to host", iki yönde ping yok, ikisi de 5 GHz). TV'nin Wi-Fi'si kapatılıp açılınca
hemen düzeldi. TV logunda `TdlsCleaner` satırı yoktu. Ayrıca devralmadan ~7 sn sonra alınan TV görüntüsünde, akış sürerken
"Yansıtma bekleniyor / Son bağlantı: Socket closed" ekranı (QR ile) vardı.

**Neden.** `StreamServer`'da eski göndericinin "ayrıldı" bildirimi ile yeni göndericinin "bağlandı" bildirimi ayrı iş
parçacıklarında, sırasız çalışıyordu. TV'de "ayrıldı" işlemi yavaş (kod çözücü kapatma ~300 ms); yeni cihaz bu sırada
bağlanınca eski işlem bitişte yeni oturumun kaydını siliyordu. O oturum bitince adres bilinmediği için TDLS temizliği yapılmıyordu.
Adım 7'de not edilen "el değiştirirken ~1 sn bekleme ekranı" bu hatanın hafif görünüşüydü.

**Düzeltme.** `tv-receiver/.../stream/StreamServer.kt`: iki bildirim tek kilitle (`mediaEvents`) sıraya sokuldu. Yeni birim testi
(`StreamServerTest`: "devralmada eski oturumun ayrilmasi yeni oturumun baglanmasindan once biter") düzeltmeden önce başarısız,
sonra başarılı. tv-receiver 56/56; `assembleRelease` ve release kontrolü geçti. Yeni kütüphane yok.

**Cihazda doğrulama (düzeltmeli alıcı).**
- Devralma iki yönde: TV her seferinde yeni cihazın oturumunu gösterdi, ayrılan cihaz için "TDLS bozma isteği: kabul=true".
- Aynı senaryo (devralmayla başlayan oturum, Film, 7 dk, Wi-Fi 10 sn kapalı): TDLS temizliği yapıldı, **0,13 sn**'de bağlandı.

Tablodaki Wi-Fi, gecikme, döndürme ve "Durdur" koşuları düzeltmeden **önceki** alıcıyla yapıldı (devralma içermeyen oturumlar).
Düzeltme yalnız bildirim sırasını değiştiriyor; yine de bu koşular yeni alıcıyla yinelenmedi.

## TDLS hakkında öğrenilenler
- Grundig TV de TDLS kullanıyor: yoğun trafikte gönderici için `TDLS: Creating peer entry` logluyor.
- Adım 7'deki ofis sonucu (telefon 0/6) bununla açıklanıyor; "ofis modemi" yargısı yanlıştı. `TdlsCleaner`'lı alıcıyla ofis modeminde
  devralma içermeyen oturumlarda 3/3; devralma hatası giderildikten sonra devralmalı oturumda 1/1. İkinci telefonun
  hotspot'unda test gerekmedi.

## Test sırasında görülenler
- **Tablet kendiliğinden 2,4 GHz'e geçti** ve TV'ye ulaşamadı (modemin bilinen 2,4 ↔ 5 GHz sorunu). Uygulama 15 sn sonra bant
  ipucunu içeren doğru mesajı gösterdi; tablet 5 GHz'e dönünce kendiliğinden bağlandı.
- **"Geliştirici seçenekleri" ekran paylaşımında siyah.** Uygulamadaki "bazı ekranlar siyah görünür" açıklamasıyla uyumlu.
- **Tablet betik dokunmalarını kabul etmedi** ("Input event injection failed"; uygulamadan bağımsız). Tablet yeniden başlatılınca
  düzeldi.
- Bildirimden durdurmada TV bir kez "Gonderici ayrildi: Protokol hatası: Baglanti cerceve ortasinda kesildi" logladı. Oturum
  doğru kapandı ("kullanici durdurdu"); yalnız TV'nin "Son bağlantı" satırındaki metin yanıltıcı (FAZ 5).
- Oyun / sunum modunda ~6 dk'da 4 ses kesintisi sayıldı (dinleme testinde bakılacak).

## Yapılmayanlar
- **QR'ı kamerayla okuma** (R8'li sürüm) ve **iki modda hareketli içerikle dinleme**: proje sahibi yapacak.
- 3 yanlış PIN'de yenileme, süresi dolmuş/kullanılmış QR, TV'de eşleşme silinince ret: bugün yinelenmedi (TV'de adım 4–6'da
  R8'siz, tablet alıcıda adım 10'da R8'li geçti). TV'de eşleşme silmek için debug alıcı gerekir.
- "Durdur" ve ekran kilidi tablet göndericiyle TV'de denenmedi (telefonla denendi).
