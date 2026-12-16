package com.ekranyansitma.protocol.pairing

import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.tls.Identity
import com.ekranyansitma.protocol.tls.PinnedTrustManager
import com.ekranyansitma.protocol.tls.Tls
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.net.InetAddress
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * PIN eslesmesinin mesajlasmasi, gercek TLS 1.3 baglantisi uzerinde (ayni bilgisayar, iki uc).
 * Eslesme sirasinda iki taraf da her sertifikayi kabul eder; guven J-PAKE onayindan gelir.
 */
class PinExchangeTest {
  private val tv = load("receiver")
  private val phone = load("sender")
  private val intruder = load("intruder")
  private var now = 0L
  private val gate = PinGate(nowMs = { now })
  private val pool = Executors.newSingleThreadExecutor()

  @AfterTest
  fun tearDown() {
    pool.shutdownNow()
  }

  /** Alici tarafinda kaydedilen parmak izi (onPaired); yoksa null. */
  @Volatile private var storedOnTv: String? = null

  private class Attempt(val sender: PinExchange.SenderOutcome, val tvPaired: Boolean, val tvSawSender: String, val phoneSawTv: String)

  /**
   * Telefon [typedPin] ile eslesmeyi dener. [phoneBelievesTv]: telefonun J-PAKE'e kattigi alici parmak izi
   * (null ise TLS'te gordugu; farkli bir deger araya giren bir ucu taklit eder).
   */
  private fun attempt(typedPin: (shownPin: String) -> String, phoneBelievesTv: String? = null): Attempt {
    val serverCtx = Tls.context(tv, PinnedTrustManager { true })
    val ss = Tls.configure(serverCtx.serverSocketFactory.createServerSocket(0, 1, InetAddress.getLoopbackAddress()) as SSLServerSocket)
    val shownRef = AtomicReference("")
    val tvSawRef = AtomicReference("")
    val server = pool.submit<Boolean> {
      ss.use {
        (it.accept() as SSLSocket).use { s ->
          s.soTimeout = 10_000
          s.startHandshake()
          val tvSawSender = Tls.peerFingerprint(s)
          tvSawRef.set(tvSawSender)
          val input = BufferedInputStream(s.inputStream)
          val out = BufferedOutputStream(s.outputStream)
          val request = ControlCodec.read(input) as ControlMessage.PairRequest
          check(request.method == ControlMessage.PairMethod.PIN)
          // Gercek alici gibi: kilitliyse PIN gostermeden reddet (v1.0.10)
          if (PinExchange.refuseIfLocked(gate, out)) return@use false
          if (!gate.tryAcquire()) {
            ControlCodec.write(ControlMessage.PairResult(false, ControlMessage.PairReason.BUSY), out)
            return@use false
          }
          try {
            shownRef.set(gate.currentPin())
            PinExchange.serveReceiver(input, out, gate, tvSawSender, tv.fingerprint) { storedOnTv = tvSawSender }
          } finally {
            gate.release()
          }
        }
      }
    }
    val clientCtx = Tls.context(phone, PinnedTrustManager { true })
    // Telefon soketi sunucunun sonucu beklenmeden kapatilir: JDK'nin TLS 1.3'u sunucu tarafinda
    // kapatirken karsinin close_notify'ini (soTimeout'a kadar) bekliyor.
    val (outcome, seenTv) = (clientCtx.socketFactory.createSocket(InetAddress.getLoopbackAddress(), ss.localPort) as SSLSocket).use { c ->
      Tls.configure(c)
      c.soTimeout = 10_000
      c.startHandshake()
      val seenTv = Tls.peerFingerprint(c)
      val input = BufferedInputStream(c.inputStream)
      val out = BufferedOutputStream(c.outputStream)
      ControlCodec.write(ControlMessage.PairRequest(ControlMessage.PairMethod.PIN), out)
      // Kullanici PIN'i TV ekranindan okur: sunucu PIN'i uretene dek bekle (busy durumunda uretilmez)
      val deadline = System.nanoTime() + 2_000_000_000L
      while (shownRef.get().isEmpty() && !server.isDone && System.nanoTime() < deadline) Thread.sleep(5)
      PinExchange.runSender(input, out, typedPin(shownRef.get().ifEmpty { "000000" }), phone.fingerprint, phoneBelievesTv ?: seenTv) to seenTv
    }
    val tvPaired = server.get(10, TimeUnit.SECONDS)
    return Attempt(outcome, tvPaired, tvSawRef.get(), seenTv)
  }

  @Test
  fun `dogru PIN ile iki taraf eslesir ve dogru parmak izleri kaydedilir`() {
    val a = attempt({ it })
    assertEquals(PinExchange.SenderOutcome.Paired, a.sender)
    assertTrue(a.tvPaired)
    assertEquals(phone.fingerprint, a.tvSawSender)
    assertEquals(phone.fingerprint, storedOnTv)
    assertEquals(tv.fingerprint, a.phoneSawTv)
  }

  @Test
  fun `yanlis PIN reddedilir, kalan hak bildirilir, ucuncu yanlista PIN yenilenir`() {
    val first = gate.currentPin()
    val wrong: (String) -> String = { shown -> if (shown == "123456") "654321" else "123456" }
    assertEquals(PinExchange.SenderOutcome.Rejected(ControlMessage.PairReason.WRONG_PIN, 2), attempt(wrong).sender)
    assertEquals(PinExchange.SenderOutcome.Rejected(ControlMessage.PairReason.WRONG_PIN, 1), attempt(wrong).sender)
    assertEquals(first, gate.currentPin())
    assertEquals(PinExchange.SenderOutcome.Rejected(ControlMessage.PairReason.PIN_RENEWED, null, 30), attempt(wrong).sender)
    assertNull(storedOnTv)
    val renewed = gate.currentPin()
    assertNotEquals(first, renewed)
    // Bekleme suresince PIN yolu kapali: dogru PIN de denenemez, PIN gosterilmez
    assertEquals(PinExchange.SenderOutcome.Rejected(ControlMessage.PairReason.LOCKED, null, 30), attempt({ it }).sender)
    now += 29_000
    assertEquals(PinExchange.SenderOutcome.Rejected(ControlMessage.PairReason.LOCKED, null, 1), attempt({ it }).sender)
    now += 1_000
    // Eski PIN artik gecmez, yenisi gecer
    assertEquals(PinExchange.SenderOutcome.Rejected(ControlMessage.PairReason.WRONG_PIN, 2), attempt({ first }).sender)
    assertEquals(PinExchange.SenderOutcome.Paired, attempt({ it }).sender)
    assertEquals(phone.fingerprint, storedOnTv)
  }

  @Test
  fun `parmak izi uyusmazligi (araya giren uc) dogru PIN ile de reddedilir ve deneme sayilir`() {
    val a = attempt({ it }, phoneBelievesTv = intruder.fingerprint)
    assertEquals(PinExchange.SenderOutcome.Rejected(ControlMessage.PairReason.WRONG_PIN, 2), a.sender)
    assertFalse(a.tvPaired)
    assertNull(storedOnTv)
  }

  @Test
  fun `baska bir eslesme surerken mesgul doner`() {
    assertTrue(gate.tryAcquire())
    val a = attempt({ it })
    assertEquals(PinExchange.SenderOutcome.Rejected(ControlMessage.PairReason.BUSY, null), a.sender)
    assertFalse(a.tvPaired)
    gate.release()
  }

  @Test
  fun `pair_request PIN yolunda proof olmadan kodlanir ve okunur`() {
    val encoded = ControlCodec.encode(ControlMessage.PairRequest(ControlMessage.PairMethod.PIN)).decodeToString()
    assertEquals("""{"t":"pair_request","method":"pin"}""", encoded)
    val result = ControlCodec.decode("""{"t":"pair_result","ok":false,"reason":"wrong_pin","attemptsLeft":1}""".encodeToByteArray())
    assertEquals(ControlMessage.PairResult(false, ControlMessage.PairReason.WRONG_PIN, 1), result)
  }

  private fun load(name: String): Identity {
    val password = "testtest".toCharArray()
    val ks = KeyStore.getInstance("PKCS12")
    javaClass.getResourceAsStream("/tls/$name.p12")!!.use { ks.load(it, password) }
    return Identity(ks.getKey("id", password) as PrivateKey, ks.getCertificate("id") as X509Certificate)
  }
}
