package com.ekranyansitma.protocol.pairing

import com.ekranyansitma.protocol.Discovery
import com.ekranyansitma.protocol.Protocol
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Base64

/**
 * Alicinin (TV) ekranda gosterdigi QR'in icerigi (docs/protokol.md bolum 3.2):
 *
 * `ekranyansit://pair?v=1&id=<alici-id>&h=<ipv4>&p=<port>&fp=<parmak-izi>&k=<anahtar>&n=<ad>`
 *
 * - [key] 32 bayt rastgele, tek kullanimlik, 5 dk gecerli ([QrGate]). QR metninde base64url (dolgusuz).
 * - [fingerprint] alicinin TLS sertifikasinin parmak izi: gonderici baglanirken yalnizca bunu kabul eder.
 * - [name] (v1.0.4, istege bagli) gonderici eslesmeyi bu adla kaydeder.
 *
 * Kameradan gelen metin guvenilmez: [parse] bicime uymayan her seyi `null` ile reddeder.
 */
class QrPayload(
  val id: String,
  val host: String,
  val port: Int,
  val fingerprint: String,
  val key: ByteArray,
  val name: String? = null,
) {
  init {
    require(Discovery.isValidId(id)) { "Gecersiz alici kimligi" }
    require(isIpv4(host)) { "Gecersiz IPv4 adresi" }
    require(port in 1..65535) { "Gecersiz port" }
    require(isFingerprint(fingerprint)) { "Gecersiz parmak izi" }
    require(key.size == KEY_BYTES) { "Anahtar $KEY_BYTES bayt olmali" }
    require(name == null || name.toByteArray(Charsets.UTF_8).size <= Discovery.MAX_NAME_BYTES) { "Ad cok uzun" }
  }

  /** QR'a yazilacak metin. */
  fun encode(): String = buildString {
    append(PREFIX)
    append("v=").append(Protocol.VERSION)
    append("&id=").append(id)
    append("&h=").append(host)
    append("&p=").append(port)
    append("&fp=").append(fingerprint)
    append("&k=").append(B64URL.encodeToString(key))
    if (name != null) append("&n=").append(URLEncoder.encode(name, "UTF-8"))
  }

  /** Anahtar loglara dusmesin diye yazdirilmaz. */
  override fun toString(): String = "QrPayload(id=$id, host=$host, port=$port, fp=${fingerprint.take(16)}…, name=$name)"

  companion object {
    const val SCHEME = "ekranyansit"
    const val PREFIX = "$SCHEME://pair?"
    const val KEY_BYTES = 32

    /** QR metninin ust siniri; kameradan gelen asiri uzun metin hic islenmez. */
    const val MAX_TEXT_CHARS = 512

    private val B64URL = Base64.getUrlEncoder().withoutPadding()
    private val FINGERPRINT = Regex("[0-9a-f]{64}")
    private val KNOWN_KEYS = setOf("v", "id", "h", "p", "fp", "k", "n")

    /**
     * Kameradan okunan metni cozer. Bizim QR'imiz degilse, surumu farkliysa veya herhangi bir alan
     * eksik/bozuksa `null`. (Bilinmeyen alanlar ileriki surumler icin yok sayilir.)
     */
    fun parse(text: String): QrPayload? {
      if (text.length > MAX_TEXT_CHARS || !text.startsWith(PREFIX)) return null
      val fields = HashMap<String, String>()
      for (part in text.substring(PREFIX.length).split('&')) {
        val eq = part.indexOf('=')
        if (eq <= 0) return null
        val k = part.substring(0, eq)
        val v = runCatching { URLDecoder.decode(part.substring(eq + 1), "UTF-8") }.getOrNull() ?: return null
        if (k in KNOWN_KEYS && fields.put(k, v) != null) return null // ayni alan iki kez
      }
      if (fields["v"] != Protocol.VERSION.toString()) return null
      val key = runCatching { Base64.getUrlDecoder().decode(fields["k"] ?: return null) }.getOrNull() ?: return null
      return runCatching {
        QrPayload(
          id = fields["id"] ?: return null,
          host = fields["h"] ?: return null,
          port = fields["p"]?.toIntOrNull() ?: return null,
          fingerprint = fields["fp"] ?: return null,
          key = key,
          name = fields["n"]?.takeIf { it.isNotBlank() },
        )
      }.getOrNull()
    }

    fun isFingerprint(text: String): Boolean = FINGERPRINT.matches(text)

    /** Yalnizca nokta ayrimli ondalik IPv4 (DNS adi cozulmez; onde sifir kabul edilmez). */
    fun isIpv4(text: String): Boolean {
      val parts = text.split('.')
      return parts.size == 4 && parts.all { p ->
        p.isNotEmpty() && p.length <= 3 && p.all { it in '0'..'9' } && (p == "0" || !p.startsWith("0")) && p.toInt() <= 255
      }
    }
  }
}
