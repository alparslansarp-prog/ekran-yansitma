# FAZ 4 adım 7 — Yeniden bağlanma (12 Aralık 2026)

Durum: **kod tamam.** Telefonla Wi-Fi testi ofis ağında geçmedi (0/6), ev ağında **tablet alıcıyla** geçti (3/3). Grundig TV ile başka bir ağda denenmedi; kapı maddesinin bununla kapanıp kapanmadığı proje sahibinin kararı. Tablette Wi-Fi testi, iki cihazda da TV'nin yeniden açılması testi geçti.

> **Düzeltme (aynı gün, sonradan):** bu raporun telefon kopukluğu için verdiği neden ("ofis modemi" ve "ofis modemi + A37 birlikteliği") **yanlış çıktı**. Aynı sorun ev ağında da yoğun trafikle oluştu. Neden, iki cihaz arasında kurulan ve bayat kalan TDLS doğrudan bağlantısı; alıcıda giderildi. Film gecikmesinin nedeni de bulundu. Güncel rapor: [2026-12-12-film-gecikmesi-ve-tdls.md](2026-12-12-film-gecikmesi-ve-tdls.md). Aşağıdaki ölçümler geçerli, nedenle ilgili yorumlar değil.

Cihazlar:
- Alıcı: Grundig Google TV (Android 14), release.
- Gönderici: Galaxy Tab S10+ (SM-X820, Android 16) ve Galaxy A37 (SM-A376B, Android 17), release.
- Ağ: ofis modemi, hepsi 5 GHz (5320 MHz).
- Gönderici cihazlar adb'ye USB ile bağlıydı; Wi-Fi kapatılınca adb kopmadı.

## Yapılan değişiklikler

| Dosya | Değişiklik |
|---|---|
| `tv-receiver/.../stream/StreamServer.kt` | Oturum belirteci **tek kullanımlık** (medya bağlanınca tüketilir) ve **10 sn süreli** (`MEDIA_TOKEN_TTL_MS`); saat testte değiştirilebilir. |
| `android-sender/.../stream/LocalNetwork.kt` (yeni) | Bağlantının hangi ağdan kurulacağı + "ağ geldi" beklemesi (arayüz; testlerde kısıtsız sürüm). |
| `android-sender/.../stream/WifiNetwork.kt` (yeni) | Android uygulaması: soket Wi-Fi ağına bağlanır (mobil veriye kaymaz); Wi-Fi gelince `NetworkCallback.onAvailable` yeniden denemeyi hemen uyandırır. |
| `android-sender/.../stream/StreamClient.kt` | Denemeler arası en fazla 1 sn (önce sabit 2 sn); kontrol bağlantısında 4 sn mesaj gelmezse kopma sayılır (TV saniyede bir ping atar). |
| `SecureTarget.kt`, iki `Transport.kt`, `ScreenCaptureService.kt` | `WifiNetwork`'ü oluşturup istemciye verir. |
| `AndroidManifest.xml` (gönderici) | `ACCESS_NETWORK_STATE` (normal izin, kullanıcıya sorulmaz). |
| `docs/protokol.md` | v1.0.6: belirteç kuralları ve yeniden bağlanma kuralları (bölüm 4). |

Yeni kütüphane yok.

## Proje sahibinin şartları

### Parmak izi her yeniden bağlanmada doğrulanıyor

Gönderici her denemede yeni TCP + TLS el sıkışması yapar. TLS bağlamında yalnız kayıtlı parmak izini kabul eden `PinnedTrustManager` var.

- **Birim testi (yeni):** `StreamClientTlsTest`.
  1. Gerçek alıcıyla oturum açılır ve kopar.
  2. Aynı adreste başka sertifikalı bir sunucu çıkar: gönderici her denemede el sıkışmada reddetti (3 sn'de ≥ 2 deneme) ve hiç "Bağlı" olmadı.
  3. Gerçek alıcı geri gelince bağlandı.
- **Cihazda:** her yeniden bağlanmada iki tarafın logunda yeni el sıkışma ve aynı parmak izleri görüldü (TV `781f 2044 f9d9 eda9…`, tablet `4e84b47c…`).

### Oturum belirteci süreli; eski belirteçle bağlanılamıyor

Medya bağlantısı yalnız şu koşulların hepsi tutarsa kabul edilir:
- belirteç açık kontrol oturumuna ait;
- TLS parmak izi kontrol bağlantısıyla aynı;
- `start_ack`'ten sonra en fazla 10 sn geçmiş;
- belirteç daha önce kullanılmamış.

Kontrol bağlantısı kapanınca veya yerine yenisi gelince belirteç zaten geçersizdi. TV birim testleri (yeni 3, toplam 42):

| Test | Sonuç |
|---|---|
| Aynı belirteçle ikinci medya bağlantısı | Reddedildi; ilk bağlantı açık kaldı |
| Belirteç 10 sn + 1 ms sonra kullanıldı | Reddedildi |
| Belirteç tam 10 sn'de kullanıldı | Kabul edildi |
| (eski) Kontrol kapandıktan sonra eski belirteç | Reddedildi |
| (eski) Yeni kontrol bağlantısı gelince eski belirteç | Reddedildi |

### "Ekran kilitlenince / bildirimden durdurulunca" maddesi

Bu madde CLAUDE.md'de **adım 9**'da ("Durma durumları ve telefon arayüzü"); orada test edilecek. Adım 8 ekran döndürme.

Adım 7'de yalnız şu doğrulandı: kullanıcının bilerek durdurması kopma sayılmıyor. Tablette "Durdur"a basıldı; TV "Gonderici oturumu kapatti: kullanici durdurdu" logladı. Sonraki 10 sn'de göndericide hiç yeniden bağlanma denemesi yok; ekranda "Hazır."

## Cihaz testleri

Süreler telefonun/tabletin kendi saatiyle ölçüldü:
- Wi-Fi testinde: `wlan0`'ın IPv4 adresi aldığı andan göndericide "Oturum acildi" log satırına kadar.
- TV testinde: TV uygulamasını başlatma komutu dönünce başlayan süre.

### TV uygulaması yeniden açılınca (tablet ve telefon → TV) — GEÇTİ

TV'de `am force-stop`, 2 sn sonra `am start`; yansıtma sürerken.

| Koşu | TV başlatıldıktan sonra oturum | Yeniden eşleşme |
|---|---|---|
| 1 | 1,41 sn | istenmedi |
| 2 | 1,46 sn | istenmedi |
| 3 | 1,37 sn | istenmedi |
| Telefon 1 | 1,25 sn | istenmedi |
| Telefon 2 | 1,18 sn | istenmedi |

TV kapalıyken gönderici ~1 sn arayla denedi ("Connection refused"); TV dinlemeye başlar başlamaz bağlandı.

### Wi-Fi kapatıp açma — tablet: GEÇTİ, telefon: GEÇMEDİ (ağ sorunu)

**Değişiklikten önce (telefon, eski sürüm):** Wi-Fi kapalıyken gönderici TV'nin yerel IP'sine **mobil veri** üzerinden (10.240.x adresinden) bağlanmaya çalışıyordu. Her deneme 3 sn zaman aşımı + 2 sn beklemeydi. Wi-Fi gelince bile oturum açılmadı (aşağıdaki modem sorunu).

**Değişiklikten sonra, tablet (Wi-Fi 10 sn kapalı):**

| Koşu | Wi-Fi IPv4 aldıktan sonra oturum | Not |
|---|---|---|
| 1 | 0,80 sn | Wi-Fi yokken her sn "Wi-Fi bağlı değil", ağa deneme yok |
| 2 | 0,77 sn | TV'de ses ve görüntü yeniden aktı (5 sn'de ~250 ses parçası, A/V farkı ölçüldü) |

Kapı ölçütü ≤ 5 sn.

**Değişiklikten sonra, telefon (3 koşu):**
- Wi-Fi gelince ilk deneme ~2,3 sn'de yapıldı; mobil veriye kaçma yok.
- Ama her denemede "No route to host" alındı ve 15 sn'de oturum açılmadı.
- Neden uygulama dışı: telefonun **kabuğundan** `ping` de TV'ye ve tablete ulaşmadı (ARP çözülemiyor).
- Aynı anda telefon ağ geçidine ve PC'ye (PC de aynı 5 GHz erişim noktasında, kablosuz) ulaşıyor; PC ve tablet de TV'ye ulaşıyor.
- Telefon kapatılıp açıldı, Wi-Fi 30 sn kapalı tutuldu, 10 dk beklendi: düzelmedi.
- **TV Wi-Fi'yi kapatıp açınca** telefon ↔ TV hemen düzeldi. Tablet Wi-Fi'yi kapatıp açınca telefon ↔ tablet düzeldi.
- Sonuç: bu ofis modemi, **telefon** yeniden bağlandığında telefonla zaten bağlı kablosuz istemciler arasındaki iletimi, o istemciler de yeniden bağlanana kadar kurmuyor. Tablet yeniden bağlandığında bu olmuyor.
- İlk tahmin: telefonun bu ağdaki MAC ayarı "otomatik rastgele" (`macRandomizationSetting=3`), tabletinki "kalıcı rastgele" (`1`). Bu tahmin aşağıda **çürütüldü**.

#### Telefon MAC'iyle tekrar (proje sahibi MAC türünü "Telefon MAC'i" yaptı)

Telefon gerçek MAC'iyle (`macRandomizationSetting=0`) bağlandı. MAC 3 koşu boyunca değişmedi.

| Cihaz | Koşu | Sonuç | Koşu sonunda telefon → TV ping |
|---|---|---|---|
| Telefon | 1–3 | **3/3 oturum açılmadı**; Wi-Fi gelince ~2,2 sn'de ilk deneme, sonra her ~2,3 sn'de "No route to host" | YOK |
| Tablet | 1–3 | 3/3 geçti: 0,37 / 0,38 / 0,22 sn | OK |

- Ek gözlem: MAC değişikliğiyle yeniden bağlandıktan hemen sonra telefon TV'ye ulaşıyor, tablete ulaşamıyordu. İlk kapat-açtan sonra tersine döndü (TV'ye ulaşamıyor, tablete ulaşıyor). Hangi cihazın etkileneceği sabit değil.
- TV'nin Wi-Fi'si yeniden bağlanınca telefon ↔ TV yine düzeldi.

**Nedenin kanıtlanma durumu:**
- Kanıtlananlar:
  - Uygulama kaynaklı değil: telefonun kabuğundan atılan `ping` de aynı anda başarısız, ARP çözülemiyor.
  - Rastgele MAC kaynaklı değil: telefonun gerçek MAC'iyle de 3/3 tekrarlandı.
  - Telefona özgü: tabletle 5/5 geçti.
  - Karşı cihazın Wi-Fi'ye yeniden bağlanması sorunu gideriyor.
- Kanıtlanmayan: **asıl neden**. En olası açıklama, bu modemin, A37 yeniden bağlandığında kablosuz istemciler arası iletim tablosunu bazı istemciler için güncellememesi. Telefonun Wi-Fi yongası veya Android 17 davranışı da etken olabilir. Bunu ayırmak için modemin kayıtları ya da başka bir modemde aynı test gerekir.
- Ev ağındaki telefon testi yapıldı; güncel yargı aşağıda ("Neden yargısı").

Bu durumda uygulama yapabileceğini yapıyor: kopmayı hemen görüyor, Wi-Fi gelince hemen deniyor, ~1–2 sn arayla denemeyi sürdürüyor ve ağ düzelir düzelmez bağlanır. Ama ağ katmanında paket geçmediği için kapı ölçütü bu ağda telefonla karşılanamadı.

### Ev ağında telefon testi (alıcı TABLET, TV değil) — 3/3 GEÇTİ

- Gönderici: Galaxy A37 (SM-A376B, Android 17), release.
- Alıcı: Galaxy Tab S10+ (SM-X820, Android 16), tv-receiver release. Grundig TV ofiste kaldı.
- Ağ: ev modemi; iki cihaz da aynı 5 GHz erişim noktasında (5180 MHz). Telefonun MAC'i bu ağda rastgele (varsayılan ayar).
- Eşleşme: PIN ile bir kez, testten önce.

**Kapı senaryosu (telefonda Wi-Fi 10 sn kapalı):**

| Koşu | IPv4 aldıktan sonra oturum | Yeniden eşleşme | Ses ve görüntü | ~20 sn sonra ping (3'er, iki yön) |
|---|---|---|---|---|
| 1 | 0,27 sn | istenmedi | aktı | kayıp yok |
| 2 | 0,21 sn | istenmedi | aktı | **hepsi kayıp** |
| 3 | 0,17 sn | istenmedi | aktı | kayıp yok |

Ölçüt ≤ 5 sn. Parmak izi her bağlantıda doğrulandı.

**Ek ölçüm.** 2. koşudaki ping kaybı yüzünden yapıldı: 1 kontrol (Wi-Fi'ye dokunmadan) + 5 kapat-aç, her birinde 75 sn boyunca dört yönde sürekli ping.

| Kapat-aç | Oturum | Telefonun ping'leri (tablete ve modeme) | Tablet → modem |
|---|---|---|---|
| kontrol | — | kayıp yok | kayıp yok |
| 1, 3, 4 | açıldı | kayıp yok | kayıp yok |
| 2 | açıldı, 47 sn sonra bir kez koptu | 20:10:29'da ~4 sn gecikme; 20:10:35–20:11:12 arası **hepsi kayıp** | kayıp yok |
| 5 | açıldı | 20:15:10'da ~4 sn gecikme, kayıp yok | kayıp yok |

5/5 kapat-açta oturum, Wi-Fi geldikten sonra 0,25 sn'den kısa sürede kendiliğinden açıldı.

İkinci kapat-açta olanlar:
- Ping'ler kaybolurken **yansıtma sürdü**: tablet her 5 sn'de ~51 kare ve ~250 ses parçası aldı, ağ gecikmesi medyanı ~40–47 ms'de kaldı. Yani Wi-Fi bağlantısının tamamı kopmamıştı; ping ve ARP yanıtları geçmiyor, açık TCP bağlantısı geçiyordu.
- 20:11:07'de Android modemin ARP yanıtı vermediğine karar verdi (`IpReachabilityMonitor`: 192.168.1.1 `NUD_FAILED`, `LOST_PROVISIONING`) ve Wi-Fi ağını düşürdü. Yansıtma o anda koptu.
- Telefon aynı IP'yi yeniden aldı; uygulama 4,7 sn sonra kendiliğinden bağlandı. Kullanıcı bunu ~5 sn'lik bir kesinti olarak görür.

#### Neden yargısı: sorun ofis modeminde mi, telefonda mı?

> **Bu yargı geçersiz** (raporun başındaki düzeltme). Evdeki 8/8 koşu durağan ekranla yapılmıştı; kaydırılan içerikle evde de koptu.

**Ofisteki kalıcı kopukluk, ofis modemi ile bu telefonun birlikte ürettiği bir sorun. Tek başına telefon da tek başına modem de yetmiyor.**

| Telefon/tablet | Ofis modemi | Ev modemi |
|---|---|---|
| A37 Wi-Fi kapat-aç | 0/6 oturum açıldı | **8/8 oturum açıldı** |
| Tab S10+ Wi-Fi kapat-aç | 5/5 oturum açıldı | denenmedi |

- Aynı telefon, aynı uygulama başka modemde 8/8 geçti. Demek ki telefon veya uygulama tek başına neden değil; ofis ağı gerekli bir etken.
- Aynı ofis modeminde tablet 5/5 geçti. Demek ki modem de her cihazda bunu yapmıyor.
- Alıcının TV yerine tablet olması sonucu açıklamıyor: ofiste telefon ↔ tablet de aynı biçimde kopmuştu.

Kanıtlanmayanlar:
- **Ofis modeminin içinde ne olduğu** (iletim tablosu açıklaması hâlâ tahmin). Modem kaydı yok; tek ofis ve tek ev modemi denendi, kanalları da farklı (5320 / 5180 MHz).
- **Evdeki ping/ARP kaybının nedeni.** Tablet aynı anda modeme sorunsuz ulaştığı için modemin genel bir arızası değil; telefon tarafı daha olası. Telefonun Wi-Fi yongası/yazılımı mı, modemle uyumu mu, bilinmiyor.
- **İkisinin aynı kök nedenden gelip gelmediği.** İkisinde de ARP yanıtı kayboluyor. Ama belirtiler farklı: ofiste telefon modeme ulaşıyor, yalnız kablosuz cihazlara ulaşamıyordu ve kendiliğinden düzelmiyordu; evde modeme de ulaşamadı ve ~40 sn'de kendiliğinden düzeldi. Telefonun ofisteki sorunda payı olabilir.

#### Yan bulgu: tablet alıcıda Film gecikmesi oturum boyunca tırmanıyor

Aynı kayıtlarda, Film modunda toplam görüntü gecikmesi kapat-açlardan sonraki oturumlarda başta ~150–220 ms iken 75 sn içinde ~450–565 ms'ye çıktı (alıcı tablet, gönderici A37, ev ağı 5 GHz). Ağ gecikmesi ~45 ms'de sabitti, A/V farkı küçük kaldı. Kontrol oturumunda ~155 ms'den ~227 ms'ye çıktı.
- Takılma payı ~145–170 ms'de dururken hedef ve eklenen sessizlik artmaya devam etti. Yani yalnız "takılma görülünce tampon büyür" tasarımıyla açıklanmıyor; ses zamanlayıcısında bir hata olabilir.
- Neden araştırılmadı. TV'deki 12 Aralık ölçümünde bu görülmedi (Film p95 en çok 321 ms), ama o koşular Wi-Fi kapat-aç içermiyordu. `docs/yapilacaklar.md`'ye yazıldı.

### 5 GHz → 2,4 GHz geçişi — GÖZLENEMEDİ

Modem iki bandı ayrı BSSID'lerle yayınlıyor (2,4 GHz `…:21:81`, 5 GHz `…:21:83`). Telefonu yansıtma sırasında 2,4 GHz'e geçirmenin uzaktan tek yolu `cmd wifi connect-network … -b <BSSID>`; bu komut Wi-Fi şifresini istiyor. Şifre bende yok; isteyip bir komuta yazmadım.

Önceki gözlemlere ve bu adımdaki koda göre beklenen davranış (ölçülmedi):
- modem 2,4↔5 GHz arasında trafik geçirmediği için akış durur;
- gönderici en geç 4 sn'de kopmayı görür ("Alıcıdan 4 sn yanıt yok");
- yakalama sürer ve ~1–4 sn arayla denenir;
- telefon 5 GHz'e dönünce bağlanır, ama yukarıdaki modem davranışı burada da görülebilir.

Kullanıcıya bunun anlaşılır biçimde söylenmesi adım 9'a bırakıldı: "TV'ye ulaşılamıyor, telefon ve TV aynı Wi-Fi'de mi?" gibi bir mesaj.

## TV arka plana geçince sunucunun kapanması (proje sahibinin 10 Aralık 2026 önerisi)

### Önce ölçülen davranış (tablet → TV, TV'de HOME, 20 sn sonra geri)

- Sunucu, mDNS yayını ve yansıtma oturumu arka planda açık kaldı.
- **Ses arka planda çalmaya devam etti** (bu sürede ~1200 ses parçası). Kullanıcı TV'de başka uygulamaya geçse de telefonun sesi duyuluyor.
- Geri dönünce görüntü ~3 sn sonra geldi: yeni kod çözücü anahtar kare bekledi.

### Değişiklik

- `tv-receiver/.../stream/BackgroundShutdown.kt` (yeni): arka planda 60 sn kalınca sunucu + yayın kapanır. Süre dolmadan dönülürse hiçbir şey kapanmaz; kapandıktan sonra dönülünce yeniden açılır. 5 birim testi var.
- `ui/main/MainScreen.kt`: ekranın yaşam döngüsüne (ON_START / ON_STOP) bağlandı. Wi-Fi düşük gecikme kilidi de sunucuyla birlikte bırakılıp alınıyor.

**Süre: 60 sn.** Gerekçe:
- TV yeniden açılınca gönderici ~1,2–1,5 sn'de devam ediyor (yukarıda ölçüldü); kapanmanın bedeli dönüşte 1–2 sn.
- Arka planda ses sürdüğü için uzun beklemek zararlı.
- 60 sn, ayarlara kısa bir uğrama gibi işleri kapsıyor.

### Cihaz testi (release, tablet → TV)

| Senaryo | Sonuç |
|---|---|
| HOME, 20 sn sonra geri | Port açık kaldı, oturum kopmadı |
| HOME, 75 sn sonra geri | Arka plana geçişten tam 60 sn sonra "Sunucu ve yayin kapatiliyor": yayın durdu, oturum kapandı, port PC'den KAPALI. Tablet ~1 sn arayla denemeyi sürdürdü. Geri dönünce sunucu açıldı; 1,09 sn sonra oturum, 1,3 sn sonra görüntü (TV saatiyle). |

## Testte bulunan sorun: iki gönderici birbirini düşürüyordu — GİDERİLDİ

**Bulgu.** TV'nin Wi-Fi'si düzelince arka planda hâlâ yansıtan telefon bağlandı; ardından tablet de bağlandı.
- TV kuralı "yeni kontrol bağlantısı eskisini kapatır", gönderici kuralı "kopunca hemen yeniden dene" idi.
- İki eşleşmiş cihaz ~1,3 sn'de bir el değiştirdi (20 sn'de 22 kez).
- Bu sorun adım 4'ten beri vardı.

**Proje sahibinin kararı (12 Aralık 2026):**
- Son bağlanan kazanır.
- Yerinden edilen cihaz otomatik yeniden bağlanmaz; ekranında "Yansıtma [ad] tarafından devralındı" ve "Yeniden bağlan" çıkar.
- TV'de kısa bir "[ad] bağlandı" bildirimi görünür.

**Çözüm (protokol v1.0.7, bölüm 4):**
- `hello.takeover` yalnız kullanıcının başlattığı bağlantıda `true` olur.
- Otomatik deneme (`false`) başka cihaz yansıtırken `replaced(by)` ile reddedilir; kullanıcı başlatması (`true`) devralır ve eski cihaza `replaced(by)` gider.
- `replaced` alan gönderici yeniden denemez ve **ekran yakalamayı tamamen durdurur**. Gerekçe gizlilik: yerinden edilen cihazda kayıt sürmesin.
- "Yeniden bağlan" aynı TV'ye yakalamayı baştan başlatır. Android her başlangıçta ekran paylaşım onayını yeniden sorar.
- TV, göndericiden 4 sn hiç pong almazsa bağlantıyı kopmuş sayar; haber vermeden kaybolan cihaz TV'yi meşgul tutmaz.

Değişen dosyalar:

| Yer | Değişiklik |
|---|---|
| `protocol-spec` | `Hello.takeover`, `Replaced` |
| TV `StreamServer`, `ReceiverController`, `MainScreen` | Devralma/red kuralı; `[ad] bağlandı` bildirimi (3 sn) |
| Gönderici `StreamClient`, `StreamSender`, `ScreenCaptureService`, `CaptureSession`, `MainScreen` | `takeover` gönderme, `Replaced` durumu, yakalamayı durdurma, mesaj + "Yeniden bağlan" |
| Gönderici `DeviceName` (yeni) | TV'ye model kodu ("SM-A376B") yerine kullanıcının Ayarlar'daki cihaz adı gider; TV bildiriminde ve devralma mesajında bu görünür |

Birim testleri:
- TV'de 4 yeni test:
  - devralma ve `replaced` gönderimi;
  - otomatik denemenin reddi (etkin cihaz etkilenmez);
  - aynı cihazın sessiz yeniden bağlanması;
  - etkin cihaz gidince otomatik denemenin kabulü.
- Göndericide 3 yeni test:
  - ilk bağlantı `takeover=true`, kopma sonrası `false`;
  - oturumdayken `replaced` → yeniden bağlanmaz;
  - meşgul alıcıdan `replaced` → yeniden denenmez.
- protocol-spec'te kodlama testleri.

**Cihaz testi 1 — el değiştirme (release; A37 telefon, Tab S10+ tablet → Grundig TV):**

| Adım | Telefon | Tablet | TV |
|---|---|---|---|
| Telefon başlatır | Yansıtıyor | — | "[telefonun adı] bağlandı" |
| Tablet başlatır | "Yansıtma [tabletin adı] tarafından devralındı." + "Yeniden bağlan"; yakalama servisi kapalı (`dumpsys`: 0 kayıt) | Yansıtıyor | "[tabletin adı] bağlandı" (ekran görüntüsü) |
| Sonraki 20 sn | — | — | **0** yeni kontrol bağlantısı |
| Telefonda "Yeniden bağlan" (sistem onayı verildi) | Yansıtıyor | "…[telefonun adı] tarafından devralındı." + "Yeniden bağlan" | "[telefonun adı] bağlandı" (ekran görüntüsü) |
| Sonraki 20 sn | — | — | **0** yeni kontrol bağlantısı |

**Cihaz testi 2 — iki cihaz aynı anda deniyor (döngünün asıl nedeni):**
1. Telefon yansıtırken TV uygulaması kapatıldı; telefon otomatik denemeye geçti.
2. TV kapalıyken tablet de "Yakalamayı başlat"a bastı; o da deniyor.
3. TV açılınca ikisi aynı anda (67 ms arayla) bağlandı.

| Koşu | Sonuç |
|---|---|
| 1 | Önce telefon kabul edildi (etkin cihaz yoktu); tablet `takeover` ile devraldı. Telefon "devralındı" gösterdi ve durdu. 25 sn'de yalnız 2 kontrol bağlantısı. Bu koşuda TV, yerinden edilen telefonun `start` isteğine de yanıt verdi (güvenlik sorunu değil: belirteci oturuma yazılmadı). |
| 2 (düzeltmeden sonra) | Aynı sonuç; TV "Devralinmis baglantinin start istegi yok sayildi" logladı, yalnız tabletin oturumu açıldı. 25 sn'de 2 kontrol bağlantısı. |

Sonuç: el değiştirme döngüsü oluşmadı. Bağlantıyı yalnız kullanıcının düğmeye basması el değiştirtiyor.

Gözlenen görsel pürüzler (FAZ 5'e yazıldı):
- el değiştirirken TV'de ~1 sn bekleme ekranı ve "Son bağlantı: … Socket closed" görünüyor;
- bildirim, bekleme ekranındaki bir satırın üstüne biniyor.

## "Durdur"a basıldığı halde yansıtmanın sürmesi — inceleme

Olay: Wi-Fi testi betiği (16:37) bitişte telefonda "Durdur"a bastı; telefon arka planda yansıtmayı sürdürdü. 16:41'de TV'ye yeniden bağlandı ve tabletle el değiştirmeye başladı.

Telefonun kayıtlarından (logcat, `-b all`):

| Zaman | Olay |
|---|---|
| 16:37:22.59 | Betik ekran ağacını aldı (`uiautomator dump`) |
| 16:37:23.56 | Bağlantı durum metni değişti: uzun hata ("…EHOSTUNREACH (No route to host)", 2 satır) yerine kısa hata ("…after 3000ms", 1 satır) |
| 16:37:24.88 | Betik (197, 1772) noktasına dokundu; `InputDispatcher` dokunmayı (basma + bırakma) uygulamaya teslim etti |
| 16:37:26.95 ve sonrası | Yakalama istatistikleri akmaya devam etti; servise `ACTION_STOP` gelmedi, `StreamClient` kapanmadı |

**Sonuç: dokunma hatası; durdurma mantığında hata yok.**
- "Durdur" düğmesi, yaklaşık her saniye değişen ve satır sayısı değişen bağlantı durum metninin hemen altındaydı.
- Ekran ağacı okunduktan sonra metin değişti, düğme yer değiştirdi ve dokunma düğmeyi ıskaladı.
- Durdurma komutu hiç verilmedi; verildiğinde çalıştığı aynı gün başka testlerde görüldü (tablet: TV "kullanici durdurdu" aldı, yeniden deneme yok).

**Yine de arayüz kusuru.** Düğmenin yerinden oynaması gerçek kullanıcıda da yanlış dokunmaya yol açar.
- Düzeltme: "Durdur" düğmesi değişken metnin **üstüne** taşındı; üstündeki öğeler yansıtma sırasında değişmiyor.
- Yeni test betikleri durdurmadan sonra ekranı okuyup sonucu yazdırıyor; eski Wi-Fi betiği bunu yapmıyordu.

Proje sahibinin talimatıyla adım 9'un kapı testine eklendi: "Durdur" uygulama ön planda, arka planda ve bildirimden basıldığında yansıtmayı kesin olarak durdurur (servis kapanır, TV'ye akış gitmez, yeniden deneme olmaz).

## Birim testleri

| Proje | Sonuç |
|---|---|
| tv-receiver | 51/51 geçti (12 yeni: 3 belirteç, 5 `BackgroundShutdown`, 4 devralma) |
| android-sender | 61/61 geçti (6 yeni) |
| protocol-spec | 100/100 geçti |

Gönderici yeni testler:
- `alici sessiz kalirsa kopma algilanir ve yeniden baglanir`: 4 sn civarında algılandı.
- `yerel ag yokken baglanti kurulmaz, ag gelince baglanir`.
- `StreamClientTlsTest`: yukarıda.

İki uygulamanın `assembleRelease`'i geçti; release APK kontrolü de içinde çalıştı.

## Açık kalanlar

- Kapı maddesi "telefonda Wi-Fi 10 sn kapatıp açınca ≤ 5 sn": ev ağında tablet alıcıyla 3/3 geçti. Kapı metni Grundig TV istiyor; TV ile yalnız ofis ağında denendi ve geçmedi. Yeterli olup olmadığı **proje sahibinin kararını bekliyor**.
- ~~Tablet alıcıda Film gecikmesinin tırmanması~~: giderildi ([rapor](2026-12-12-film-gecikmesi-ve-tdls.md)).
- Adım 9'a eklendi: yeniden bağlanma belirli bir süre içinde olmazsa kullanıcıya ne yapacağını söyleyen mesaj (ör. "TV'nin Wi-Fi'ını kapatıp açın").
- 5 → 2,4 GHz geçişi gözlenmedi (yukarıda).
