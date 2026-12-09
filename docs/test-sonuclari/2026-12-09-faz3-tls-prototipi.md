# FAZ 3 — TLS 1.3 + parmak izi sabitleme prototipi (açık soru 2)

- **Tarih:** 2026-12-09
- **Derleme:** debug

Sorulan soru: kendinden imzalı sertifika ve parmak izi doğrulamasıyla, karşılıklı kimlik doğrulamalı TLS 1.3 Android'de çalışıyor mu? Maliyeti ne?

## Ne yapıldı

**Ortak modül (`protocol-spec/.../tls/Tls.kt`)**
- Parmak izi: sertifikanın DER kodlamasının SHA-256 özeti.
- `PinnedTrustManager`: güven bir sertifika otoritesine değil, kabul edilen parmak izlerine dayanır.
- Yalnızca TLS 1.3 kabul edilir. Alıcıda istemci sertifikası zorunludur.

**Cihaz kimliği (`DeviceIdentity`, iki uygulamada)**
- Android Keystore'da ECDSA P-256 anahtarı ve Keystore'un ürettiği kendinden imzalı sertifika.
- Özel anahtar cihazdan çıkmaz.

**Debug bağlantısı iki yollu**
- `IP` → şifresiz TCP (port 47800).
- `IP#parmakizi` → TLS 1.3 (port 47801).
- Eşleşme henüz yok: alıcı her göndericiyi kabul edip parmak izini kayda yazıyor. Alıcının parmak izi göndericiye elle giriliyor; FAZ 4'te QR ile taşınacak.

## Sonuçlar

### 1. JVM testleri (PC, gerçek el sıkışma) — 5/5 geçti
- Doğru parmak izleriyle karşılıklı TLS 1.3 kuruluyor ve veri geçiyor.
- Sahte alıcı (beklenmeyen sertifika) reddediliyor.
- Eşleşmemiş gönderici reddediliyor.
- TLS 1.2 kabul edilmiyor.

### 2. Gerçek cihaz: telefon → USB/adb tüneli → emülatördeki alıcı
Bu yol bilerek seçildi: tabletin Wi-Fi'si o sırada kullanılamaz durumdaydı (aşağıda).

| Kontrol | Sonuç |
|---|---|
| Telefonun Keystore anahtarı TLS istemci sertifikası olarak | ✅ çalıştı |
| Emülatörün Keystore anahtarı TLS sunucu sertifikası olarak | ✅ çalıştı |
| Anlaşılan protokol ve şifre takımı | `TLSv1.3`, `TLS_AES_128_GCM_SHA256` |
| Alıcı göndericinin parmak izini görüyor mu | ✅ (`3393 9c51…`) |
| Doğru parmak iziyle görüntü akışı | ✅ 40 sn, ~1450 kare |
| Yanlış parmak izi (son hane değiştirildi) | ✅ reddedildi. Gönderici "Tanınmayan cihaz" dedi, alıcıya hiç kare geçmedi |
| Uygulama yeniden kurulduktan sonra kimlik | ✅ aynı kaldı (Keystore anahtarı korunuyor) |
| El sıkışma süresi | ~840–880 ms (emülatör yavaş; gerçek cihazda ölçülmeli) |

**Bulunan ve düzeltilen hata.** TLS soketini kapatmak karşı tarafa bir kapanış mesajı yazar, yani bir ağ işlemidir. Ana iş parçacığında yapıldığı için gönderici durdurulurken `NetworkOnMainThreadException` ile çöktü. Kapatma artık arka planda yapılıyor; alıcıdaki aynı risk de giderildi. Düzeltmeden sonraki üç koşuda çökme olmadı.

### 3. Maliyet: aynı USB+emülatör yolunda şifresiz ve TLS karşılaştırması (40'ar sn)

| Koşu | toplam medyan | toplam p95 | ağ medyan | ağ p95 |
|---|---|---|---|---|
| Şifresiz | 126 ms | 238 ms | 57 ms | 128 ms |
| TLS (1) | 152 ms | 258 ms | 83 ms | 184 ms |
| TLS (2) | 168 ms | 289 ms | 90 ms | 207 ms |

- Bu yolda TLS "ağ" bölümüne medyan **~25–35 ms** ekledi.
- "Ağ" bölümü alıcının veriyi okuyup şifresini çözmesini de içeriyor. Alıcı bir emülatör ve şifre çözmesi yazılımla yapılıyor olabilir.
- Bu nedenle bu fark gerçek cihaz maliyeti **olarak kullanılamaz**. Ölçülmesi gereken: tablet ve TV'de, iyi Wi-Fi'de, şifresiz ile TLS art arda.
- Toplam gecikmenin yüksek olması (~130–170 ms) emülatörün yazılımla kod çözmesinden geliyor; ağ dışı bölümler iki yolda benzer.

### 4. Tablet (Wi-Fi) denemesi — sonuçsuz
- Tablet o sırada 2,4 GHz bandındaydı ve telefona ping'i ort. ~500 ms, en kötü ~1 sn idi.
- Telefon tarafında TLS el sıkışması tamamlandı: alıcının parmak izi doğrulandı, ~1,5 sn sürdü.
- Tablet ise el sıkışmayı 5 sn içinde bitiremedi ve bağlantıyı zaman aşımıyla kapattı.
- Aynı dakikalarda şifresiz bağlantıda da saniyelerce takılma vardı. Bu yüzden sebebin ağ mı yoksa kod mu olduğu ayırt edilemedi.
- **İyi ağda tekrar edilecek.**
- Ek not: 5 sn'lik "hello" zaman aşımı TLS el sıkışmasını da kapsıyor. Kötü ağda bu süre kısa kalabilir; gerçek bağlantı katmanında (FAZ 4) gözden geçirilecek.

## Açık soru 2 için durum
- **Karar:** TLS 1.3, Android Keystore'da EC P-256 anahtar ve kendinden imzalı sertifika, `PinnedTrustManager` ile parmak izi sabitleme, alıcıda istemci sertifikası zorunlu.
- **Yöntem çalışıyor:** JVM'de ve gerçek telefonla emülatör arasında doğrulandı.
- **Eksikler:**
  - Gerçek cihazda iyi Wi-Fi'de maliyet ölçümü.
  - Tablet/TV'de sunucu tarafı el sıkışmasının iyi ağda doğrulanması.
