package com.ekranyansitma.protocol.pairing

import org.bouncycastle.crypto.CryptoException
import org.bouncycastle.crypto.agreement.jpake.JPAKEParticipant
import org.bouncycastle.crypto.agreement.jpake.JPAKEPrimeOrderGroups
import org.bouncycastle.crypto.agreement.jpake.JPAKERound1Payload
import org.bouncycastle.crypto.agreement.jpake.JPAKERound2Payload
import org.bouncycastle.crypto.digests.SHA256Digest
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * PIN ile eslesme (docs/protokol.md bolum 3.3 ve bolum 8 soru 1).
 *
 * Neden PAKE: 6 haneli PIN'i (veya ozetini/HMAC'ini) dogrudan gondermek, araya giren birinin PIN'i
 * 1.000.000 denemeyle CEVRIMDISI bulmasina izin verir. J-PAKE (RFC 8236, Bouncy Castle) ile her
 * oturumda saldirgan en fazla BIR PIN tahmini yapabilir; deneme siniri (3) bunu daha da daraltir.
 *
 * Grup: NIST 3072 bit asal mertebeli grup (~128 bit guvenlik), SHA-256. Bouncy Castle'in eliptik egri
 * surumu (ECJPAKE) kullanilamadi: sifir bilgi kanitinin (ECSchnorrZKP) kurucusu paket disina kapali,
 * yani agdan gelen mesaj yeniden olusturulamiyor. Sonlu alan surumunun tum mesaj siniflari acik.
 *
 * Ortadaki adama karsi baglama: J-PAKE kontrol kanalindaki TLS baglantisinin icinde yapilir ve anahtar
 * onayina her iki tarafin TLS'te GORDUGU sertifika parmak izleri katilir. Saldirgan J-PAKE mesajlarini
 * oldugu gibi aktarsa bile iki taraf farkli parmak izleri gordugu icin onaylar tutmaz.
 *
 * Akis (her nesne yalnizca BIR eslesme denemesi icindir):
 * 1. Iki taraf da [round1] gonderir.
 * 2. Karsinin turu-1 ile [round2] uretilir ve gonderilir.
 * 3. Karsinin turu-2 ile [confirmationTag] uretilir; once gonderici gonderir.
 * 4. [verify] karsinin onayini dogrular. `true` ise karsinin parmak izi "eslesmis" olarak kaydedilebilir.
 *
 * @param senderFingerprint ve [receiverFingerprint] bu tarafin TLS'te gordugu degerler (kendi + karsinin).
 */
class PinPairing(
  private val role: Role,
  pin: String,
  senderFingerprint: String,
  receiverFingerprint: String,
  random: SecureRandom = SecureRandom(),
) {
  enum class Role(val participantId: String) {
    SENDER("ekranyansitma-sender"),
    RECEIVER("ekranyansitma-receiver"),
  }

  private val binding = "$senderFingerprint|$receiverFingerprint".toByteArray(Charsets.US_ASCII)
  private val participant: JPAKEParticipant
  private var key: ByteArray? = null

  init {
    require(PIN_REGEX.matches(pin)) { "PIN 6 rakam olmali" }
    participant = JPAKEParticipant(role.participantId, pin.toCharArray(), JPAKEPrimeOrderGroups.NIST_3072, SHA256Digest(), random)
  }

  fun round1(): ByteArray = encodeRound1(participant.createRound1PayloadToSend())

  /** @throws PairingException karsinin mesaji bozuk veya gecersizse */
  fun round2(peerRound1: ByteArray): ByteArray {
    guard { participant.validateRound1PayloadReceived(decodeRound1(peerRound1)) }
    return encodeRound2(participant.createRound2PayloadToSend())
  }

  /** @throws PairingException karsinin mesaji bozuk veya gecersizse */
  fun confirmationTag(peerRound2: ByteArray): ByteArray {
    guard { participant.validateRound2PayloadReceived(decodeRound2(peerRound2)) }
    val keying = toFixed(participant.calculateKeyingMaterial(), KEYING_BYTES)
    key = MessageDigest.getInstance("SHA-256").run {
      update(KDF_LABEL)
      update(keying)
      update(binding)
      digest()
    }
    return tag(role)
  }

  /** Karsinin onayi dogru mu? `false` ise PIN yanlis girilmis veya araya biri girmis demektir. */
  fun verify(peerTag: ByteArray): Boolean {
    val peer = if (role == Role.SENDER) Role.RECEIVER else Role.SENDER
    return MessageDigest.isEqual(tag(peer), peerTag)
  }

  private fun tag(of: Role): ByteArray {
    val k = checkNotNull(key) { "once confirmationTag cagrilmali" }
    return Mac.getInstance("HmacSHA256").run {
      init(SecretKeySpec(k, "HmacSHA256"))
      doFinal("confirm:${of.participantId}".toByteArray(Charsets.US_ASCII))
    }
  }

  private inline fun guard(block: () -> Unit) {
    try {
      block()
    } catch (e: CryptoException) {
      throw PairingException("Gecersiz eslesme mesaji: ${e.message}", e)
    } catch (e: IllegalArgumentException) {
      throw PairingException("Gecersiz eslesme mesaji: ${e.message}", e)
    } catch (e: IllegalStateException) {
      throw PairingException("Eslesme sirasi bozuk: ${e.message}", e)
    }
  }

  companion object {
    private val PIN_REGEX = Regex("[0-9]{6}")
    private val KDF_LABEL = "EkranYansitma PIN eslesme v1\u0000".toByteArray(Charsets.US_ASCII)
    /** NIST 3072 grubunun p'si 3072 bit; anahtar malzemesi en fazla bu boyda. */
    private const val KEYING_BYTES = 384

    /** Alicinin ekranda gosterecegi yeni PIN (000000–999999, bastaki sifirlar korunur). */
    fun generatePin(random: SecureRandom = SecureRandom()): String = "%06d".format(random.nextInt(1_000_000))

    private fun toFixed(value: BigInteger, size: Int): ByteArray {
      val raw = value.toByteArray()
      return when {
        raw.size == size -> raw
        raw.size > size -> raw.copyOfRange(raw.size - size, raw.size) // isaret bayti
        else -> ByteArray(size - raw.size) + raw
      }
    }

    // --- Ikili kodlama (kontrol kanalinda base64 olarak tasinir) ---

    private fun encodeRound1(p: JPAKERound1Payload): ByteArray = encode {
      writeUTF(p.participantId)
      int(p.gx1)
      int(p.gx2)
      zkp(p.knowledgeProofForX1)
      zkp(p.knowledgeProofForX2)
    }

    private fun decodeRound1(bytes: ByteArray): JPAKERound1Payload = decode(bytes) {
      JPAKERound1Payload(readUTF(), int(), int(), zkp(), zkp())
    }

    private fun encodeRound2(p: JPAKERound2Payload): ByteArray = encode {
      writeUTF(p.participantId)
      int(p.a)
      zkp(p.knowledgeProofForX2s)
    }

    private fun decodeRound2(bytes: ByteArray): JPAKERound2Payload = decode(bytes) {
      JPAKERound2Payload(readUTF(), int(), zkp())
    }

    private inline fun encode(block: DataOutputStream.() -> Unit): ByteArray =
      ByteArrayOutputStream().also { DataOutputStream(it).block() }.toByteArray()

    private inline fun <T> decode(bytes: ByteArray, block: DataInputStream.() -> T): T {
      if (bytes.size > MAX_MESSAGE_BYTES) throw PairingException("Eslesme mesaji cok buyuk")
      try {
        val input = DataInputStream(ByteArrayInputStream(bytes))
        val result = input.block()
        if (input.available() != 0) throw PairingException("Eslesme mesajinda fazla veri")
        return result
      } catch (e: IOException) {
        throw PairingException("Eslesme mesaji eksik", e)
      } catch (e: IllegalArgumentException) {
        throw PairingException("Gecersiz nokta veya deger", e)
      }
    }

    private fun DataOutputStream.bytes(b: ByteArray) {
      writeShort(b.size)
      write(b)
    }

    private fun DataOutputStream.int(v: BigInteger) = bytes(v.toByteArray())

    /** Sifir bilgi kaniti: Bouncy Castle'da {g^v, r} iki sayilik dizi. */
    private fun DataOutputStream.zkp(z: Array<BigInteger>) {
      writeByte(z.size)
      z.forEach { int(it) }
    }

    private fun DataInputStream.bytes(): ByteArray {
      val n = readUnsignedShort()
      if (n > MAX_FIELD_BYTES) throw PairingException("Alan cok buyuk: $n")
      return ByteArray(n).also { readFully(it) }
    }

    private fun DataInputStream.int(): BigInteger {
      val b = bytes()
      if (b.isEmpty()) throw PairingException("Bos sayi")
      return BigInteger(b)
    }

    private fun DataInputStream.zkp(): Array<BigInteger> {
      val n = readUnsignedByte()
      if (n != ZKP_PARTS) throw PairingException("Kanit $ZKP_PARTS parcali olmali, gelen: $n")
      return Array(n) { int() }
    }

    private const val ZKP_PARTS = 2
    private const val MAX_MESSAGE_BYTES = 8192
    private const val MAX_FIELD_BYTES = 512
  }
}

class PairingException(message: String, cause: Throwable? = null) : Exception(message, cause)
