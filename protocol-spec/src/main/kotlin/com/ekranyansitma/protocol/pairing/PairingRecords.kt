package com.ekranyansitma.protocol.pairing

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Eslesmis cihazlar ve baglanti gecmisi: yerel kaydin icerigi (docs/protokol.md bolum 3.5).
 *
 * Yalnizca GIZLI OLMAYAN bilgiler: ad, sertifika parmak izi (TLS'te zaten acik gorunur), istege bagli
 * cihaz kimligi (mDNS'te zaten yayinlanir) ve zamanlar. Ozel anahtar Keystore'dan cikmaz; QR anahtari
 * ve PIN yalnizca bellekte tutulur. Bu sinifa gizli alan EKLENMEZ (testi bunu denetler).
 *
 * Degismez veri: her islem yeni bir [PairingRecords] dondurur; uygulamalar bunu DataStore'da saklar.
 * Gonderici karsi taraf olarak TV'leri, alici gondericileri kaydeder; kurallar aynidir.
 */
@Serializable
data class PairingRecords(
  val version: Int = VERSION,
  val devices: List<PairedDevice> = emptyList(),
  /** En yeni sonda; en fazla [MAX_HISTORY] kayit. */
  val history: List<ConnectionRecord> = emptyList(),
) {

  /** @param id karsi tarafin cihaz kimligi (TV'nin mDNS `id`'si); bilinmiyorsa `null`. */
  @Serializable
  data class PairedDevice(
    val name: String,
    val fingerprint: String,
    val pairedAtMs: Long,
    val lastConnectedMs: Long? = null,
    val id: String? = null,
  )

  @Serializable
  data class ConnectionRecord(val name: String, val fingerprint: String, val atMs: Long)

  fun isPaired(fingerprint: String?): Boolean = fingerprint != null && devices.any { it.fingerprint == fingerprint }

  fun find(fingerprint: String): PairedDevice? = devices.firstOrNull { it.fingerprint == fingerprint }

  /** Eslesmeyi ekler; ayni parmak izi zaten varsa ad, kimlik ve eslesme tarihi yenilenir. */
  fun pair(name: String, fingerprint: String, nowMs: Long, id: String? = null): PairingRecords {
    requireFingerprint(fingerprint)
    val clean = cleanName(name)
    val existing = find(fingerprint)
    val device = PairedDevice(clean, fingerprint, nowMs, existing?.lastConnectedMs, id ?: existing?.id)
    return copy(devices = devices.filterNot { it.fingerprint == fingerprint } + device)
  }

  /** Eslesmeyi siler; gecmis kayitlari kalir (yalnizca bilgi). */
  fun unpair(fingerprint: String): PairingRecords = copy(devices = devices.filterNot { it.fingerprint == fingerprint })

  /**
   * Basarili baglantiyi yazar: cihazin son baglanti ani guncellenir, gecmise kayit eklenir
   * (en eskiler silinerek en fazla [MAX_HISTORY]). Eslesmemis cihaz icin degisiklik yapmaz.
   *
   * [name]: karsi tarafin bu baglantida bildirdigi ad. Verilmisse ve bos degilse eslesme kaydindaki ad
   * yenilenir (kullanici adini degistirmis olabilir). Cagiran, [fingerprint]'in TLS sertifikasindan
   * geldiginden emin olmalidir: ad yalnizca kimligi dogrulanmis cihaz icin degisir, kayit eklenmez.
   */
  fun recordConnection(fingerprint: String, nowMs: Long, name: String? = null): PairingRecords {
    val device = find(fingerprint) ?: return this
    val shown = if (name.isNullOrBlank() || name.all { it.isISOControl() || it.isWhitespace() }) device.name else cleanName(name)
    val updated = devices.map { if (it.fingerprint == fingerprint) it.copy(name = shown, lastConnectedMs = nowMs) else it }
    return copy(devices = updated, history = (history + ConnectionRecord(shown, fingerprint, nowMs)).takeLast(MAX_HISTORY))
  }

  fun encode(): ByteArray = json.encodeToString(serializer(), this).encodeToByteArray()

  companion object {
    const val VERSION = 1
    const val MAX_HISTORY = 50
    const val MAX_NAME_CHARS = 64
    private val FINGERPRINT = Regex("[0-9a-f]{64}")

    private val json = Json {
      ignoreUnknownKeys = true
      explicitNulls = false
    }

    /** Bozuk veya okunamayan icerikte [InvalidRecordsException]. Bos girdi = bos kayit. */
    fun decode(bytes: ByteArray): PairingRecords {
      if (bytes.isEmpty()) return PairingRecords()
      val records = try {
        json.decodeFromString(serializer(), bytes.decodeToString())
      } catch (e: SerializationException) {
        throw InvalidRecordsException("kayit okunamadi", e)
      } catch (e: IllegalArgumentException) {
        throw InvalidRecordsException("kayit okunamadi", e)
      }
      if (records.version > VERSION) throw InvalidRecordsException("desteklenmeyen kayit surumu ${records.version}")
      // Elle bozulmus veya eski bicimli kayit guven listesine giremez
      return records.copy(
        devices = records.devices.filter { FINGERPRINT.matches(it.fingerprint) },
        history = records.history.takeLast(MAX_HISTORY),
      )
    }

    fun isValidFingerprint(fingerprint: String): Boolean = FINGERPRINT.matches(fingerprint)

    private fun requireFingerprint(fingerprint: String) =
      require(FINGERPRINT.matches(fingerprint)) { "parmak izi 64 karakter kucuk harf onaltilik olmali" }

    private fun cleanName(name: String): String =
      name.filterNot { it.isISOControl() }.trim().take(MAX_NAME_CHARS)
        // Kesim bir emojinin (vekil cift) ortasina denk gelirse yarim karakter birakilmaz
        .let { if (it.isNotEmpty() && it.last().isHighSurrogate()) it.dropLast(1) else it }
        .trim().ifEmpty { "Adsiz cihaz" }
  }
}

class InvalidRecordsException(message: String, cause: Throwable? = null) : Exception(message, cause)
