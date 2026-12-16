package com.ekranyansitma.sender.pairing

import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.Protocol
import com.ekranyansitma.protocol.pairing.QrPayload
import com.ekranyansitma.protocol.tls.Identity
import com.ekranyansitma.protocol.tls.PinnedTrustManager
import com.ekranyansitma.protocol.tls.Tls
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.net.InetSocketAddress
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLServerSocket
import kotlin.concurrent.thread

/**
 * QR istemcisi eslesmek icin geldigini soyler (`hello.pairing`, protokol v1.0.9): TV bu telefonu taniyor olsa
 * bile QR'i denetler ve tuketir. Onceden QR yolu bu alani gondermiyordu; tanidik cihaz kullanilmis QR'la da
 * "Eslesti" goruyordu (15 Aralik 2026 ofis testi).
 */
class QrPairingClientTest {

  private val receiverId = load("receiver")
  private val senderId = load("sender")
  private val closeables = mutableListOf<AutoCloseable>()

  @After
  fun tearDown() {
    closeables.forEach { runCatching { it.close() } }
  }

  @Test
  fun `QR istemcisi pairing=true gonderir ve TV'nin QR reddini iletir`() {
    val context = Tls.context(receiverId, PinnedTrustManager { true })
    val ss = Tls.configure(context.serverSocketFactory.createServerSocket() as SSLServerSocket)
    ss.bind(InetSocketAddress("127.0.0.1", 0))
    ss.soTimeout = 5_000
    closeables += ss
    val received = LinkedBlockingQueue<ControlMessage>()
    // TV gibi davranir: eslesme baglantisinda oturum acmaz, QR'i (burada kullanilmis sayip) reddeder
    thread(isDaemon = true) {
      ss.accept().use { s ->
        val input = BufferedInputStream(s.getInputStream())
        received += ControlCodec.read(input)!!
        ControlCodec.write(ControlMessage.HelloAck(Protocol.VERSION, paired = false), s.getOutputStream())
        received += ControlCodec.read(input)!!
        ControlCodec.write(
          ControlMessage.PairResult(ok = false, reason = ControlMessage.PairReason.QR_INVALID),
          s.getOutputStream(),
        )
        ControlCodec.read(input) // gonderici kapatana kadar bekle
      }
    }
    val payload = QrPayload(
      id = "de973a87-2595-49dd-a704-97a0df2ffd29",
      host = "127.0.0.1",
      port = ss.localPort,
      fingerprint = receiverId.fingerprint,
      key = ByteArray(QrPayload.KEY_BYTES) { it.toByte() },
    )

    val result = QrPairingClient({ senderId }, "test-cihaz").pair(payload)

    val hello = received.poll(5, TimeUnit.SECONDS) as ControlMessage.Hello
    assertTrue("QR eslesmesi pairing=true gondermeli", hello.pairing)
    val request = received.poll(5, TimeUnit.SECONDS) as ControlMessage.PairRequest
    assertEquals(ControlMessage.PairMethod.QR, request.method)
    assertEquals(QrPairingController.Result.Rejected(ControlMessage.PairReason.QR_INVALID), result)
  }

  private fun load(name: String): Identity {
    val password = "testtest".toCharArray()
    val ks = KeyStore.getInstance("PKCS12")
    javaClass.getResourceAsStream("/tls/$name.p12")!!.use { ks.load(it, password) }
    return Identity(ks.getKey("id", password) as PrivateKey, ks.getCertificate("id") as X509Certificate)
  }
}
