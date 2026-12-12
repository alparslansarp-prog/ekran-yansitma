package com.ekranyansitma.protocol.pairing

import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.ProtocolException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * QR eslesmesinin kaniti (docs/protokol.md bolum 3.2):
 *
 * `proof = HMAC-SHA256(k, "EkranYansitma QR eslesme v1|" + gonderici parmak izi + "|" + alici parmak izi)`
 *
 * Parmak izleri her tarafin TLS'te GORDUGU degerlerdir. Gonderici TLS'te yalnizca QR'daki `fp`'yi kabul
 * ettigi icin `k` yalnizca gercek aliciya gider; araya giren biri `k`'yi bilmeden kanit uretemez.
 */
object QrPairing {
  private const val LABEL = "EkranYansitma QR eslesme v1|"

  fun proof(key: ByteArray, senderFingerprint: String, receiverFingerprint: String): ByteArray {
    require(key.size == QrPayload.KEY_BYTES) { "Anahtar ${QrPayload.KEY_BYTES} bayt olmali" }
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(key, "HmacSHA256"))
    return mac.doFinal("$LABEL$senderFingerprint|$receiverFingerprint".toByteArray(Charsets.UTF_8))
  }
}

/**
 * Alicinin QR anahtari. Yalnizca bellekte tutulur, diske yazilmaz.
 *
 * - Anahtar ilk istendiginde uretilir, [lifetimeMs] boyunca gecerlidir.
 * - Ekrandaki QR, suresi dolmadan [renewBeforeMs] once yenilenir; eski anahtar kendi suresi dolana kadar
 *   gecerli kalir. Boylece kullanici tararken QR'in suresi dolmaz (12 Aralik 2026: telefon QR'i suresinin
 *   doldugu saniyede okudu ve reddedildi, ekran yenilenene kadar gecen ~1 sn icinde).
 * - Tek kullanimlik: dogru kanitla kullanilan anahtar (ekrandaki veya bir onceki) silinir; ekrandakiyse
 *   ekrana yeni QR gelir.
 * - Yanlis kanit anahtari gecersiz kilmaz: 256 bitlik anahtar tahminle bulunamaz, ve eski bir QR'i
 *   okutan biri ekrandaki gecerli QR'i bozmamalidir.
 *
 * Birden fazla is parcacigindan cagrilabilir; tum islemler kilitlidir.
 */
class QrGate(
  private val nowMs: () -> Long = System::currentTimeMillis,
  private val random: SecureRandom = SecureRandom(),
  private val lifetimeMs: Long = LIFETIME_MS,
  private val renewBeforeMs: Long = RENEW_BEFORE_MS,
) {
  init {
    require(renewBeforeMs in 0 until lifetimeMs) { "Erken yenileme suresi omurden kisa olmali" }
  }

  /** Ekrandaki QR'in anahtari. Ayni anahtar icin ayni nesne doner (arayuz degisikligi kimlikle anlar). */
  class Ticket internal constructor(internal val secret: ByteArray, val expiresAtMs: Long) {
    /** QR'a yazilacak anahtarin kopyasi. */
    fun key(): ByteArray = secret.copyOf()

    override fun toString(): String = "Ticket(expiresAtMs=$expiresAtMs)"
  }

  /** Ekranda gosterilen anahtar. */
  private var ticket: Ticket? = null

  /** Ekrandan yeni kalkmis, suresi henuz dolmamis anahtar. */
  private var previous: Ticket? = null

  /** Ekranda gosterilecek anahtar (gerekirse yenisini uretir). */
  @Synchronized
  fun current(): Ticket {
    val now = nowMs()
    val existing = ticket
    if (existing != null && now < existing.expiresAtMs - renewBeforeMs) return existing
    previous = existing?.takeIf { now < it.expiresAtMs }
    val key = ByteArray(QrPayload.KEY_BYTES).also(random::nextBytes)
    return Ticket(key, now + lifetimeMs).also { ticket = it }
  }

  /**
   * Kanit gecerli bir anahtarla (ekrandaki veya bir onceki) uyusuyorsa o anahtari kullanilmis sayar (siler)
   * ve `true` doner. Suresi dolmus, kullanilmis veya yanlis anahtarla uretilmis kanit `false`.
   */
  @Synchronized
  fun redeem(proof: ByteArray, senderFingerprint: String, ownFingerprint: String): Boolean {
    val now = nowMs()
    if (ticket?.let { now >= it.expiresAtMs } == true) ticket = null
    if (previous?.let { now >= it.expiresAtMs } == true) previous = null
    for (candidate in listOfNotNull(ticket, previous)) {
      val expected = QrPairing.proof(candidate.secret, senderFingerprint, ownFingerprint)
      if (MessageDigest.isEqual(expected, proof)) {
        if (candidate === ticket) ticket = null else previous = null
        return true
      }
    }
    return false
  }

  companion object {
    const val LIFETIME_MS = 5 * 60 * 1000L

    /** Ekrandaki QR suresi dolmadan bu kadar once yenilenir. */
    const val RENEW_BEFORE_MS = 15_000L
  }
}

/**
 * QR eslesmesinin kontrol kanalindaki mesajlasmasi (bolum 3.2). `hello_ack(paired=false)` sonrasi:
 * G→A `pair_request(method=qr, proof)`, A→G `pair_result`. Basarida alici gondericiyi, gonderici de
 * aliciyi kaydeder; alici baglantiyi kapatir, gonderici sabitlenmis parmak iziyle yeniden baglanir.
 */
object QrExchange {
  sealed interface SenderOutcome {
    data object Paired : SenderOutcome

    /** Alici reddetti ([ControlMessage.PairReason], or. `qr_invalid`). */
    data class Rejected(val reason: String?) : SenderOutcome
  }

  /**
   * Gonderici: `hello_ack(paired=false)` alindiktan sonra cagrilir. Cagiran, TLS'te alicinin parmak
   * izinin [QrPayload.fingerprint] ile ayni oldugunu ZATEN dogrulamis olmalidir (yalnizca o kabul edilir).
   *
   * @throws ProtocolException beklenmeyen mesaj; [IOException] baglanti.
   */
  fun runSender(input: InputStream, out: OutputStream, payload: QrPayload, ownFingerprint: String): SenderOutcome {
    val proof = QrPairing.proof(payload.key, ownFingerprint, payload.fingerprint)
    ControlCodec.write(ControlMessage.PairRequest(ControlMessage.PairMethod.QR, Base64.getEncoder().encodeToString(proof)), out)
    val reply = ControlCodec.read(input) ?: throw IOException("Karşı taraf bağlantıyı kapattı")
    val result = reply as? ControlMessage.PairResult ?: throw ProtocolException("pair_result beklenirken: ${reply::class.simpleName}")
    return if (result.ok) SenderOutcome.Paired else SenderOutcome.Rejected(result.reason)
  }

  /**
   * Alici: `pair_request(method=qr)` alindiktan sonra cagrilir. Kanit gecerliyse once [onPaired] (kayit),
   * sonra `pair_result(ok=true)`; kayit hata atarsa gondericiye basari bildirilmez (anahtar yine de
   * kullanilmis sayilir, ekrana yeni QR gelir). Gecersizse `pair_result(ok=false, reason=qr_invalid)`.
   *
   * @return eslesme kaydedildiyse `true`.
   */
  fun serveReceiver(
    request: ControlMessage.PairRequest,
    out: OutputStream,
    gate: QrGate,
    senderFingerprint: String,
    ownFingerprint: String,
    onPaired: () -> Unit,
  ): Boolean {
    require(request.method == ControlMessage.PairMethod.QR) { "QR istegi degil" }
    val proof = request.proof?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() }
    if (proof == null) {
      ControlCodec.write(ControlMessage.PairResult(ok = false, reason = ControlMessage.PairReason.INVALID), out)
      return false
    }
    if (!gate.redeem(proof, senderFingerprint, ownFingerprint)) {
      ControlCodec.write(ControlMessage.PairResult(ok = false, reason = ControlMessage.PairReason.QR_INVALID), out)
      return false
    }
    onPaired()
    ControlCodec.write(ControlMessage.PairResult(ok = true), out)
    return true
  }
}
