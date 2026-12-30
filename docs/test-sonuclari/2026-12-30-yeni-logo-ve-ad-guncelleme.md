# 30 Aralık 2026: 0.9.6 (7) — yeni logo ve eşleşme kaydında ad güncelleme

Proje sahibinin talimatı: logo değişti (onaylı); iki uygulamada simge, tek renkli simge, TV banner'ı ve logonun geçtiği yerler değişsin; "Görünen ad" değişince TV'deki eşleşme kaydı sonraki başarılı bağlantıda güncellensin. Başka özellik yok; yansıtma ve şifreleme koduna dokunulmadı.

## Değişenler

| Yer | Değişiklik |
| --- | --- |
| `android-sender` ve `tv-receiver`, `res/drawable/ic_launcher_{foreground,background,monochrome}.xml` | yeni logoyla değişti (kaynak: `C:\Yayinlar\Feyluno\magaza-gorselleri\yeni-logo\android\`, bayt bayt kopya) |
| `tv-receiver/.../res/drawable/tv_banner.xml` | yeni banner (320 × 180) |
| `tv-receiver/.../res/drawable/ic_feyluno_mark_on_light.xml` (yeni) | TV bekleme / PIN ekranının başlığındaki işaret (`WaitingScreen.kt`); önce uyarlanır simgenin ön katmanı kullanılıyordu. Başlığın yeri değişmedi |
| `android-sender/.../res/drawable/ic_stat_feyluno.xml` (yeni) | bildirim simgesi: işaretin tek renkli hali. Önce Android'in hazır simgesi (`presence_video_online`) kullanılıyordu (`ScreenCaptureService.kt`, iki bildirim) |
| `protocol-spec/.../PairingRecords.kt` | `recordConnection(fingerprint, nowMs, name)`: eşleşmiş parmak izinin kayıtlı adı bağlantıda bildirilen adla yenilenir; eşleşmemiş parmak izi için hiçbir şey değişmez; boş ad kaydı değiştirmez |
| `tv-receiver/.../PairingStore.kt`, `SecureReceiver.kt`, `StreamServer.kt` | `hello`daki cihaz adı yetki denetimine parametre olarak geçer ve yalnız eşleşmiş cihaz için kayda yazılır. Parmak izi TLS istemci sertifikasından gelir; şifresiz (debug) bağlantıda parmak izi yoktur, ad yazılmaz. `StreamServer`'da tek değişiklik bu parametrenin geçirilmesi |
| iki `app/build.gradle.kts` | sürüm 0.9.6, kod 7 |

Açılış ekranı: uygulamalarda özel açılış ekranı yok; Android 12+ başlatma simgesini kendisi gösterir, yeni simgeyle gelir. `ic_feyluno_mark_on_dark.xml` uygulamalarda kullanılacak yer olmadığı için eklenmedi. Uygulamalarda eski logodan dosya kalmadı.

Depoda eski logoyla kalanlar (uygulama dışı, bu işte değişmedi): `docs/marka/` (kaynaklar, `play-simge-512.png`, `tv-banner-320x180.png`, `uret.py`), `docs/play/gorseller/`, `docs/ekranlar/`. Play Console'daki 512 piksellik simge ve öne çıkan görseller de eski logoyla.

## Testler

| Proje | Test | Hata |
| --- | --- | --- |
| protocol-spec | 107 | 0 |
| tv-receiver (`testDebugUnitTest assembleRelease check`) | 66 | 0 |
| android-sender (aynı) | 97 | 0 |

Yeni testler: `PairingRecordsTest` (ad güncellenir; eşleşmemiş cihaz ad bildirerek kayıt oluşturamaz, başkasının adını değiştiremez; boş ad kaydı değiştirmez, ad temizlenir ve kısaltılır), `PairingStoreTest` (yeni ad DataStore'a yazılır, eşleşmemiş cihaz kayıt oluşturmaz). Release kontrolü (yasak debug sınıfı) iki uygulamada geçti.

Yerel release APK'ları (debug imzalı): gönderici sha1 `07dba4d3…`, alıcı `8c32c663…`.

## Görsel kontrol

- **Google TV emülatörü (API 36, 1920 × 1080):** alıcı 0.9.6 (7) kuruldu. Ayarlar → Uygulamalar listesinde yeni simge yuvarlak maskeyle; bekleme ekranının başlığında yeni işaret, eski yerinde.
- **TV banner'ı emülatörün ana ekranında görülemedi:** Google TV ana ekranı Google hesabıyla oturum açılmadan uygulama satırını göstermiyor ("Set up Google TV"); oturum açılmadı.
- **Telefon emülatörü yok** (yalnız Google TV sistem imajı kurulu): kare maske ve bildirim simgesi emülatörde görülmedi.
- Yerel önizleme (emülatör değil; uygulamalardaki vektör dosyalarından üretildi): `docs/marka/yeni-logo-onizleme.png` — yuvarlak, yumuşak kare, yuvarlatılmış kare, kare maske; temalı tek renk; bildirim simgesi; banner.
- Gerçek telefona ve TV'ye kurulmadı (talimat). **Ad güncellemesi cihazda denenmedi; yalnız birim testiyle doğrulandı.**

## Ek (30 Aralık akşamı)

- Proje sahibi simgeyi, bildirim simgesini ve banner'ı onayladı; emülatör imajı indirilmeyecek, kare maskeye ve bildirim simgesine gerçek telefonda bakılacak.
- İmzalı paketler üretildi ve kontrol edildi: temiz (docs/play/yukleme-oncesi-kontrol.md).
- `docs/marka/` yeni logo kaynaklarıyla yenilendi (eski kaynaklar ve eski üretici silindi; `play-simge-512.png` ve `tv-banner-320x180.png` yeniden üretildi). `docs/play/gorseller/`: öne çıkan iki görsel ve `tv-banner-1280x720.png` yeni logoyla üretildi. Ekran görüntüsü içeren görseller (telefon-0…4, tv-1, tv-2) ve `docs/ekranlar/` eski sürümün ekranlarını gösteriyor; TV bekleme ekranı olanlarda eski işaret var, 0.9.6 cihazlara kurulunca yeniden çekilmeli.
