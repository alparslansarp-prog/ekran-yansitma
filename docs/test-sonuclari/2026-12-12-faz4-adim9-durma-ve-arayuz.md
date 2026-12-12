# FAZ 4 adım 9 — Durma durumları ve telefon arayüzü (12 Aralık 2026)

Durum: **telefon → tablet testlerinin hepsi geçti.** Grundig TV'de denenmedi.

- Gönderici: Galaxy A37 (SM-A376B, Android 17), release. Alıcı: Galaxy Tab S10+ (SM-X820, Android 16), tv-receiver release
  (eşleşme silme ve devralma testlerinde debug: eşleşmeyi uzaktan silen araç yalnız onda var).
- Ağ: ev modemi, 5 GHz. Yeni kütüphane yok.

## "Durdur" her durumda kesin durduruyor mu?

Her satırda durdurduktan sonra: yakalama servisi kapalı, sistemde ekran yakalama kaydı yok, sonraki 15 sn'de bağlanma denemesi yok.

| Durum | Sonuç | Alıcının gördüğü |
|---|---|---|
| Uygulama ön planda, ekrandaki düğme | durdu | "kullanici durdurdu" |
| Ana ekrandayken bildirimden | durdu | "kullanici durdurdu" |
| Başka uygulamadayken bildirimden | durdu | "kullanici durdurdu" |
| Uygulama ön planda, bildirimden | durdu | "kullanici durdurdu" |
| TV kapalı, yeniden denerken, ekrandan | durdu; TV açılınca bağlanmadı | yeni bağlantı yok |
| TV kapalı, yeniden denerken, bildirimden | durdu; TV açılınca bağlanmadı | yeni bağlantı yok |

Bir yarış hatası da giderildi: "Durdur"a tam TLS bağlantısı kurulurken basılırsa oturum yine de açılabiliyordu. Birim testi eklendi.

## Kendiliğinden durma

| Durum | Ekrandaki açıklama |
|---|---|
| Ekran kilitlendi (uygulama önde / başka uygulamada) | "Ekran kilitlendiği için Android yansıtmayı durdurdu…" + Yeniden bağlan |
| Durum çubuğundan "Paylaşımı durdur" | "Ekran paylaşımı telefondan durduruldu…" + Yeniden bağlan |
| TV'de eşleşme silinmiş | "[TV] bu telefonu artık tanımıyor…" + Yeniden eşleş (PIN penceresi açılır) |
| Başka cihaz devraldı | "Yansıtma [ad] tarafından devralındı." + Yeniden bağlan |

- Hepsinde yakalama servisi kapandı, çökme yok. Aynı açıklama bildirim olarak da kalıyor.
- "Yeniden bağlan" kilitten ve devralmadan sonra çalıştı; yerinden edilen cihaz kendiliğinden dönmedi (20 sn izlendi).
- Önceden eşleşmesi silinmiş telefon yakalamayı boşuna sürdürüyordu; artık duruyor.
- Testteki telefonda ekran kilidi "kaydırma"; PIN/desenli kilit denenmedi.

## Bağlantı sorunları (yakalama sürer, kendiliğinden devam eder)

| Durum | Mesaj | Düzelince |
|---|---|---|
| Telefonda Wi-Fi kapalı | "Telefon Wi-Fi'ye bağlı değil. Wi-Fi'yi açın…" | devam etti |
| TV uygulaması kapalı | "TV'deki … uygulaması kapalı. TV'de uygulamayı açın…" | (adım 7'de ölçüldü) |
| TV'nin Wi-Fi'ı kapalı, ilk 15 sn | "TV'ye ulaşılamıyor, yeniden deneniyor…" | |
| aynı, 15 sn'den sonra | + TV açık mı, aynı ağ/bant mı, **"Sorun sürerse TV'nin Wi-Fi'ını kapatıp açın."** | devam etti |

## Arayüz
- **Ana ekran:** durum kartı (TV adı, Durdur, bağlantı, ses), TV listesi (Bağlan / Eşleş), QR tara, oynatma modu, yansıtılamayan içerikler açıklaması. Ekran kaydırılabiliyor.
- **Ayarlar:** görünen ad (test: yazılan ad TV'ye gitti; boş bırakınca telefonun adına döndü), eşleşmiş TV'ler ve "Unut".
- Elle IP alanı, istatistikler ve bağlantı yöntemi yalnız debug derlemesinde.
- Uygulama adının yazımı düzeltildi ("Ekran Yansıtma"); `applicationId` değişmedi.

## Protokol v1.0.8: yeniden eşleşme
Telefonda "Unut" denince TV telefonu hâlâ tanıdığı için PIN istemiyor, yeniden eşleşilemiyordu. Telefon artık eşleşmek için geldiğini söylüyor (`hello.pairing`); TV kaydı olsa da PIN istiyor. PIN şartı değişmedi. Test: unut → PIN → bağlan geçti.

## Başlıca dosyalar (`android-sender/.../sender/`)
| Dosya | Görev |
|---|---|
| `stream/LinkProblem.kt` (yeni) | Hata türleri ve bağlantı durumu |
| `capture/StatusTexts.kt` (yeni) | Durum metinleri; ekran ve bildirim aynısını kullanır |
| `capture/ScreenCaptureService.kt`, `CaptureSession.kt` | Durma nedenleri, bildirimler, 15 sn kuralı |
| `stream/DeviceName.kt` | Görünen ad |
| `ui/main/` | `MainScreen` (akış), `StatusCard`, `MainSections`, `PairingDialogs`, `LastReceiver` |
| `ui/settings/SettingsScreen.kt` (yeni) | Ayarlar |

## Birim testleri
protocol-spec 100, tv-receiver 55, android-sender 70: hepsi geçti. Release derlemeleri ve release kontrolü geçti.

## Açık kalanlar
- TV'ye hiç ulaşılamazsa yakalama, kullanıcı durdurana dek sürer (pil ve gizlilik). Örneğin 10 dk sonra kendiliğinden durması ürün kararı.
- Android'in paylaşım penceresinde varsayılan "Tek bir uygulamayı paylaş"; kullanıcı tüm ekranı kendisi seçiyor. Doğrudan tüm ekran sorulabilir; ürün kararı.
- QR taraması bu adımda yeniden denenmedi (el ile tarama gerekir); kod yolu değişmedi, pencereleri başka dosyaya taşındı.
