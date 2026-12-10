# FAZ 4 adım 3b: TV'nin mDNS yayını

Tarih: 10 Aralık 2026. Cihaz: **Grundig Google TV UHD+** (Android 14), **release** APK, kablosuz adb.
Telefon bu testte kullanılmadı: yayının ağdan görüldüğü henüz doğrulanmadı (adım 3c'de telefonla).

## Ne yapıldı
- `tv-receiver/.../discovery/DiscoveryAdvertiser.kt`: `NsdManager` ile `_ekranyansit._tcp` yayını.
  Yalnızca TLS portu (47801) duyurulur; debug'daki şifresiz port duyurulmaz.
- `tv-receiver/.../discovery/ReceiverId.kt`: kalıcı UUID (geçici olarak SharedPreferences; adım 4'te DataStore).
- TV ekranında "Telefonda görünen ad: …" satırı.

## Cihazda bulunan hata ve düzeltmesi
İlk denemede servis adı olarak TV'nin cihaz adı ("Oturma Odası") kullanıldı. Sistem kaydı aldı, ama
kendi içinde `NameConflictException` attı ve uygulamaya **hiç geri çağrı gelmedi** (ne başarı ne hata).
Kayıt askıda kaldı, yayın yapılmadı.

Neden (`dumpsys servicediscovery`): TV'nin kumanda servisi `_androidtvremote2._tcp` 7 Aralık'tan beri
aynı adla ("Oturma Odası") yayında. Android 14'ün mDNS kodu ad çakışmasına türe bakmadan, yalnızca ada
göre karar veriyor. Cihaz adını kullanan her Android 14 TV'de aynı sorun beklenir.

Düzeltme (protokol v1.0.2, `docs/protokol.md` bölüm 2):
- Servis adı benzersiz: `Oturma Odası (3bfa)` (ad + kimliğin ilk 4 karakteri, en fazla 63 bayt).
- Görünen ad TXT `n` alanında; telefon bunu gösterir, `n` yoksa servis adını gösterir.
- Sistem 10 sn içinde yanıt vermezse TV ekranında "ağda görünmüyor" yazar (bir daha sessizce askıda kalmaz).

## Sonuçlar (düzeltmeden sonra)
| Kontrol | Sonuç |
|---|---|
| Birim testleri | protocol-spec 65/65, TV 28/28 |
| Release kontrolü | Geçti |
| Kayıt | "Oturma Odası (3bfa)" `_ekranyansit._tcp` port 47801; istekten onaya 0,77 sn |
| TXT (sistem logu) | `n=Oturma Odası`, `v=1`, `id=3bfa5de4-…` |
| TV ekranı | "Telefonda görünen ad: Oturma Odası" (ekran görüntüsüyle bakıldı) |
| Uygulama kapatılınca (force-stop) | Sistem kaydı kaldırdı |
| Yeniden açılınca | Yeniden yayında (3,5 sn); kimlik aynı (yeniden kurulumda da korundu) |
| Askıda kalan eski kayıt | Uygulama kapanınca sistem tarafından temizlendi |

## Not edilenler
- HOME ile arka plana geçince yayın **ve TLS sunucusu** açık kalıyor (ekran bileşeni yok edilmiyor).
  Bu, adım 2'den beri olan sunucu davranışıyla tutarlı: yayın, sunucu dinlediği sürece açık.
  Arka planda dinlemeye devam edilip edilmeyeceği adım 7 (yeniden bağlanma) ve FAZ 5'te karara bağlanmalı.
- Bilgisayardan bağımsız mDNS doğrulaması yapılamadı (Windows'un çözücüsü servis sorgusunu desteklemiyor,
  ek araç kurulmadı). Ağdan görünürlük adım 3c'de telefonla doğrulanacak.
