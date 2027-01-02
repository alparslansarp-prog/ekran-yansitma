# feyluno.com: Cloudflare kurulumu (proje sahibi yapar)

Karar (19 Aralık 2026): Cloudflare Pages + Cloudflare E-posta Yönlendirme. Şimdilik yalnız gizlilik sayfası yayınlanır.
Menü adları 19 Aralık 2026'da Cloudflare belgelerinden kontrol edildi; ekranda farklı görünürse haber verin.

## A. Alan adını Cloudflare'e taşıma (alan adı sizde kalır, yalnız DNS taşınır)

1. https://dash.cloudflare.com adresinde ücretsiz hesap açın.
2. **Domains → Onboard a domain**: `feyluno.com` yazın, **Free** planı seçin.
3. Cloudflare bulduğu DNS kayıtlarını gösterir. Alan adı yeniyse önemli bir kayıt yoktur; **Continue**.
4. Cloudflare size **iki ad sunucusu (nameserver)** verir. Bunları kopyalayın.
5. Alan adı firmanızın panelinde:
   - **DNSSEC açıksa önce kapatın** (açıkken değiştirirseniz alan adı erişilemez olur).
   - Mevcut ad sunucularını silip Cloudflare'in verdiği ikisini **aynen** yazın.
6. Bekleyin (çoğu zaman birkaç saat, en fazla 24 saat). Cloudflare'de durum **Active** olunca e-posta gelir.
7. Aynı adımları `feyluno.com.tr` için de yapın (yönlendirme ve ileride e-posta için).

## B. Gizlilik sayfasını yayınlama

1. **Workers & Pages → Create application → Get started → Drag and drop your files**.
2. Proje adı: `feyluno`. Bilgisayarınızdaki `C:\Projeler\EkranYansitma\site` klasörünü sürükleyip **Deploy site**.
3. Proje içinde **Custom domains → Set up a custom domain → `feyluno.com` → Continue**.
4. Kontrol: https://feyluno.com/gizlilik açılmalı. (Ana sayfa henüz yok; `feyluno.com` tek başına "bulunamadı" der.)

Metin değişirse aynı projeye klasörü yeniden yüklemek yeterli.

## C. destek@feyluno.com

1. **Compute → Email Service → Email Routing → Onboard Domain**: `feyluno.com` → **Done** (gereken DNS kayıtlarını
   kendisi ekler).
2. **Destination Addresses**: bugünkü destek adresinizi ekleyin; gelen kutusuna düşen e-postada
   **Verify email address**.
3. `feyluno.com` → **Routing Rules → Create routing rule**: adres `destek`, işlem **Send to an email**, hedef
   doğruladığınız adres → **Save**.
4. Başka bir e-posta hesabından destek@feyluno.com'a deneme yazın (gereksiz klasörüne de bakın).

Not: bu yalnız **gelen** postayı yönlendirir. destek@ adresinden yanıt yazmak için ayrıca bir gönderim hizmeti gerekir.
Ücret bilgisi Cloudflare'in okunan sayfasında yazmıyordu; panelde "Free" planda göründüğünü kontrol edin.

## D. feyluno.com.tr → feyluno.com

`feyluno.com.tr` Cloudflare'de **Active** olduktan sonra:

1. **DNS → Records → Add record**: tür `A`, ad `@`, adres `192.0.2.1`, **Proxied** (turuncu bulut) açık.
2. **Rules → Redirect Rules → Create rule**: tüm istekler; hedef `https://feyluno.com`, durum kodu **301**.
3. Kontrol: https://feyluno.com.tr yazınca feyluno.com'a gitmeli.

## Sonra bana söyleyin

Sayfa açılınca haber verin: adresi kontrol ederim ve mağaza belgelerine "yayında" yazarım.

## Durum (21 Aralık 2026)

- feyluno.com Cloudflare'de etkin; Pages projesi `feyluno`; https://feyluno.com/gizlilik yayında (dışarıdan kontrol edildi).
- http → https ve `/gizlilik.html` → `/gizlilik` yönlendirmeleri çalışıyor. Ana sayfa yok (404); `www` ve feyluno.com.tr açılmıyor.
- "Email Address Obfuscation" **kapatıldı**: yayındaki sayfa site/gizlilik.html ile bayt bayt aynı, destek adresi düz
  metin (dışarıdan kontrol edildi).
- E-posta yönlendirme **kuruldu**: destek@feyluno.com → altayturkalparslan@gmail.com. MX (Cloudflare, 3 kayıt) ve SPF
  dışarıdan görüldü; deneme e-postası geldi (proje sahibi). Catch-all "Drop": başka adreslere gelen posta atılır.
- Yapılmayan (yükleme için gerekmez): `www` ve feyluno.com.tr yönlendirmesi (bölüm D).

## Durum (2 Ocak 2027): site genişletildi, YAYINLANMADI

- Yeni ve değişen dosyalar: `site/index.html` (yeni logo, ürün görseli, güvenlik, ölçümler, sık sorulanlar),
  `site/yansitma.html` (kurulum ve yardım), `site/404.html`, `site/css/site.css`, `site/img/`.
  `site/gizlilik.html` **değişmedi** (SHA-256 `78834042…`, yayındakiyle aynı).
- Yayında hâlâ yalnız `/gizlilik` var. Yükleme proje sahibinde: `feyluno` Pages projesine **klasörün tamamı**
  yüklenir (`C:\Yayinlar\Feyluno\site-yukle`, `site/` ile aynı). Yalnız bir dosya yüklenirse `/gizlilik` 404 olur.
- `404.html` neden var: Cloudflare Pages belgesine göre (Serving Pages) üst düzey `404.html` yoksa bulunamayan
  adresler kök `index.html`'e düşer; `404.html` bu davranışı kapatır.
- Ekran görüntüleri yalnız `C:\Yayinlar\Feyluno\magaza-gorselleri\yeni-yukle` içinden alındı ve küçültüldü; içlerindeki
  tek QR `https://feyluno.com` (ZXing ile okundu). Çerez, analitik, betik ve dış kaynak yok.
- Play düğmeleri "yakında" durumunda; uygulamalar herkese açılınca `index.html` içindeki açıklamaya göre bağlantıya
  çevrilir. Kapalı test bağlantısı siteye konmaz.
- Önizleme görüntüleri: `C:\Yayinlar\Feyluno\site-onizleme` (depoda değil).

### Son tur (2 Ocak 2027, proje sahibinin düzeltmeleri; yine YAYINLANMADI)

- Ana görsel: TV ve yatay telefonda aynı manzara (`site/img/tv-yansitma.jpg`; kaynak
  `magaza-gorselleri\yukle\1-feyluno-tv\3-ekran-yansitma.png`, QR yok), altında "Temsili görünüm". `paylasim.png` aynı düzende.
- "Gerçek cihazlarda denedik" ana sayfada üç madde; tablonun tamamı ve dipnotlar `/yansitma#olcumler` altında.
- Yazı tipleri WOFF2 ve alt küme (Latin + Türkçe + noktalama + →): `inter.woff2` 91 KB (önce 877 KB),
  `space-grotesk.woff2` 25 KB (önce 137 KB). Araç: fonttools 4.69.1 + brotli 1.2.1 (PyPI, geçici ortam, silindi).
  ttf dosyaları siteden çıkarıldı; OFL lisans dosyaları duruyor. Uygulamalardaki yazı tipleri değişmedi.
- Onaylanan metin kararları: "İnternet gerekir mi?" yanıtı, cihaz ve marka adları (yalnız düz yazı), Film gecikmesi
  sayıları, "Şu anki sürüm ücretsizdir", örnek PIN.
- Yükleme klasörü sıfırdan yenilendi: 20 dosya, 856 KB. `gizlilik.html` SHA-256 `78834042…`, yayındakiyle aynı.
