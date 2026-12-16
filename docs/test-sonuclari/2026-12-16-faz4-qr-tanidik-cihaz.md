# FAZ 4 — Tanınan cihazda QR denetimi (protokol v1.0.9) ve kapı tablosu (16 Aralık 2026)

Durum: **düzeltme yapıldı, birim testleri ve TV'de cihaz testleri geçti.** FAZ 4 kapısı kapatılmadı; karar proje sahibinde.

## Bulgu (15 Aralık 2026 ofis testi)

TV'nin zaten tanıdığı bir cihaz, kullanılmış bir QR bağlantısını açınca "Eşleşti" görüyordu.

**Nedeni.** Göndericinin QR istemcisi `hello.pairing` göndermiyordu (PIN istemcisi gönderiyor). TV cihazı tanıdığı için
bunu normal bağlantı saydı ve QR yoluna hiç girmedi. 16 Aralık'ta tanınan tabletle yinelendi: TV logunda yalnız
"Eslesmis gonderici kabul edildi" vardı; "QR ile eslesti" ya da "QR eslesmesi reddedildi" satırı yoktu.

**TV'de ne değişiyordu (koda ve loga göre):**
- Yeni cihaz kaydı açılmıyordu. Ad, eşleşme tarihi ve parmak izi değişmiyordu. QR tüketilmiyordu.
- QR anahtarları diske hiç yazılmadığı için anahtar kaydı da yoktu.
- Bağlantı normal bağlantı sayılıyordu: geçmişe 1 kayıt ekleniyor, cihazın "son bağlantı" zamanı güncelleniyordu.
- Aynı cihaz o sırada yansıtıyorsa yansıtması kısa bir an kesilip yeniden bağlanırdı. Bu koddan çıkarımdır, cihazda
  denenmedi.
- Yetki açığı değildi: TV'nin tanımadığı cihaz kullanılmış ve süresi dolmuş QR'la reddediliyordu.

## Düzeltme

| Dosya | Değişiklik |
|---|---|
| `android-sender/.../pairing/QrPairingClient.kt` | QR eşleşmesi `hello(pairing=true)` gönderir. Eşleşme bağlantısında `hello_ack(paired=true)` gelirse protokol hatası sayar (önceden doğrudan "Eşleşti" diyordu). |
| `docs/protokol.md` | v1.0.9: bölüm 3.2 akışı ve sürüm notu. Mesaj biçimi aynı; telin sürüm numarası (1) değişmedi. |
| `android-sender/.../pairing/QrPairingClientTest.kt` (yeni) | QR istemcisi `pairing=true` gönderiyor ve TV'nin QR reddini iletiyor (TLS ile). **Düzeltme geri alınınca başarısız oldu** (`pairing` denetiminde), düzeltmeyle geçti. |
| `tv-receiver/.../stream/StreamServerQrTest.kt` (yeni) | TLS'li sunucu ve gerçek `QrGate` ile tanınan cihaz: geçerli QR yeniden eşleşir; aynı QR ikinci kez ve süresi dolmuş QR `qr_invalid` alır; reddedilen QR kayıt yazmaz; eşleşme bağlantısı oturum açmaz. |
| `tv-receiver/app/src/test/resources/tls/` | Gönderici testlerindeki test sertifikaları (`receiver.p12`, `sender.p12`) kopyalandı. |

TV'de kod değişikliği yok: alıcı, eşleşme bağlantısında oturum açmamayı 12 Aralık'tan beri (v1.0.8) doğru yapıyor.
**Alıcı APK'sı değişmedi** (sha1 `c3968ca2…`). Yeni kütüphane yok.

## Derleme ve testler

- android-sender: `assembleRelease check` geçti, release kontrolü geçti, birim testleri 71/71.
- tv-receiver: birim testleri 57/57.
- Yeni gönderici APK'sı: 4.028.316 bayt, sha1 `1890227e448af5a1d1445e3883299010457fd509`. R8 `mapping.txt` derleme klasöründe.

## Cihaz testleri (Galaxy Tab S10+ gönderici → Grundig Google TV)

- Gönderici: yeni release (sha1 `1890227e…`). Alıcı: R8'li release (sha1 `c3968ca2…`). İkisi de cihazdaki dosyadan doğrulandı.
- Ağ: ofis, 5 GHz (5260 MHz).
- QR bağlantıları TV ekranından çözülüp telefonun kamerasının yapacağı gibi uygulamaya verildi; onay penceresinde "Eşleş"e
  basıldı.
- Yeni A37 bağlanmadığı için testler tabletle yapıldı. R6GL700148A'ya yükleme yapılmadı.

### QR

| Durum | Sonuç |
|---|---|
| Tanınan cihaz, kullanılmış QR | **reddedildi**: "QR kodunun süresi dolmuş veya kullanılmış…"; TV "Eslesme baglantisi" → "QR eslesmesi reddedildi" |
| Tanınan cihaz, süresi dolmuş QR | **reddedildi** (aynı mesaj) |
| Tanınan cihaz, geçerli QR | **eşleşti**: TV "QR ile eslesti" (yeniden eşleşme, PIN yoluyla aynı) |
| Tanınan cihaz, bir önceki satırda kullanılan QR | **reddedildi** |
| Tanınmayan cihaz (uygulama verisi silindi, yeni kimlik), kullanılmış QR | **reddedildi**; TV'de oturum açılmadı |
| Tanınmayan cihaz, süresi dolmuş QR | **reddedildi** |
| Tanınmayan cihaz, geçerli QR | **eşleşti** |

### Kısa genel kontrol

| Test | Sonuç |
|---|---|
| Bağlanma + yansıtma, Film, kaydırılan Ayarlar, 45 sn | **geçti**: ~2.400 kare, medyan 203–210 ms, p95 ≤ 220 ms (panel hariç) |
| Ses | **akıyor**: ~250 paket / 5 sn, A/V farkı 26 ms, kesinti 0 (ölçümle; kulakla dinlenmedi) |
| Wi-Fi 10 sn kapat-aç | **geçti**: ağ geldikten **0,16 sn** sonra kendiliğinden devam; yeniden eşleşme yok; TDLS temizliği yapıldı |
| "Durdur": uygulama ön planda, ekrandaki düğme | **geçti** |
| "Durdur": uygulama ön planda, bildirimden | **geçti** |
| "Durdur": uygulama arka planda (Ayarlar önde), bildirimden | **geçti** |
| "Durdur": uygulama arka planda (ana ekran), bildirimden | **geçti** |
| "Durdur": arka plandan dönüş (20 sn), ekrandaki düğme | **geçti** |

Her "Durdur" koşusunda yakalama servisi ve sistemin ekran yakalama kaydı kapandı, TV "kullanici durdurdu" aldı, 15 sn içinde
yeni bağlantı veya yeniden deneme olmadı. Tablet göndericiyle TV'de "Durdur" ilk kez denendi (15 Aralık'ta telefonla).
Hiçbir cihazda çökme kaydı yok.

## FAZ 4 kapı tablosu (16 Aralık 2026)

- Alıcı: bütün satırlarda tv-receiver R8'li release, commit `4bfbe56`, sha1 `c3968ca2…`, Grundig Google TV.
- Gönderici:
  - **G1** = R8'li release, sha1 `52b62210…` (adım 10'dan beri; 15 Aralık testleri).
  - **G2** = v1.0.9, sha1 `1890227e…`. G1'den tek farkı QR istemcisi.
- Belgeler:
  - **O** = 2026-12-15-faz4-ofis-tv-testleri.md
  - **Q** = bu belge

| Madde | Sonuç | Gönderici | Cihazlar | Belge |
|---|---|---|---|---|
| Güvenlik | geçti: kasıtlı debug sınıfı derlemeyi durdurdu; geri alınınca geçti; release'te şifresiz bağlantı yok | alıcı derlemesi; G2 `assembleRelease check` geçti | derleme | O ("Güvenlik"), Q |
| PIN | geçti: doğru/yanlış, 3 yanlışta yeni PIN, eski PIN reddi, kamera izni reddedilmişken PIN | G1 | A37 → TV | O |
| QR | geçti: eşleşme, kullanılmış ve süresi dolmuş QR reddi (tanınan ve tanınmayan cihaz), izin "QR tara"dan önce istenmiyor, kamerayla okuma (proje sahibi) | G2 (QR testleri); G1 (izin, kamera) | tablet → TV; A37 → TV | Q; O |
| Yetki | geçti: eşleşmemiş cihaz reddi; TV'de eşleşme silinince ret + "Yeniden eşleşin" | G1; G2 (tanınmayan cihaz) | A37 → TV; tablet → TV | O; Q |
| Yerel kayıt | geçti: geçmiş 50'de duruyor; özel anahtar, QR anahtarı, PIN yok | G1 | A37, tablet, TV | O |
| Ses | proje sahibi onayladı (iki mod, hareketli içerik, 16:20 sonrası); G2'de ses ölçümle akıyor | G1; G2 | A37 → TV; tablet → TV | O; Q |
| Yeniden bağlanma | geçti: Wi-Fi 4/4 (en uzun 0,29 sn) + G2 ile 1/1 (0,16 sn); TV yeniden açılınca 3/3 (en uzun 1,11 sn) | G1; G2 | A37 → TV; tablet → TV | O; Q |
| Ekran döndürme | geçti: 10/10 ve 10/10 | G1 | A37 → TV, tablet → TV | O |
| Durma | geçti: "Durdur" 5 durum (G1 telefonla, G2 tabletle), ekran kilidi | G1; G2 | A37 → TV; tablet → TV | O; Q |
| Tek gönderici | geçti: iki yönde devralma, 20 sn'de dönüş yok | G1 | A37 ↔ tablet → TV | O |
| Tablet | geçti: QR ile eşleşme + yansıtma + ses (G1 ve G2) | G1; G2 | tablet → TV | O; Q |
| Gecikme | geçti: Oyun / sunum medyan 51,7–59,2 ms, p95 61,7–70 ms (ölçüt ≤ ~72 / ≤ 100; panel hariç) | G1 | A37 → TV | O |

G2'yle yinelenmeyen satırlar G1'le yapıldı. G2'deki tek değişiklik QR eşleşme istemcisidir; yansıtma, ses, gecikme,
döndürme ve devralma kodu aynıdır. G2 APK'sı R8'le yeniden derlendiği için bayt düzeyinde farklıdır.

## Yapılmayanlar
- G2 ile gecikme (Oyun / sunum), döndürme, devralma ve ekran kilidi yinelenmedi.
- G2 ile telefon (A37) testi yapılmadı: yeni A37 testler sırasında bağlı değildi.
- G2 ile kulakla dinleme yapılmadı (ses yalnız ölçümle).

## Not
Tabletin gönderici verisi tanınmayan cihaz testi için yeniden silindi; tablet TV ile QR'la yeniden eşleşti (TV'deki yeni
parmak izi `df05…`). Evdeki tablet alıcıyla eşleşme yine gerekir.
