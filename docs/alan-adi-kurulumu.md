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
