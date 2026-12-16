package com.ekranyansitma.protocol.pairing

import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.ProtocolException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Base64

/**
 * PIN eslesmesinin kontrol kanalindaki mesajlasmasi (docs/protokol.md bolum 3.3). J-PAKE hesabi
 * [PinPairing]'de; burada yalnizca mesaj sirasi ve kodlama var. Iki uygulama da bunu kullanir.
 *
 * Sira (kontrol baglantisinin TLS'i icinde, `hello_ack(paired=false)` ve `pair_request(pin)` sonrasi):
 * 1. G→A `pake(1)`, A→G `pake(1)`
 * 2. G→A `pake(2)`, A→G `pake(2)`
 * 3. G→A `pake_confirm`; alici dogrular. Yanlissa alici `pair_result(ok=false)` yazar ve kapatir.
 * 4. A→G `pake_confirm`, ardindan A→G `pair_result(ok=true)`; gonderici alicinin onayini dogrular.
 * Alici herhangi bir noktada `pair_result(ok=false)` ile reddedebilir (or. `busy`).
 *
 * Parmak izleri her tarafin TLS'te GORDUGU degerler olmalidir (ortadaki adama karsi baglama).
 */
object PinExchange {

  /** Gonderici tarafinin sonucu. */
  sealed interface SenderOutcome {
    /** Iki taraf da dogruladi; alicinin parmak izi kaydedilebilir. */
    data object Paired : SenderOutcome

    /** Alici reddetti ([ControlMessage.PairReason]). [retryAfterSec]: PIN yolu bu kadar kilitli (v1.0.10). */
    data class Rejected(val reason: String?, val attemptsLeft: Int?, val retryAfterSec: Int? = null) : SenderOutcome

    /**
     * Alici kabul ettigini soyledi ama onayi tutmadi: araya biri girmis olabilir. Kaydedilmez.
     * (Alici gondericinin onayini dogrulamadan kendi onayini gondermez; bu durum normalde olusmaz.)
     */
    data object ReceiverNotVerified : SenderOutcome
  }

  /**
   * Gonderici: `pair_request(pin)` gonderildikten ve kullanici PIN'i girdikten sonra cagrilir.
   *
   * @throws ProtocolException beklenmeyen mesaj; [PairingException] bozuk J-PAKE verisi; [IOException] baglanti.
   */
  fun runSender(input: InputStream, out: OutputStream, pin: String, ownFingerprint: String, receiverFingerprint: String): SenderOutcome {
    val pairing = PinPairing(PinPairing.Role.SENDER, pin, ownFingerprint, receiverFingerprint)
    ControlCodec.write(ControlMessage.Pake(1, encode(pairing.round1())), out)
    val peer1 = when (val r = readPake(input, 1)) {
      is Read.Data -> r.bytes
      is Read.Result -> return r.result.toOutcome()
    }
    ControlCodec.write(ControlMessage.Pake(2, encode(pairing.round2(peer1))), out)
    val peer2 = when (val r = readPake(input, 2)) {
      is Read.Data -> r.bytes
      is Read.Result -> return r.result.toOutcome()
    }
    ControlCodec.write(ControlMessage.PakeConfirm(encode(pairing.confirmationTag(peer2))), out)
    return when (val reply = read(input)) {
      is ControlMessage.PairResult -> reply.toOutcome()
      is ControlMessage.PakeConfirm -> {
        if (!pairing.verify(decode(reply.tag))) return SenderOutcome.ReceiverNotVerified
        when (val result = read(input)) {
          is ControlMessage.PairResult -> if (result.ok) SenderOutcome.Paired else result.toOutcome()
          else -> throw ProtocolException("pair_result beklenirken: ${result.name()}")
        }
      }
      else -> throw ProtocolException("pake_confirm beklenirken: ${reply.name()}")
    }
  }

  /**
   * Alici: `pair_request(pin)` alindiktan sonra cagrilir. Gondericinin onayi dogruysa kendi onayini
   * yazar ve `true` doner; cagiran eslesmeyi kaydedip `pair_result(ok=true)` yazmalidir. `false` ise
   * PIN yanlis (veya araya biri girmis); cagiran `pair_result(ok=false)` yazmalidir.
   *
   * @throws ProtocolException beklenmeyen mesaj; [PairingException] bozuk J-PAKE verisi; [IOException] baglanti.
   */
  fun runReceiver(input: InputStream, out: OutputStream, pin: String, senderFingerprint: String, ownFingerprint: String): Boolean {
    val pairing = PinPairing(PinPairing.Role.RECEIVER, pin, senderFingerprint, ownFingerprint)
    val peer1 = (readPake(input, 1) as? Read.Data)?.bytes ?: throw ProtocolException("pake(1) bekleniyordu")
    ControlCodec.write(ControlMessage.Pake(1, encode(pairing.round1())), out)
    val peer2 = (readPake(input, 2) as? Read.Data)?.bytes ?: throw ProtocolException("pake(2) bekleniyordu")
    ControlCodec.write(ControlMessage.Pake(2, encode(pairing.round2(peer1))), out)
    val ownTag = pairing.confirmationTag(peer2)
    val confirm = read(input) as? ControlMessage.PakeConfirm ?: throw ProtocolException("pake_confirm bekleniyordu")
    if (!pairing.verify(decode(confirm.tag))) return false
    ControlCodec.write(ControlMessage.PakeConfirm(encode(ownTag)), out)
    return true
  }

  /**
   * Alicinin tum denemesi: [gate]'in gecerli PIN'iyle [runReceiver], sonra deneme sayaci ve `pair_result`.
   * Dogruysa once [onPaired] (kayit) cagrilir, sonra `pair_result(ok=true)` yazilir; kayit hata atarsa
   * gondericiye basari bildirilmez. Bozuk veri deneme sayilmaz (PIN tahmini icermez), `invalid` doner.
   * Cagiran [PinGate.tryAcquire] ile kilidi almis olmalidir.
   *
   * @return eslesme kaydedildiyse `true`.
   */
  fun serveReceiver(
    input: InputStream,
    out: OutputStream,
    gate: PinGate,
    senderFingerprint: String,
    ownFingerprint: String,
    onPaired: () -> Unit,
  ): Boolean {
    val pin = gate.currentPin()
    val verified = try {
      runReceiver(input, out, pin, senderFingerprint, ownFingerprint)
    } catch (e: PairingException) {
      ControlCodec.write(ControlMessage.PairResult(ok = false, reason = ControlMessage.PairReason.INVALID), out)
      throw e
    }
    if (verified) {
      onPaired()
      gate.onSuccess()
      ControlCodec.write(ControlMessage.PairResult(ok = true), out)
      return true
    }
    val result = when (val failure = gate.onFailure()) {
      is PinGate.Failure.WrongPin -> ControlMessage.PairResult(false, ControlMessage.PairReason.WRONG_PIN, failure.attemptsLeft)
      is PinGate.Failure.Renewed ->
        ControlMessage.PairResult(false, ControlMessage.PairReason.PIN_RENEWED, retryAfterSec = seconds(failure.lockMs))
    }
    ControlCodec.write(result, out)
    return false
  }

  /**
   * Alici: `pair_request(pin)` alininca, PIN gostermeden ONCE cagrilir. PIN yolu kilitliyse (cok fazla yanlis
   * deneme) `pair_result(ok=false, reason=locked, retryAfterSec)` yazar ve `true` doner; cagiran PIN gostermez ve
   * baglantiyi kapatir (v1.0.10).
   */
  fun refuseIfLocked(gate: PinGate, out: OutputStream): Boolean {
    val lockMs = gate.lockedForMs()
    if (lockMs <= 0) return false
    ControlCodec.write(ControlMessage.PairResult(false, ControlMessage.PairReason.LOCKED, retryAfterSec = seconds(lockMs)), out)
    return true
  }

  /** Kalan sure, yukari yuvarlanmis saniye (en az 1): gonderici erken denemesin. */
  private fun seconds(ms: Long): Int = ((ms + 999) / 1000).coerceAtLeast(1).toInt()

  /** `pake` okumasinin sonucu: beklenen turun verisi veya karsinin erken `pair_result`'u. */
  private sealed interface Read {
    class Data(val bytes: ByteArray) : Read

    class Result(val result: ControlMessage.PairResult) : Read
  }

  private fun readPake(input: InputStream, round: Int): Read =
    when (val message = read(input)) {
      is ControlMessage.Pake -> {
        if (message.round != round) throw ProtocolException("pake($round) beklenirken pake(${message.round})")
        Read.Data(decode(message.data))
      }
      is ControlMessage.PairResult -> Read.Result(message)
      else -> throw ProtocolException("pake($round) beklenirken: ${message.name()}")
    }

  /** Alicinin onayindan ONCE gelen sonuc: `ok=true` olamaz (onaysiz kabul guvenilmez). */
  private fun ControlMessage.PairResult.toOutcome(): SenderOutcome =
    if (ok) SenderOutcome.ReceiverNotVerified else SenderOutcome.Rejected(reason, attemptsLeft, retryAfterSec)

  private fun read(input: InputStream): ControlMessage =
    ControlCodec.read(input) ?: throw IOException("Karşı taraf bağlantıyı kapattı")

  private fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

  private fun decode(text: String): ByteArray =
    try {
      Base64.getDecoder().decode(text)
    } catch (e: IllegalArgumentException) {
      throw PairingException("Eslesme verisi base64 degil", e)
    }

  private fun ControlMessage.name(): String = this::class.simpleName ?: "?"
}
