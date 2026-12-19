# FAZ 5 adım 3 — TV'de eşleşmiş cihazları kumandayla silme (19 Aralık 2026)

**Sonuç: geçti.** Kumanda tuşları `adb input keyevent` ile verildi; gerçek kumandayla denenmedi.

- Cihazlar: Grundig Google TV (alıcı, sha1 `7409e667…`, R8'li release, debug anahtarıyla imzalı), Galaxy A37 5G
  (`226739f7…`). Ofis Wi-Fi. Alıcı derlemesi ve birim testleri geçti; yeni panel için ayrı birim testi yok.

Bekleme ekranına "Eşleşmiş cihazlar (n)" düğmesi eklendi; açılan tam ekran panel cihaz adı ve son bağlantı (yoksa
eşleşme) tarihini gösterir. Silme onay ister, odak "Vazgeç"te başlar. Panel ayrı sayfa değildir (sunucu açık kalır) ve
QR'ı örter.

| Durum | Sonuç |
| --- | --- |
| Açılışta odak | Düğmede |
| Merkez tuşla panel, aşağı / yukarı, "Geri" | Çalıştı; odak beyaz zeminle görünüyor |
| 9 kayıtlı liste | Kumandayla kaydı, son satıra ve "Kapat"a ulaşıldı |
| Onayda "Vazgeç" | Kayıt silinmedi |
| Onayda "Sil" | A37'nin kaydı silindi (9 → 8) |
| Silinen telefon bağlanınca | Reddedildi: "… bu telefonu artık tanımıyor … Yeniden eşleşin" |
| Panel açıkken PIN isteği | Panel kapandı, PIN göründü |
| PIN ile yeniden eşleşme ve yansıtma | Geçti (8 → 9) |
| Bekleme ekranında "Geri" | TV ana ekranı |

Not: aynı adlı kayıtlar birikebiliyor (uygulama yeniden kurulunca telefon yeni kimlikle eşleşir); liste onları yalnız
tarihle ayırt ediyor.
