# Play Console'a yapıştırılacak metinler (alan alan)

Bu dosya, Play Console'da dolduracağınız alanları sırasıyla verir. Kutulardaki metinler onaylı metinlerdir
(kaynak: `magaza-sayfasi.md`, `veri-guvenligi.md`, `icerik-ve-hedef-kitle.md`, `on-plan-servisi-ve-izinler.md`);
kutunun içini olduğu gibi kopyalayın. İki uygulama ayrı ayrı oluşturulur: önce **gönderici**, sonra **alıcı**.

**Kural: onayınız olmadan Play'e hiçbir paket yüklenmez.** Bu dosyadaki alanları doldurmak yükleme değildir, ama
"İncelemeye gönder" düğmesine basmadan önce durun.

Formlardaki soruların güncel metni Play Console'da farklı çıkabilir; bir soru aşağıdakilere uymuyorsa cevaplamadan
bana gösterin.

## Durum (24 Aralık 2026, proje sahibinin bildirimi)

İki uygulama için Play Console'da **girildi ve kaydedildi:**

| Bölüm | Durum |
| --- | --- |
| 1. Uygulama oluşturma (ad, dil, uygulama, ücretsiz) | **girildi** |
| 2a / 2b. Mağaza metinleri (ad, kısa ve tam açıklama) | **girildi** |
| 2c. Görseller | **girilmedi** (telefon görselleri A37 ile çekilecek; onaysız yükleme yok) |
| 3. Kategori (Araçlar), e-posta `destek@feyluno.com`, web sitesi | **girildi** |
| 4a. Gizlilik politikası adresi | **girildi** |
| 4c. Reklamlar: yok | **girildi** |
| 4d. İçerik derecelendirmesi | **girildi**; sonuç PEGI 3 / tüm yaşlar |
| 4e. Hedef kitle: 18 ve üzeri | **girildi** |
| 4f. Veri güvenliği: veri toplanmıyor | **girildi** |
| 4g. Reklam kimliği: kullanılmıyor | **girildi** (manifest doğrulaması aşağıda) |
| 4b, 4g'nin kalanı, 4h | on beyanın parçası olarak **girildi** (proje sahibi: "on beyan kaydedildi") |
| 5. Test kanalı, paket yükleme | **yapılmadı**; tur temiz çıkıp onay verilince |

Reklam kimliği doğrulaması (24 Aralık 2026, sürüm 0.9.3): iki uygulamanın release birleştirilmiş manifestinde
`com.google.android.gms.permission.AD_ID` izni **yok** (ayrıntı: `docs/test-sonuclari/2026-12-24-siyah-ekran-ve-d.md`).

---

## 1. Uygulama oluşturma (her uygulama için)

| Alan | Gönderici | Alıcı |
| --- | --- | --- |
| Uygulama adı | `Feyluno: TV'ye Ekran Yansıtma` | `Feyluno TV: Ekran Alıcısı` |
| Varsayılan dil | Türkçe (tr-TR) | Türkçe (tr-TR) |
| Uygulama mı, oyun mu | Uygulama | Uygulama |
| Ücretli mi | Ücretsiz | Ücretsiz |

Paket adı ilk pakette belli olur ve sonra **değişmez**: gönderici `com.feyluno.sender`, alıcı `com.feyluno.receiver`.

## 2. Mağaza girişi → Ana mağaza girişi

### 2a. Gönderici

Uygulama adı (29 karakter, sınır 30):

```
Feyluno: TV'ye Ekran Yansıtma
```

Kısa açıklama (78 karakter, sınır 80):

```
Telefon veya tablet ekranınızı aynı Wi-Fi'deki Android TV'ye sesiyle yansıtın.
```

Tam açıklama (sınır 4000):

```
Telefonunuzun veya tabletinizin ekranını Android TV ya da Google TV'nize yansıtın. Fotoğraflarınızı, sunumunuzu veya oyununuzu büyük ekranda, sesiyle birlikte görün. Telefonda ve tablette çalışır.

ÖNEMLİ: Bu uygulama tek başına çalışmaz. TV'nize "Feyluno TV" alıcı uygulamasını da kurmanız gerekir (Android TV / Google TV, Android 11 ve üzeri). Telefon ve TV aynı Wi-Fi ağında olmalıdır.

Nasıl kullanılır
1. TV'de alıcı uygulamayı açın.
2. Telefonda bu uygulamayı açın; TV listede kendiliğinden görünür.
3. İlk seferde TV'deki QR kodu okutun ya da TV'de görünen 6 haneli PIN'i girin.
4. "Yansıt"a basın. Durdurmak için uygulamadaki veya bildirimdeki "Durdur"a basın.

Özellikler
• Ekran ve cihazda çalan ses birlikte yansıtılır.
• İki mod: "Film" (ses ve görüntü eşzamanlı) ve "Oyun / sunum" (daha az görüntü gecikmesi).
• Telefonu çevirdiğinizde TV'deki görüntü yatay / dikey duruma uyar.
• Wi-Fi kısa süre kesilirse bağlantı kendiliğinden devam eder.
• Bir kez eşleşen TV'ye sonraki seferlerde yeniden kod girmeden bağlanırsınız.

Gizlilik
• Görüntü ve ses yalnızca evinizdeki ağ üzerinden, doğrudan telefonunuzdan TV'nize gider. Arada sunucu yoktur; internete gönderilmez.
• Bağlantı şifrelidir (TLS 1.3). Eşleşmemiş bir cihaz TV'nize bağlanamaz.
• Hesap açmanız gerekmez. Uygulama reklam göstermez ve kullanım verisi toplamaz.
• Mikrofonunuz dinlenmez. Android'in "ses kaydı" izni, cihazda çalan sesi TV'ye aktarabilmek için istenir.
• Kamera izni yalnızca "QR tara"ya bastığınızda istenir; izin vermezseniz PIN ile eşleşebilirsiniz.

Bilmeniz gerekenler
• Film ve dizi uygulamalarının korumalı videoları ile bazı banka ekranları TV'de siyah görünür. Bu, o uygulamaların kendi korumasıdır.
• Bazı uygulamalar sesini paylaşmaz; o uygulamaların sesi TV'ye gitmez.
• Görüntü kalitesi ve akıcılık Wi-Fi'nizin durumuna bağlıdır. 5 GHz ağ önerilir.
• Android 10 ve üzeri gerekir.
```

### 2b. Alıcı

Uygulama adı (25 karakter, sınır 30):

```
Feyluno TV: Ekran Alıcısı
```

Kısa açıklama (78 karakter, sınır 80):

```
Android TV için alıcı: telefon ve tablet ekranınızı TV'nizde sesiyle gösterir.
```

Tam açıklama (sınır 4000):

```
Android TV ve Google TV için ekran yansıtma alıcısı. Telefonunuzdaki veya tabletinizdeki "Feyluno" uygulamasından gönderilen ekranı ve sesi TV'nizde gösterir. Android tablette de çalışır.

ÖNEMLİ: Bu uygulama tek başına çalışmaz. Android telefonunuza veya tabletinize "Feyluno" gönderici uygulamasını kurmanız gerekir. Telefon ve TV aynı Wi-Fi ağında olmalıdır.

Nasıl kullanılır
1. TV'de bu uygulamayı açın. Ekranda bir QR kod görünür.
2. Telefondaki uygulamada TV'nizi seçin; QR kodu okutun veya TV'de görünen 6 haneli PIN'i girin.
3. Telefonda "Yansıt"a basın.

Gizlilik
• Görüntü ve ses yalnızca evinizdeki ağ üzerinden gelir; internete gönderilmez, kaydedilmez.
• Bağlantı şifrelidir. Yalnızca sizin eşleştirdiğiniz cihazlar TV'nize bağlanabilir.
• Art arda yanlış PIN girilirse PIN ile eşleşme bir süre kapanır.
• Hesap gerekmez, reklam yoktur.

Bilmeniz gerekenler
• Korumalı videolar (film ve dizi uygulamaları) ve bazı banka ekranları siyah görünür.
• Aynı anda bir cihaz yansıtabilir; yeni bağlanan cihaz öncekinin yerini alır.
• Android TV / Google TV, Android 11 ve üzeri gerekir.
```

### 2c. Görseller (dosyalar `docs/play/gorseller/` ve `docs/marka/`)

| Alan | Gönderici | Alıcı | Durum (24 Aralık 2026) |
| --- | --- | --- | --- |
| Uygulama simgesi 512×512 | `docs/marka/play-simge-512.png` | aynı dosya | onaylı |
| Öne çıkan görsel 1024×500 | `one-cikan-gorsel-telefon.png` | `one-cikan-gorsel-tv.png` | onaylı |
| Telefon ekran görüntüleri | `telefon-0…4` | — | 2, 3 ve 4 onaylı (4 yeniden düzenlendi); 0 ve 1 telefonla yeniden çekilecek |
| TV ekran görüntüleri 1920×1080 | — | `tv-1-yansitma.png`, `tv-2-bekleme.png` | tv-2 onaylı; tv-1 telefonla yeniden çekilecek |
| TV banner'ı 1280×720 | — | `tv-banner-1280x720.png` | onaylı |

## 3. Mağaza ayarları

| Alan | Gönderici | Alıcı |
| --- | --- | --- |
| Uygulama kategorisi | Araçlar | Araçlar |
| Etiketler | (isteğe bağlı; boş bırakılabilir) | (boş) |
| E-posta adresi (herkese görünür) | `destek@feyluno.com` | `destek@feyluno.com` |
| Telefon | boş | boş |
| Web sitesi | `https://feyluno.com` | `https://feyluno.com` |

Destek adresi `destek@feyluno.com` (24 Aralık 2026; iki uygulama için Play Console'da kaydedildi).

## 4. Uygulama içeriği (Politika → Uygulama içeriği)

Aşağıdaki cevaplar iki uygulama için aynıdır (ön plan servisi beyanı dışında).

### 4a. Gizlilik politikası

```
https://feyluno.com/gizlilik
```

### 4b. Uygulama erişimi

Seçim: "Tüm işlevler özel erişim olmadan kullanılabilir" (giriş, hesap yok). Not alanı varsa:

```
Bu uygulama iki parçalıdır: Android telefon/tablet için gönderici ve Android TV / Google TV için alıcı. Tek başına bir parça yalnızca bekleme ekranını gösterir. Giriş veya hesap yoktur. Deneme için: iki uygulamayı aynı Wi-Fi ağındaki bir telefona ve bir Android TV'ye kurun, TV'de alıcıyı açın, telefonda TV'yi seçip TV'de görünen 6 haneli PIN'i girin ve "Yansıt"a basın. Uçtan uca kullanım videosu: [bağlantı].
```

İngilizce istenirse:

```
This app has two parts: a sender for Android phones/tablets and a receiver for Android TV / Google TV. Each part alone shows only a waiting screen. There is no login or account. To test: install both apps on a phone and an Android TV on the same Wi-Fi network, open the receiver on the TV, select the TV in the phone app, enter the 6-digit PIN shown on the TV and tap "Yansıt" (Mirror). End-to-end video: [link].
```

`[bağlantı]` / `[link]`: çekeceğiniz videonun adresi (senaryo: `on-plan-servisi-ve-izinler.md`).

### 4c. Reklamlar

"Uygulamanız reklam içeriyor mu?" → **Hayır**

### 4d. İçerik derecelendirmesi (IARC anketi)

| Soru konusu | Cevap |
| --- | --- |
| E-posta adresi | `destek@feyluno.com` |
| Kategori | Yardımcı uygulama / araç (oyun değil) |
| Şiddet, cinsellik, kaba dil, uyuşturucu, kumar | Hayır |
| Kullanıcıların birbirleriyle iletişimi veya içerik paylaşımı | Hayır |
| Konum paylaşımı | Hayır |
| Dijital satın alma | Hayır |
| İnternete kısıtsız erişim (tarayıcı) | Hayır |

Yansıtılan içerik kullanıcının kendi ekranıdır. Ankette bunu soran bir soru çıkarsa cevaplamadan gösterin.

### 4e. Hedef kitle ve içerik

| Soru | Cevap |
| --- | --- |
| Hedef yaş grubu | Yalnız **18 ve üzeri** |
| Uygulama çocukların ilgisini çekebilir mi? | Hayır |

### 4f. Veri güvenliği

| Soru | Cevap |
| --- | --- |
| Uygulamanız gerekli kullanıcı verisi türlerinden herhangi birini topluyor veya paylaşıyor mu? | **Hayır** |
| (sorulursa) Veriler aktarım sırasında şifreleniyor mu? | Evet |
| (sorulursa) Veri silme isteği yolu | Veri toplanmıyor; yerel kayıtlar uygulamadaki "Unut" ile veya uygulama verisi silinerek kalkar |

**Doldurmadan önce bir kez okuyun:** Play "toplama"yı verinin cihazdan dışarı aktarılması olarak tanımlar. Ekran ve
ses telefondan TV'ye gider. "Hayır" cevabının dayanağı: veri geliştiriciye veya üçüncü tarafa gitmez, kullanıcının
kendi başlattığı işlemle kendi ikinci cihazına gider ve şifrelidir. Formdaki güncel "toplama" tanımı ve muafiyet
listesi buna uymuyorsa doğru cevap şudur: "Fotoğraflar ve videolar" ile "Ses dosyaları": toplanıyor,
paylaşılmıyor, geçici işleniyor, amaç uygulama işlevi, aktarımda şifreli. Emin olamazsanız formun o ekranını bana
gösterin.

### 4g. Diğer beyanlar

| Beyan | Cevap |
| --- | --- |
| Haber uygulaması | Hayır |
| Sağlık uygulaması | Hayır |
| Finans özellikleri | Yok |
| Devlet uygulaması | Hayır |
| Reklam kimliği kullanımı | Hayır |

### 4h. Ön plan servisi izinleri (yalnız gönderici)

İzin: `FOREGROUND_SERVICE_MEDIA_PROJECTION`. Kullanım olarak ekran paylaşımı / ekranı başka cihaza yansıtma ile
ilgili seçeneği seçin. Video bağlantısı: çekeceğiniz video.

Açıklama (Türkçe):

```
Uygulama, kullanıcının telefon ekranını ve cihazda çalan sesi aynı Wi-Fi ağındaki kendi Android TV'sine yansıtır. Ön plan servisi yalnızca kullanıcı "Yansıt"a basıp Android'in ekran paylaşımı onayını verdikten sonra başlar ve yansıtma sürdüğü sürece çalışır. Kullanıcı başka uygulamaya geçtiğinde yansıtmanın sürmesi işlevin kendisidir (TV'de gösterilecek olan diğer uygulamalardır); bu yüzden iş ertelenemez ve arka plan işiyle yapılamaz. Servis çalışırken "Durdur" düğmeli kalıcı bir bildirim gösterilir. Kullanıcı "Durdur"a bastığında, ekran kilitlendiğinde veya Android paylaşımı sonlandırdığında servis hemen kapanır.
```

Açıklama (form İngilizce isterse):

```
The app mirrors the user's phone screen and device audio to the user's own Android TV on the same Wi-Fi network. The foreground service starts only after the user taps "Yansıt" (Mirror) and accepts Android's screen-sharing consent dialog, and runs only while mirroring is active. Mirroring must continue while the user switches to other apps, because those apps are what is shown on the TV; the work cannot be deferred or done as background work. A persistent notification with a "Stop" button is shown while the service runs. The service stops immediately when the user taps "Stop", when the screen is locked, or when Android ends the projection.
```

Alıcıda ön plan servisi yoktur; bu beyan alıcı için çıkmaz.

## 5. Test kanalı (kapalı test)

| Alan | Değer |
| --- | --- |
| Testçi listesi (Google Grubu) | `feyluno-testileri@googlegroups.com` |
| Geri bildirim adresi | `destek@feyluno.com` |
| Sürüm adı | paketten gelir (`0.9.3`, sürüm kodu 4; kod değişirse artar) |
| Sürüm notu | `testci-notu.md` |

Paketleri (`.aab`) `gradlew playBundle` ile siz üretirsiniz; yüklemeden önce onay adımı:
`yukleme-oncesi-kontrol.md`.
