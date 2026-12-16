# Veri güvenliği formu taslağı (4b)

Durum: **taslak; bir madde proje sahibinin kontrolünü istiyor (aşağıda "Emin olmadığım nokta").**
Dayanak: uygulamaların bugünkü kodu ve manifest dosyaları (16 Aralık 2026). Kod değişirse (analitik, çökme raporu,
reklam, satın alma) bu form yeniden doldurulmalı.

## Uygulamalar gerçekte ne yapıyor

| Veri | Nerede | Geliştiriciye veya üçüncü tarafa gidiyor mu |
| --- | --- | --- |
| Ekran görüntüsü ve cihazda çalan ses | Telefondan TV'ye, aynı Wi-Fi içinde, TLS 1.3 ile şifreli. Diske yazılmaz. | Hayır |
| Eşleşmiş cihaz adı, sertifika parmak izi, eşleşme tarihi, son bağlantı, bağlantı geçmişi (en fazla 50 kayıt) | Yalnız cihazın kendi deposunda (DataStore) | Hayır |
| Şifreleme anahtarları | Android Keystore | Hayır |
| QR anahtarı, PIN | Yalnız bellekte; diske yazılmaz | Hayır |
| Kamera görüntüsü (QR tarama) | Yalnız cihazda işlenir, saklanmaz | Hayır |
| Analitik, çökme raporu, reklam kimliği | Yok (kütüphane yok) | — |

Sunucumuz yok; iki uygulama da internete hiçbir veri göndermez.

## Önerilen cevaplar (iki uygulama için aynı)

| Soru | Cevap |
| --- | --- |
| Uygulamanız gerekli kullanıcı verisi türlerinden herhangi birini topluyor veya paylaşıyor mu? | **Hayır** |
| Veriler aktarım sırasında şifreleniyor mu? | (Yukarıdaki "Hayır" seçilince sorulmaz; sorulursa: Evet) |
| Kullanıcı verilerinin silinmesini isteme yolu | (Sorulmaz; sorulursa: veri toplanmıyor. Yerel kayıtlar uygulamadaki "Unut" ile veya uygulama verisi silinerek kalkar.) |

## Emin olmadığım nokta

Play, "toplama"yı verinin **cihazdan dışarı aktarılması** olarak tanımlıyor. Ekran görüntüsü ve ses telefondan TV'ye
aktarılıyor. Bunu "toplama" saymamamın gerekçesi: veri geliştiriciye veya üçüncü tarafa gitmiyor, kullanıcının
kendi başlattığı işlemle kendi ikinci cihazına gidiyor ve uçtan uca şifreli (Play'in kılavuzunda uçtan uca şifreli,
gönderen ve alıcı dışında kimsenin okuyamadığı veri için muafiyet vardı). Bu yorumu ezberimdeki kılavuza göre
yaptım; form doldurulurken Play Console'daki güncel "toplama" tanımı ve muafiyet listesi okunup karşılaştırılmalı.
Tanım uymuyorsa doğru cevap: "Fotoğraflar ve videolar / Ses dosyaları: toplanıyor, paylaşılmıyor, geçici işleniyor,
uygulama işlevi için, şifreli" olur.

## Gizlilik politikası (4a) için içerik başlıkları

Politika adresi mağaza sayfasında zorunlu (kamera ve ses kaydı izni olduğu için). Alan adı kararı bekleniyor; metni
alan adı belli olunca yazarım. İçereceği başlıklar: yukarıdaki tablo, izinler ve nedenleri, veri saklama (yerel,
50 kayıt), silme yolu, çocuklar, iletişim adresi, değişiklik tarihi.

## Kodda gördüğüm, karar gerektiren bir ayar

İki uygulamanın manifestinde `android:allowBackup="true"` var. Bu, yerel kayıtların (eşleşmiş cihaz adları,
parmak izleri, bağlantı geçmişi) kullanıcının Google hesabına **Android'in kendi yedeklemesiyle** gidebileceği
anlamına gelir. Anahtarlar Keystore'da olduğu için yedeğe girmez; yani yeni telefona geri yüklenen eşleşme kayıtları
anahtarsız kalır ve çalışmaz. Önerim: yedeklemeyi kapatmak (`allowBackup="false"`) veya bu dosyaları yedekten
çıkarmak. Küçük bir değişiklik, ama gizlilikle ilgili olduğu için kararı size bırakıyorum. Cihazda yedeğin gerçekten
alınıp alınmadığını denemedim.
