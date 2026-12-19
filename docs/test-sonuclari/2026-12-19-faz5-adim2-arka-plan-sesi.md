# FAZ 5 adım 2 — Arka planda ses kısılır (19 Aralık 2026)

**Sonuç: geçti (ses seviyesi sistemden okundu; kulakla dinlenmedi).**

- Cihazlar: Galaxy A37 5G (`226739f7…`, YouTube, Oyun / sunum modu) → Grundig Google TV (sha1 `dd87af77…`, R8'li
  release, debug anahtarıyla imzalı). Ofis Wi-Fi.
- Alıcı birim testleri geçti (58); ses kısma için ayrı birim testi yok.

Uygulama arka plana geçince ses hemen kısılır (çalma ve zamanlama sürer), öne dönünce açılır. Sunucu önceki gibi
60 sn sonra kapanır (TV kalite maddesi TV-NP).

| Durum | AudioTrack seviyesi (`dumpsys media.audio_flinger`, sol/sağ) |
| --- | --- |
| Uygulama önde | 0 dB |
| Ana ekran, 6 sn | −inf (sessiz) |
| Uygulamaya dönüş | 0 dB |
| Ana ekran, 75 sn | Ses parçası kaldırıldı; "Sunucu ve yayin kapatiliyor" |

Ekran koruyucu da arka plan sayılır: ekran koruyucudayken bağlanan telefonun sesi de, kumandada tuşa basılana dek
duyulmaz (bu durum ayrıca denenmedi).
