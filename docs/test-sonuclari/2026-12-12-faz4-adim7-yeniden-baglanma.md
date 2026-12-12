# FAZ 4 adım 7 — Yeniden bağlanma (12 Aralık 2026)

Durum: **kod tamam; telefonla Wi-Fi testi ofis modemi yüzünden geçmedi.** Tablette Wi-Fi testi, iki cihazda da TV'nin yeniden açılması testi geçti.

Cihazlar:
- Alıcı: Grundig Google TV (Android 14), release.
- Gönderici: Galaxy Tab S10+ (SM-X820, Android 16) ve Galaxy A37 (SM-A376B, Android 17), release.
- Ağ: ofis modemi "N CENTER OFIS", hepsi 5 GHz (5320 MHz, BSSID `…:21:83`).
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

Telefon gerçek MAC'iyle (`b4:d5:e5:41:29:63`, `macRandomizationSetting=0`, IP .171) bağlandı. MAC 3 koşu boyunca değişmedi.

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
- Ev ağındaki telefon testi (proje sahibiyle) modemi ayıracak: orada geçerse sorun bu ofis modemine özgüdür.

Bu durumda uygulama yapabileceğini yapıyor: kopmayı hemen görüyor, Wi-Fi gelince hemen deniyor, ~1–2 sn arayla denemeyi sürdürüyor ve ağ düzelir düzelmez bağlanır. Ama ağ katmanında paket geçmediği için kapı ölçütü bu ağda telefonla karşılanamadı.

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

## Testte bulunan sorun: iki gönderici birbirini düşürüyor

Önceki Wi-Fi testinin sonunda telefondaki "Durdur" dokunuşu tutmamış; telefon arka planda yansıtmayı sürdürüyordu. TV'nin Wi-Fi'si düzelince telefon bağlandı, ardından tablet de bağlandı. Sonuç:

- TV kuralı "yeni kontrol bağlantısı eskisini kapatır" (protokol bölüm 4), gönderici kuralı "kopunca hemen yeniden dene".
- Bu iki kural birlikte iki eşleşmiş cihazı sonsuz döngüye soktu: her biri ~1,3 sn'de diğerini düşürdü (20 sn'de 22 el değiştirme).
- Ekranda görüntü sürekli iki cihaz arasında gidip geliyor.
- Yeniden deneme 2 sn'yken de olurdu; bu adımda değil, adım 4'ten beri var.

Çözüm bir ürün davranışı kararı; proje sahibine soruldu. Kod değişmedi.

## Birim testleri

| Proje | Sonuç |
|---|---|
| tv-receiver | 47/47 geçti (8 yeni: 3 belirteç, 5 `BackgroundShutdown`) |
| android-sender | 58/58 geçti (3 yeni) |

Gönderici yeni testler:
- `alici sessiz kalirsa kopma algilanir ve yeniden baglanir`: 4 sn civarında algılandı.
- `yerel ag yokken baglanti kurulmaz, ag gelince baglanir`.
- `StreamClientTlsTest`: yukarıda.

İki uygulamanın `assembleRelease`'i geçti; release APK kontrolü de içinde çalıştı.

## Açık kalanlar

- Kapı maddesi "telefonda Wi-Fi 10 sn kapatıp açınca ≤ 5 sn" henüz **geçmedi**. Proje sahibinin kararı: kapı için telefon testi ev ağında yapılacak.
- Adım 9'a eklendi: yeniden bağlanma belirli bir süre içinde olmazsa kullanıcıya ne yapacağını söyleyen mesaj (ör. "TV'nin Wi-Fi'ını kapatıp açın").
- 5 → 2,4 GHz geçişi gözlenmedi (yukarıda).
