package com.ekranyansitma.protocol

import java.util.UUID

/**
 * mDNS / DNS-SD kesif kaydi (docs/protokol.md bolum 2). Alici [txt] ile yayinlar, gonderici [parse] ile
 * okur. Kesif yalnizca "kim var" bilgisidir; guven KURMAZ (guven eslesmeyle, bolum 3).
 *
 * Android'e bagli degil: `NsdServiceInfo` cagrilari uygulamalarda, bicim burada.
 */
object Discovery {
  const val TXT_VERSION = "v"
  const val TXT_ID = "id"

  /** DNS etiketi siniri: servis adi en fazla 63 bayt (UTF-8). */
  const val MAX_NAME_BYTES = 63

  /** Agda gorulen bir alici. */
  data class Receiver(
    /** Kullanicinin gorecegi ad (Android cakismada sonuna " (2)" ekleyebilir). */
    val name: String,
    /** Alicinin kalici kimligi (kucuk harfli UUID). Ayni TV'yi IP degisse de tanimak icin. */
    val id: String,
    val version: Int,
  ) {
    /** Farkli surumdeki alici listede gosterilir ama baglanilmaz ("guncelleyin" denir). */
    val compatible: Boolean get() = version == Protocol.VERSION
  }

  /** Alicinin yayinlayacagi TXT alanlari. */
  fun txt(id: String, version: Int = Protocol.VERSION): Map<String, String> {
    require(isValidId(id)) { "Gecersiz alici kimligi: $id" }
    return mapOf(TXT_VERSION to version.toString(), TXT_ID to id)
  }

  /**
   * Gondericide bulunan servisi okur. Eksik/bozuk kayit `null` doner (listeye alinmaz).
   * @param txt `NsdServiceInfo.getAttributes()`: degeri olmayan anahtarda `null` olabilir.
   */
  fun parse(serviceName: String, txt: Map<String, ByteArray?>): Receiver? {
    val name = serviceName.trim().takeIf { it.isNotEmpty() } ?: return null
    val version = txt[TXT_VERSION]?.toString(Charsets.UTF_8)?.toIntOrNull()?.takeIf { it > 0 } ?: return null
    val id = txt[TXT_ID]?.toString(Charsets.UTF_8) ?: return null
    if (!isValidId(id)) return null
    return Receiver(name, id, version)
  }

  /**
   * Cihaz adini servis adina uygun hale getirir: kontrol karakterleri atilir, bosluklar tekilleşir,
   * en fazla [MAX_NAME_BYTES] bayt (cok baytli harf ortadan bolunmez). Bos kalirsa [fallback].
   */
  fun serviceName(raw: String?, fallback: String): String {
    // Once satir sonu/sekme bosluga cevrilir ("Salon\nTV" -> "Salon TV"), sonra kalan kontrol karakterleri atilir
    val cleaned = raw.orEmpty()
      .replace(Regex("\\s+"), " ")
      .filterNot { it.isISOControl() }
      .replace(Regex(" {2,}"), " ")
      .trim()
    val name = cleaned.ifEmpty { fallback.trim() }
    return truncateUtf8(name, MAX_NAME_BYTES)
  }

  /** Kanonik, kucuk harfli UUID mi (ornek: 3f1c...-....). */
  fun isValidId(id: String): Boolean =
    runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)

  private fun truncateUtf8(text: String, maxBytes: Int): String {
    if (text.toByteArray(Charsets.UTF_8).size <= maxBytes) return text
    val out = StringBuilder()
    var bytes = 0
    var i = 0
    while (i < text.length) {
      val cp = text.codePointAt(i)
      val len = String(Character.toChars(cp)).toByteArray(Charsets.UTF_8).size
      if (bytes + len > maxBytes) break
      out.appendCodePoint(cp)
      bytes += len
      i += Character.charCount(cp)
    }
    return out.toString().trimEnd()
  }
}
