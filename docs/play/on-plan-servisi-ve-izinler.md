# Ön plan servisi beyanı, izin gerekçeleri, incelemeci notu taslağı (4c, 4d, 3g)

Durum: **taslak.** Videoyu proje sahibi çeker. Formdaki seçeneklerin güncel adları Play Console'da görülünce
eşleştirilecek (seçenek adlarını ezberden yazmadım).

## 4c. Ön plan servisi beyanı (yalnız gönderici)

Alıcıda ön plan servisi yok; bu beyan yalnız gönderici için doldurulur.

- İzin: `FOREGROUND_SERVICE_MEDIA_PROJECTION` (servis türü `mediaProjection`).
- Formda seçilecek kullanım: ekran paylaşımı / ekranı başka cihaza yansıtma ile ilgili seçenek.

**Açıklama metni (Türkçe):**

> Uygulama, kullanıcının telefon ekranını ve cihazda çalan sesi aynı Wi-Fi ağındaki kendi Android TV'sine yansıtır.
> Ön plan servisi yalnızca kullanıcı "Yansıt"a basıp Android'in ekran paylaşımı onayını verdikten sonra başlar ve
> yansıtma sürdüğü sürece çalışır. Kullanıcı başka uygulamaya geçtiğinde yansıtmanın sürmesi işlevin kendisidir
> (TV'de gösterilecek olan diğer uygulamalardır); bu yüzden iş ertelenemez ve arka plan işiyle yapılamaz. Servis
> çalışırken "Durdur" düğmeli kalıcı bir bildirim gösterilir. Kullanıcı "Durdur"a bastığında, ekran kilitlendiğinde
> veya Android paylaşımı sonlandırdığında servis hemen kapanır.

**Açıklama metni (İngilizce; form İngilizce isterse):**

> The app mirrors the user's phone screen and device audio to the user's own Android TV on the same Wi-Fi network.
> The foreground service starts only after the user taps "Yansıt" (Mirror) and accepts Android's screen-sharing consent
> dialog, and runs only while mirroring is active. Mirroring must continue while the user switches to other apps,
> because those apps are what is shown on the TV; the work cannot be deferred or done as background work. A
> persistent notification with a "Stop" button is shown while the service runs. The service stops immediately when
> the user taps "Stop", when the screen is locked, or when Android ends the projection.

### Video senaryosu (yaklaşık 60–90 sn, kesintisiz tek çekim)

Çekim: TV ve telefon aynı karede görünecek şekilde ikinci bir telefonla; ya da telefonun ekran kaydı + sonda TV'nin
kısa görüntüsü. Play, ön plan servisini başlatan **uygulama içi adımların** görünmesini istiyor.

| Sn | Görüntü | Gösterilen |
| --- | --- | --- |
| 0–10 | TV'de Feyluno TV açık, bekleme ekranı | İkinci cihaz gerektiği |
| 10–20 | Telefonda Feyluno açılır; üstte "HAZIR TV" ve TV'nin adı, ortada büyük "Yansıt" düğmesi | Uygulama içi başlangıç noktası |
| 20–35 | "Yansıt"a basılır; (ilk kullanımda "Tüm ekranı paylaşın" yönlendirmesi → "Devam"); Android'in ekran paylaşımı penceresinde "Tüm ekranı paylaş" seçilip onaylanır | Kullanıcı onayı |
| 35–45 | Uygulamada "YANSITILIYOR" ve "Durdur"; bildirim çekmecesi açılır: "Durdur" düğmeli yansıtma bildirimi | Ön plan servisi bildirimi |
| 45–65 | Ana ekrana dönülür, başka bir uygulama açılır (galeri gibi); TV aynı görüntüyü gösterir | Servisin neden ön planda olması gerektiği |
| 65–80 | Bildirimdeki "Durdur"a basılır; bildirim kaybolur, TV bekleme ekranına döner | Servisin durduğu |

Yeni arayüze göre güncellendi (22 Aralık 2026). Çekim öncesi hazırlık: telefon TV ile **önceden eşleşmiş** olsun
(PIN görünmesin); yönlendirme penceresinin görünmesi isteniyorsa uygulama verisi temizlenip yeniden eşleşilir,
istenmiyorsa bir kez yansıtıp durdurmak yeter. TV bekleme ekranında QR kodu görünür: tek kullanımlık ve 5 dakikada
yenilendiği için sakınca yok, ama çekimi yüklemeden önce TV uygulamasını bir kez kapatıp açın (kod geçersizleşir).
Telefonda "Rahatsız Etme" açık olsun.

Videoda görünmemesi gerekenler: PIN ve QR (eşleşme çekimden önce yapılmış olsun), kişisel bildirimler (Rahatsız Etme
açık), ev ağı adı. Video YouTube'a "liste dışı" yüklenip bağlantısı forma yazılır; yüklemeyi siz yaparsınız.

**Çekimden önce:** video, yüklenecek son sürümle çekilmeli (uygulama adı ve simge kesinleştikten sonra).

## 4d. İzin gerekçeleri

Gönderici:

| İzin | Neden | Ne zaman istenir | Reddedilirse |
| --- | --- | --- | --- |
| `RECORD_AUDIO` | Cihazda çalan sesi (AudioPlaybackCapture) TV'ye aktarmak. **Mikrofon kullanılmaz.** | Yansıtma başlarken | Yalnız görüntü yansıtılır |
| `CAMERA` | TV'deki QR kodu okumak | Yalnız "QR tara"ya basılınca | PIN ile eşleşilir |
| `POST_NOTIFICATIONS` | Yansıtma sürerken "Durdur" düğmeli bildirim | İlk yansıtmada | Yansıtma çalışır; "Durdur" uygulama içinden |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION` | Ekran yakalama servisi | Sistem izni, sorulmaz | — |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Aynı Wi-Fi'deki TV'ye bağlantı. İnternetteki bir sunucuya bağlanılmaz. | Sorulmaz | — |

Alıcı: `INTERNET`, `ACCESS_NETWORK_STATE` (telefondan gelen bağlantıyı kabul etmek), `WAKE_LOCK` (yansıtma sırasında
Wi-Fi'nin düşük gecikme modunda kalması). Kullanıcıya izin sorulmaz.

"Reddedilirse" sütunu: kamera reddi cihazda denendi (FAZ 4). **Ses izni ve bildirim izni reddi için yazdıklarım
koda dayanıyor; bu taslak için cihazda yeniden denemedim.** Videodan ve yüklemeden önce denenmeli.

### Ses izninden önce açıklama (yapıldı, 16 Aralık 2026)

Android'in "ses kaydetmesine izin verilsin mi?" penceresinden önce uygulama şunu gösterir: "Bu izin yalnızca
telefonda çalan sesi TV'ye aktarmak için gerekli; mikrofon kullanılmaz."

## 3g. İncelemeci notu (uygulama erişimi; iki uygulama için)

> Bu uygulama iki parçalıdır: Android telefon/tablet için gönderici ve Android TV / Google TV için alıcı. Tek başına
> bir parça yalnızca bekleme ekranını gösterir. Giriş veya hesap yoktur. Deneme için: iki uygulamayı aynı Wi-Fi
> ağındaki bir telefona ve bir Android TV'ye kurun, TV'de alıcıyı açın, telefonda TV'yi seçip TV'de görünen 6 haneli
> PIN'i girin ve "Yansıt"a basın. Uçtan uca kullanım videosu: [bağlantı].

İngilizcesi:

> This app has two parts: a sender for Android phones/tablets and a receiver for Android TV / Google TV. Each part
> alone shows only a waiting screen. There is no login or account. To test: install both apps on a phone and an
> Android TV on the same Wi-Fi network, open the receiver on the TV, select the TV in the phone app, enter the
> 6-digit PIN shown on the TV and tap "Yansıt" (Mirror). End-to-end video: [link].

Alıcı için ek: TV kalite incelemesinde (3h, TV-G5) incelemecinin gönderici olmadan uygulamayı deneyememesi ret
nedeni olabilir. Notta gönderici uygulamanın mağaza bağlantısı da verilmeli; bu yüzden gönderici önce yayında
(en azından test kanalında erişilebilir) olmalı.
