package com.ekranyansitma.sender.stream

import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.Protocol
import com.ekranyansitma.protocol.tls.Identity
import com.ekranyansitma.protocol.tls.PinnedTrustManager
import com.ekranyansitma.protocol.tls.Tls
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLServerSocket
import kotlin.concurrent.thread

/**
 * Yeniden baglanmada alicinin parmak izi her seferinde dogrulanir (FAZ 4 adim 7): oturum koptuktan
 * sonra ayni adreste baska sertifikali bir sunucu cikarsa gonderici ona hic baglanmaz.
 */
class StreamClientTlsTest {

  private val receiverId = load("receiver")
  private val senderId = load("sender")
  private val intruderId = load("intruder")

  private val states = LinkedBlockingQueue<StreamSender.State>()
  private val listener = object : StreamSender.Listener {
    override fun onStateChanged(state: StreamSender.State) {
      states += state
    }

    override fun onKeyframeNeeded() = Unit
  }
  private val port = ServerSocket(0).use { it.localPort }
  private val clientContext = Tls.context(senderId, PinnedTrustManager { it == receiverId.fingerprint })
  private val client = StreamClient("127.0.0.1", port, "test-cihaz", StreamClient.TlsConnector(clientContext), listener)
  private val closeables = mutableListOf<AutoCloseable>()

  @After
  fun tearDown() {
    client.close()
    closeables.forEach { runCatching { it.close() } }
  }

  private fun server(id: Identity): SSLServerSocket {
    val context = Tls.context(id, PinnedTrustManager { it == senderId.fingerprint })
    val ss = Tls.configure(context.serverSocketFactory.createServerSocket() as SSLServerSocket)
    ss.reuseAddress = true
    ss.bind(InetSocketAddress("127.0.0.1", port))
    ss.soTimeout = 5_000
    closeables += ss
    return ss
  }

  /** Gercek alici gibi oturumu acar (hello_ack, start_ack, medya hello). */
  private fun serveSession(ss: ServerSocket, token: String): List<Socket> {
    val control = ss.accept().also { closeables += it }
    val input = BufferedInputStream(control.getInputStream())
    assertEquals(ControlMessage.Role.CONTROL, (ControlCodec.read(input) as ControlMessage.Hello).role)
    ControlCodec.write(ControlMessage.HelloAck(Protocol.VERSION, paired = true), control.getOutputStream())
    ControlCodec.read(input) // playback_mode
    ControlCodec.read(input) // start
    ControlCodec.write(ControlMessage.StartAck(token), control.getOutputStream())
    val media = ss.accept().also { closeables += it }
    assertEquals(token, (ControlCodec.read(BufferedInputStream(media.getInputStream())) as ControlMessage.Hello).session)
    return listOf(control, media)
  }

  private fun awaitState(timeoutMs: Long, match: (StreamSender.State) -> Boolean): StreamSender.State? {
    val deadline = System.nanoTime() + timeoutMs * 1_000_000
    while (true) {
      val left = deadline - System.nanoTime()
      if (left <= 0) return null
      val s = states.poll(left, TimeUnit.NANOSECONDS) ?: return null
      if (match(s)) return s
    }
  }

  @Test
  fun `yeniden baglanmada baska sertifikali alici reddedilir, gercek alici geri gelince baglanir`() {
    var real = server(receiverId)
    client.start(ControlMessage.Start(1920, 1080, 60, 8_000_000, audio = true))
    serveSession(real, "t1").forEach { it.close() }
    real.close()
    assertTrue(awaitState(5_000) { it == StreamSender.State.Connected } != null)

    // Ayni adreste sahte alici: istemci her denemede TLS el sikismasinda reddetmeli
    val intruder = server(intruderId)
    val attempts = AtomicInteger()
    val acceptor = thread {
      while (!intruder.isClosed) {
        val s = runCatching { intruder.accept() }.getOrNull() ?: break
        attempts.incrementAndGet()
        // El sikismayi tetikle; istemci sertifikayi reddedince okuma hata verir
        runCatching { s.soTimeout = 2_000; s.getInputStream().read() }
        s.close()
      }
    }
    val rejected = awaitState(3_000) { it is StreamSender.State.Failed && it.problem == LinkProblem.WRONG_TV }
    assertTrue("baska sertifika WRONG_TV olarak bildirilmeli", rejected != null)
    assertEquals(null, awaitState(2_000) { it == StreamSender.State.Connected })
    intruder.close()
    acceptor.join(3_000)
    assertTrue("en az iki deneme reddedilmeli: ${attempts.get()}", attempts.get() >= 2)

    real = server(receiverId)
    serveSession(real, "t2")
    assertTrue(awaitState(5_000) { it == StreamSender.State.Connected } != null)
  }

  /** Donmus alici gibi: TCP baglantisi kurulur (cekirdek kuyruga alir) ama kimse kabul etmez, el sikisma baslamaz. */
  private fun frozenServer(): ServerSocket = ServerSocket().apply {
    reuseAddress = true
    bind(InetSocketAddress("127.0.0.1", port))
    closeables += this
  }

  @Test
  fun `ilk baglantida el sikismaya yanit gelmezse suresiz beklenmez, TV yanit vermiyor diye durur`() {
    frozenServer()
    client.start(ControlMessage.Start(1920, 1080, 60, 8_000_000, audio = true))

    val failed = awaitState(8_000) { it is StreamSender.State.Failed } as StreamSender.State.Failed?
    assertTrue("5 sn'lik zaman asimi sonunda hata bildirilmeli", failed != null)
    assertEquals(LinkProblem.TV_NOT_RESPONDING, failed!!.problem)
    assertEquals("kullanici yeniden denemeli: kendiliginden surmez", false, failed.retrying)
    assertEquals(null, awaitState(2_000) { it == StreamSender.State.Connecting })
  }

  @Test
  fun `oturum acildiktan sonra el sikisma zaman asimi yeniden denenir, alici donunce baglanir`() {
    var real = server(receiverId)
    client.start(ControlMessage.Start(1920, 1080, 60, 8_000_000, audio = true))
    serveSession(real, "t1").forEach { it.close() }
    real.close()
    assertTrue(awaitState(5_000) { it == StreamSender.State.Connected } != null)

    val frozen = frozenServer()
    val failed = awaitState(9_000) { it is StreamSender.State.Failed && it.problem == LinkProblem.TV_NOT_RESPONDING }
    assertTrue("zaman asimi TV_NOT_RESPONDING olarak bildirilmeli", failed != null)
    assertEquals(true, (failed as StreamSender.State.Failed).retrying)
    frozen.close()

    real = server(receiverId)
    serveSession(real, "t2")
    assertTrue(awaitState(8_000) { it == StreamSender.State.Connected } != null)
  }

  /**
   * 24 Aralik 2026, tablet -> TV: el sikisma icin konan 5 sn'lik zaman asimi sokette kaldi; medya baglantisinin
   * kapanma izleyicisi (hic veri gelmeyen okuma) 5 sn'de bir zaman asimina ugrayip oturumu kopardi.
   * JVM'in TLS katmani bunu gostermedigi icin sozlesme dogrudan sinanir.
   */
  @Test
  fun `el sikisma zaman asimi baglayicinin dondurdugu sokette kalmaz`() {
    val real = server(receiverId)
    val accepted = thread { runCatching { (real.accept() as javax.net.ssl.SSLSocket).also { closeables += it }.startHandshake() } }
    val socket = StreamClient.TlsConnector(clientContext).connect("127.0.0.1", port, LocalNetwork.Default)
    closeables += socket
    accepted.join(3_000)
    assertEquals("oturum soketinde okuma zaman asimi olmamali", 0, socket.soTimeout)
  }

  private fun load(name: String): Identity {
    val password = "testtest".toCharArray()
    val ks = KeyStore.getInstance("PKCS12")
    javaClass.getResourceAsStream("/tls/$name.p12")!!.use { ks.load(it, password) }
    return Identity(ks.getKey("id", password) as PrivateKey, ks.getCertificate("id") as X509Certificate)
  }
}
