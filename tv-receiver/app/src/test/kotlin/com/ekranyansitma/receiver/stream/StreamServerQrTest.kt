package com.ekranyansitma.receiver.stream

import com.ekranyansitma.protocol.ClockSample
import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.Protocol
import com.ekranyansitma.protocol.pairing.QrExchange
import com.ekranyansitma.protocol.pairing.QrGate
import com.ekranyansitma.protocol.pairing.QrPairing
import com.ekranyansitma.protocol.tls.Identity
import com.ekranyansitma.protocol.tls.PinnedTrustManager
import com.ekranyansitma.protocol.tls.Tls
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.net.Socket
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLSocket

/**
 * TV'nin zaten tanidigi cihaz da QR yolunda QR denetimine girer (protokol v1.0.9, 15 Aralik 2026 bulgusu):
 * kullanilmis veya suresi dolmus QR reddedilir, oturum acilmaz, kayit degismez. Gercek TLS ve gercek QrGate ile,
 * SecureReceiver'daki eslesme isleyicisinin aynisi.
 */
class StreamServerQrTest {

  private val receiverId = load("receiver")
  private val senderId = load("sender")
  private val clockMs = AtomicLong(1_000_000)
  private val gate = QrGate(nowMs = { clockMs.get() })

  /** Eslesme kaydi (SecureReceiver'da store.pair) her cagrildiginda. */
  private val pairedRecords = CopyOnWriteArrayList<String>()
  private val controlSessions = CopyOnWriteArrayList<String>()
  private val sockets = mutableListOf<Socket>()
  private var server: StreamServer? = null

  private val listener = object : StreamReceiver.Listener {
    override fun onConnected(peer: String) = Unit
    override fun onFrame(frame: MediaFrame) = Unit
    override fun onDisconnected(reason: String?) = Unit
    override fun onControlConnected(deviceName: String, announce: Boolean) {
      controlSessions += deviceName
    }
    override fun onClockSample(sample: ClockSample) = Unit
  }

  @After
  fun tearDown() {
    sockets.forEach { runCatching { it.close() } }
    server?.stop()
  }

  @Test
  fun `taninan cihazin kullanilmis ve suresi dolmus QR'i reddedilir, oturum acilmaz`() {
    val s = startServer(knownSender = senderId.fingerprint)
    val firstKey = gate.current().key()

    // Gecerli QR: taninan cihaz yeniden eslesir (PIN yoluyla ayni), QR tuketilir
    assertEquals(ControlMessage.PairResult(ok = true), pairWithQr(s, firstKey))
    assertEquals(listOf(senderId.fingerprint), pairedRecords)

    // Ayni QR ikinci kez: kullanilmis
    assertEquals(ControlMessage.PairResult(ok = false, reason = ControlMessage.PairReason.QR_INVALID), pairWithQr(s, firstKey))

    // Hic kullanilmamis ama 5 dk'si dolmus QR
    val secondKey = gate.current().key()
    clockMs.addAndGet(QrGate.LIFETIME_MS + 1)
    assertEquals(ControlMessage.PairResult(ok = false, reason = ControlMessage.PairReason.QR_INVALID), pairWithQr(s, secondKey))

    assertEquals("reddedilen QR kayit yazmamali", 1, pairedRecords.size)
    assertTrue("eslesme baglantisi oturum acmamali", controlSessions.isEmpty())
  }

  private fun startServer(knownSender: String): StreamServer {
    val tls = Tls.context(receiverId, PinnedTrustManager { true })
    val s = StreamServer(
      0,
      listener,
      StreamServer.tls(tls),
      pairing = { request, _, out, fingerprint, _ ->
        QrExchange.serveReceiver(request, out, gate, fingerprint, receiverId.fingerprint) { pairedRecords += fingerprint }
      },
    ) { fingerprint, _ -> fingerprint == knownSender }
    server = s
    s.start()
    val deadline = System.nanoTime() + 2_000_000_000L
    while (s.localPort <= 0) {
      check(System.nanoTime() < deadline) { "sunucu baslamadi" }
      Thread.sleep(10)
    }
    return s
  }

  /** Duzeltilmis gonderici gibi: `hello(pairing=true)`, sonra QR kaniti. Alicinin `pair_result`'unu dondurur. */
  private fun pairWithQr(s: StreamServer, key: ByteArray): ControlMessage? {
    val context = Tls.context(senderId, PinnedTrustManager { it == receiverId.fingerprint })
    val socket = Tls.configure(context.socketFactory.createSocket("127.0.0.1", s.localPort) as SSLSocket)
    sockets += socket
    socket.soTimeout = 5_000
    val input = BufferedInputStream(socket.getInputStream())
    val out = socket.getOutputStream()
    ControlCodec.write(ControlMessage.Hello(Protocol.VERSION, ControlMessage.Role.CONTROL, "test-cihaz", pairing = true), out)
    assertEquals(ControlMessage.HelloAck(Protocol.VERSION, paired = false), ControlCodec.read(input))
    val proof = QrPairing.proof(key, senderId.fingerprint, receiverId.fingerprint)
    ControlCodec.write(ControlMessage.PairRequest(ControlMessage.PairMethod.QR, Base64.getEncoder().encodeToString(proof)), out)
    return ControlCodec.read(input).also { socket.close() }
  }

  private fun load(name: String): Identity {
    val password = "testtest".toCharArray()
    val ks = KeyStore.getInstance("PKCS12")
    javaClass.getResourceAsStream("/tls/$name.p12")!!.use { ks.load(it, password) }
    return Identity(ks.getKey("id", password) as PrivateKey, ks.getCertificate("id") as X509Certificate)
  }
}
