# Yedekleme kapatma ve ses izni açıklaması (16 Aralık 2026)

Proje sahibinin 16 Aralık kararları. Durum: **derleme, birim testleri ve tablet (gönderici) → Grundig Google TV
denemesi geçti. Telefonla denenmedi.**

## Yedekleme

- İki uygulamada `android:allowBackup="false"` ve `res/xml/data_extraction_rules.xml` (bulut yedeği ve cihazdan
  cihaza aktarımda bütün alanlar hariç). Kullanılmayan şablon `backup_rules.xml` dosyaları silindi.
- Doğrulama: release APK'larının manifesti `aapt2` ile okundu; iki APK'da da `allowBackup=false` ve
  `dataExtractionRules` var. **Cihazda yedek alınıp geri yüklenerek denenmedi.**

## Ses izni açıklaması

- Metin: "Bu izin yalnızca telefonda çalan sesi TV'ye aktarmak için gerekli; mikrofon kullanılmaz."
  ("Devam" / "İptal"). Sistem izin penceresinden önce gösterilir. Kalıcı retten sonra yinelenmez.
- Dosyalar: `android-sender/.../ui/main/AudioDisclosure.kt` (yeni), `MainScreen.kt`, `strings.xml`,
  `AudioDisclosureTest.kt` (3 test).
- Tablette de metin "telefonda" diyor (verilen metin aynen kullanıldı).

## Mikrofon kullanılmıyor (kod incelemesi)

Depodaki tek `AudioRecord` (`capture/AudioCapture.kt`) `setAudioPlaybackCaptureConfig` ile kuruluyor (yalnız MEDIA,
GAME, UNKNOWN kullanımlı çalan sesler). `setAudioSource`, `MediaRecorder` ve `AudioSource.MIC` hiçbir yerde yok.
Bu bir kod taramasıdır; kütüphanelerin iç kodu incelenmedi.

## Testler

- Gönderici 76/76, alıcı 57/57; iki uygulamada `assembleRelease check` geçti.
- APK sha1: gönderici `226739f7…`, alıcı `d596eb4e…`.

| Tablet → TV adımı | Sonuç |
| --- | --- |
| İzin yokken "Bağlan" | Açıklama penceresi |
| "Devam" | Android'in ses kaydı penceresi |
| "İzin verme" | Ekran paylaşımı onayına geçti (ses izni olmadan devam yolu) |
| İkinci "Bağlan" (bir ret sonrası) | Açıklama yeniden |
| İkinci ret sonrası "Bağlan" | Açıklama yok, doğrudan ekran paylaşımı onayı |
| İzin verilmiş halde yansıtma | Açıklama yok; TV logunda ses akıyor (Film, kesinti 0); "Durdur" durdurdu; çökme yok |

İzinsiz yansıtmanın kendisi (yalnız görüntü) bu turda başlatılmadı; onay penceresinde "İptal et" ile çıkıldı.
TV'deki alıcı bu denemede eski sürümdü (`4de7a3fd…`); yeni alıcı APK'sı (yalnız manifest değişti) TV'ye kurulmadı.
