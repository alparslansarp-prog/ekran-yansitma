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
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * QR eslesmesi, gercek TLS 1.3 baglantisi uzerinde. Telefon TLS'te yalnizca QR'daki parmak izini kabul
 * eder; TV eslesme sirasinda her istemci sertifikasini kabul eder, guven kanittan gelir.
 */
class QrExchangeTest {
  private val tv = load("receiver")
  private val phone = load("sender")
  private val intruder = load("intruder")
  private var now = 0L
  private val gate = QrGate(nowMs = { now })
  private val pool = Executors.newSingleThreadExecutor()
  private val tvId = "3bfa1c2d-0000-4000-8000-0123456789ab"

  @Volatile private var storedOnTv: String? = null

  @AfterTest
  fun tearDown() {
    pool.shutdownNow()
  }

  /** TV'nin su an ekranda gosterdigi QR. */
  private fun shownQr(): QrPayload = QrPayload(tvId, "127.0.0.1", 1, tv.fingerprint, gate.current().key(), "Salon TV")

  /** Telefon [qr]'i okutmus gibi baglanir; TV [server] kimligiyle dinler. */
  private fun attempt(qr: QrPayload, server: Identity = tv): QrExchange.SenderOutcome {
    val serverCtx = Tls.context(server, PinnedTrustManager { true })
    val ss = Tls.configure(serverCtx.serverSocketFactory.createServerSocket(0, 1, InetAddress.getLoopbackAddress()) as SSLServerSocket)
    val tvSide = pool.submit<Boolean> {
      ss.use {
        (it.accept() as SSLSocket).use { s ->
          s.soTimeout = 10_000
          s.startHandshake()
          val sender = Tls.peerFingerprint(s)
          val input = BufferedInputStream(s.inputStream)
          val out = BufferedOutputStream(s.outputStream)
          val request = ControlCodec.read(input) as ControlMessage.PairRequest
          QrExchange.serveReceiver(request, out, gate, sender, server.fingerprint) { storedOnTv = sender }
        }
      }
    }
    try {
      val clientCtx = Tls.context(phone, PinnedTrustManager { it == qr.fingerprint })
      return (clientCtx.socketFactory.createSocket(InetAddress.getLoopbackAddress(), ss.localPort) as SSLSocket).use { c ->
        Tls.configure(c)
        c.soTimeout = 10_000
        c.startHandshake()
        QrExchange.runSender(BufferedInputStream(c.inputStream), BufferedOutputStream(c.outputStream), qr, phone.fingerprint)
      }
    } finally {
      runCatching { tvSide.get(10, TimeUnit.SECONDS) }
    }
  }

  @Test
  fun `gecerli QR ile eslesir ve TV gondericinin TLS parmak izini kaydeder`() {
    assertEquals(QrExchange.SenderOutcome.Paired, attempt(shownQr()))
    assertEquals(phone.fingerprint, storedOnTv)
  }

  @Test
  fun `kullanilmis QR reddedilir ve ekrana yeni QR gelir`() {
    val qr = shownQr()
    val before = gate.current()
    assertEquals(QrExchange.SenderOutcome.Paired, attempt(qr))
    storedOnTv = null
    assertEquals(QrExchange.SenderOutcome.Rejected(ControlMessage.PairReason.QR_INVALID), attempt(qr))
    assertNull(storedOnTv)
    assertNotSame(before, gate.current())
  }

  @Test
  fun `suresi dolmus QR reddedilir, yenisi gecer`() {
    val old = shownQr()
    now += QrGate.LIFETIME_MS
    assertEquals(QrExchange.SenderOutcome.Rejected(ControlMessage.PairReason.QR_INVALID), attempt(old))
    assertNull(storedOnTv)
    assertEquals(QrExchange.SenderOutcome.Paired, attempt(shownQr()))
  }

  @Test
  fun `yanlis anahtar reddedilir ama ekrandaki QR bozulmaz`() {
    val good = shownQr()
    val forged = QrPayload(tvId, "127.0.0.1", 1, tv.fingerprint, ByteArray(32), null)
    assertEquals(QrExchange.SenderOutcome.Rejected(ControlMessage.PairReason.QR_INVALID), attempt(forged))
    assertEquals(QrExchange.SenderOutcome.Paired, attempt(good))
  }

  @Test
  fun `QR'daki parmak izini tasimayan sahte TV'ye baglanilmaz, anahtar gonderilmez`() {
    val qr = shownQr()
    assertFailsWith<SSLHandshakeException> { attempt(qr, server = intruder) }
    assertNull(storedOnTv)
    // Anahtar sahte TV'ye gitmedigi icin gercek TV'de hala gecerli
    assertEquals(QrExchange.SenderOutcome.Paired, attempt(qr))
  }

  @Test
  fun `ekrandaki QR suresi dolmadan 15 sn once yenilenir`() {
    val first = gate.current()
    now += QrGate.LIFETIME_MS - QrGate.RENEW_BEFORE_MS - 1
    assertSame(first, gate.current())
    now += 1
    val second = gate.current()
    assertNotSame(first, second)
    assertFalse(first.key().contentEquals(second.key()))
    assertSame(second, gate.current())
  }

  @Test
  fun `tararken ekrandan kalkan QR kendi suresi dolana kadar gecer`() {
    // Kullanici QR'i 4:50'de okudu; ekran 4:45'te yenilenmisti, eslesme 4:55'te TV'ye ulasti
    val scanned = shownQr()
    now += QrGate.LIFETIME_MS - QrGate.RENEW_BEFORE_MS
    gate.current() // ekran yenilendi
    now += 10_000
    assertEquals(QrExchange.SenderOutcome.Paired, attempt(scanned))
    // Tek kullanimlik: ayni QR ikinci kez gecmez, ekrandaki yeni QR ise hala gecer
    storedOnTv = null
    assertEquals(QrExchange.SenderOutcome.Rejected(ControlMessage.PairReason.QR_INVALID), attempt(scanned))
    assertNull(storedOnTv)
    assertEquals(QrExchange.SenderOutcome.Paired, attempt(shownQr()))
  }

  @Test
  fun `ekrandan kalkan QR 5 dakikasi dolunca reddedilir`() {
    val scanned = shownQr()
    now += QrGate.LIFETIME_MS - QrGate.RENEW_BEFORE_MS
    gate.current()
    now += QrGate.RENEW_BEFORE_MS
    assertEquals(QrExchange.SenderOutcome.Rejected(ControlMessage.PairReason.QR_INVALID), attempt(scanned))
    assertNull(storedOnTv)
  }

  @Test
  fun `kanit gonderici ve alici parmak izine bagli`() {
    val key = ByteArray(32) { 7 }
    val p = QrPairing.proof(key, "a".repeat(64), "b".repeat(64))
    assertEquals(32, p.size)
    assertFalse(p.contentEquals(QrPairing.proof(key, "b".repeat(64), "a".repeat(64))))
    assertTrue(p.contentEquals(QrPairing.proof(key.copyOf(), "a".repeat(64), "b".repeat(64))))
  }

  private fun load(name: String): Identity {
    val password = "testtest".toCharArray()
    val ks = KeyStore.getInstance("PKCS12")
    javaClass.getResourceAsStream("/tls/$name.p12")!!.use { ks.load(it, password) }
    return Identity(ks.getKey("id", password) as PrivateKey, ks.getCertificate("id") as X509Certificate)
  }
}
