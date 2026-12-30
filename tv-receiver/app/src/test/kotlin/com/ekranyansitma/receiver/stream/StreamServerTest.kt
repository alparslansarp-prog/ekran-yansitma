package com.ekranyansitma.receiver.stream

import com.ekranyansitma.protocol.ClockSample
import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameCodec
import com.ekranyansitma.protocol.MediaFrameType
import com.ekranyansitma.protocol.Protocol
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.io.InputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Sunucunun protokol akisi (docs/protokol.md bolum 4, 5.2), sahte bir gondericiyle yerel sifresiz
 * soket uzerinden. TLS el sikismasi protocol-spec'teki TlsTest'te ayrica sinanir.
 */
class StreamServerTest {

  private class Events : StreamReceiver.Listener {
    val connected = CountDownLatch(1)
    val frames = CopyOnWriteArrayList<MediaFrame>()
    val frameArrived = CountDownLatch(1)
    val disconnected = CountDownLatch(1)

    /** Baglandi/ayrildi bildirimlerinin BITIS sirasi. */
    val order = CopyOnWriteArrayList<String>()

    /** Gercek alicida ayrilma yavastir (kod cozucu kapatilir); testte bu kadar bekletilir. */
    @Volatile var disconnectDelayMs = 0L

    override fun onConnected(peer: String) {
      order += "baglandi"
      connected.countDown()
    }

    override fun onFrame(frame: MediaFrame) {
      frames += frame
      frameArrived.countDown()
    }

    override fun onDisconnected(reason: String?) {
      if (disconnectDelayMs > 0) Thread.sleep(disconnectDelayMs)
      order += "ayrildi"
      disconnected.countDown()
    }

    val controlConnections = CopyOnWriteArrayList<Pair<String, Boolean>>()

    override fun onControlConnected(deviceName: String, announce: Boolean) {
      controlConnections += deviceName to announce
    }

    override fun onClockSample(sample: ClockSample) = Unit
  }

  private object Plain : StreamServer.ServerSocketProvider {
    override val label = "test"

    override fun create() = ServerSocket()
  }

  private val events = Events()
  private val sockets = mutableListOf<Socket>()
  private var server: StreamServer? = null

  @After
  fun tearDown() {
    sockets.forEach { runCatching { it.close() } }
    server?.stop()
  }

  /** Sunucunun saati; belirtec suresi testlerinde ileri alinir. */
  private val clockMs = java.util.concurrent.atomic.AtomicLong(1_000_000)

  private fun startServer(authorized: Boolean = true, pairing: StreamServer.PairingHandler? = null): StreamServer {
    val s = StreamServer(0, events, Plain, pairing, nowMs = { clockMs.get() }) { _, _ -> authorized }
    server = s
    s.start()
    val deadline = System.nanoTime() + 2_000_000_000L
    while (s.localPort <= 0) {
      check(System.nanoTime() < deadline) { "sunucu baslamadi" }
      Thread.sleep(10)
    }
    return s
  }

  private fun connect(s: StreamServer): Pair<Socket, InputStream> {
    val socket = Socket("127.0.0.1", s.localPort).also { sockets += it }
    socket.soTimeout = 2_000
    return socket to BufferedInputStream(socket.getInputStream())
  }

  private fun hello(role: ControlMessage.Role, session: String? = null, v: Int = Protocol.VERSION) =
    ControlMessage.Hello(v = v, role = role, deviceName = "test", session = session)

  /** Bir sonraki ping/pong disindaki kontrol mesaji (sunucu araya ping'ler sokar). */
  private fun readControl(input: InputStream): ControlMessage? {
    while (true) {
      val m = ControlCodec.read(input) ?: return null
      if (m !is ControlMessage.Ping) return m
    }
  }

  /** Kontrol baglantisini acar, oturumu baslatir; belirteci dondurur. */
  private fun openSession(s: StreamServer, device: String = "test", takeover: Boolean = false): Pair<Socket, String> =
    openSessionWithInput(s, device, takeover).let { (c, _, t) -> c to t }

  /** [openSession] gibi; ayrica kontrol baglantisinin (tamponlu) girdi akisini dondurur. */
  private fun openSessionWithInput(s: StreamServer, device: String, takeover: Boolean): Triple<Socket, InputStream, String> {
    val (control, input) = connect(s)
    ControlCodec.write(
      ControlMessage.Hello(Protocol.VERSION, ControlMessage.Role.CONTROL, device, takeover = takeover),
      control.getOutputStream(),
    )
    assertEquals(ControlMessage.HelloAck(Protocol.VERSION, paired = true), readControl(input))
    ControlCodec.write(ControlMessage.Start(1920, 1080, 60, 8_000_000, audio = true), control.getOutputStream())
    val ack = readControl(input) as ControlMessage.StartAck
    return Triple(control, input, ack.session)
  }

  /** Karsi taraf baglantiyi kapatti mi (okuma akis sonu veriyor mu). */
  private fun closedByServer(input: InputStream): Boolean = try {
    input.read() == -1
  } catch (e: SocketTimeoutException) {
    false
  } catch (e: java.io.IOException) {
    true // baglanti sifirlandi
  }

  @Test
  fun `tam akis - hello_ack, start_ack, belirtecli medya ve kare`() {
    val s = startServer()
    val (_, token) = openSession(s)
    assertEquals(22, token.length)

    val (media, _) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.MEDIA, token), media.getOutputStream())
    MediaFrameCodec.write(MediaFrame(MediaFrameType.VIDEO_CONFIG, 1, byteArrayOf(0, 0, 0, 1)), media.getOutputStream())

    assertTrue(events.connected.await(2, TimeUnit.SECONDS))
    assertTrue(events.frameArrived.await(2, TimeUnit.SECONDS))
    assertEquals(MediaFrameType.VIDEO_CONFIG, events.frames.single().type)
  }

  @Test
  fun `yanlis belirtecli medya reddedilir`() {
    val s = startServer()
    openSession(s)
    val (media, input) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.MEDIA, "yanlis-belirtec-000000"), media.getOutputStream())
    assertTrue(closedByServer(input))
    assertFalse(events.connected.await(200, TimeUnit.MILLISECONDS))
  }

  @Test
  fun `oturum baslamadan medya reddedilir`() {
    val s = startServer()
    val (control, controlIn) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.CONTROL), control.getOutputStream())
    readControl(controlIn) // hello_ack; start gonderilmedi
    val (media, input) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.MEDIA, session = null), media.getOutputStream())
    assertTrue(closedByServer(input))
    assertFalse(events.connected.await(200, TimeUnit.MILLISECONDS))
  }

  @Test
  fun `surum uyusmazsa error mesaji ve kapanis`() {
    val s = startServer()
    val (control, input) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.CONTROL, v = 99), control.getOutputStream())
    val error = ControlCodec.read(input) as ControlMessage.Error
    assertEquals("version", error.code)
    assertNull(ControlCodec.read(input))
  }

  @Test
  fun `yetkisiz gonderici paired=false alir ve kapatilir`() {
    val s = startServer(authorized = false)
    val (control, input) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.CONTROL), control.getOutputStream())
    assertEquals(ControlMessage.HelloAck(Protocol.VERSION, paired = false), ControlCodec.read(input))
    assertNull(ControlCodec.read(input))
  }

  @Test
  fun `eslesmek icin gelen taninan gonderici oturum acamaz`() {
    val (s, input) = connect(startServer(authorized = true))
    ControlCodec.write(hello(ControlMessage.Role.CONTROL).copy(pairing = true), s.getOutputStream())
    assertEquals(ControlMessage.HelloAck(Protocol.VERSION, paired = false), ControlCodec.read(input))
    assertNull(ControlCodec.read(input)) // sifresiz test baglantisinda eslesme de baslamaz: kapatilir
  }

  @Test
  fun `sifresiz baglantida PIN eslesmesi hic baslamaz`() {
    // Sifresiz (debug) baglantida parmak izi yok: eslesme kaydedilecek bir kimlik olmadan PIN istenmemeli
    val called = CountDownLatch(1)
    val s = startServer(authorized = false, pairing = { _, _, _, _, _ -> called.countDown(); true })
    val (control, input) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.CONTROL), control.getOutputStream())
    assertEquals(ControlMessage.HelloAck(Protocol.VERSION, paired = false), ControlCodec.read(input))
    runCatching { ControlCodec.write(ControlMessage.PairRequest(ControlMessage.PairMethod.PIN), control.getOutputStream()) }
    assertTrue(closedByServer(input))
    assertFalse(called.await(200, TimeUnit.MILLISECONDS))
  }

  @Test
  fun `kontrol kapaninca oturum biter ve medya kapatilir`() {
    val s = startServer()
    val (control, token) = openSession(s)
    val (media, mediaIn) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.MEDIA, token), media.getOutputStream())
    assertTrue(events.connected.await(2, TimeUnit.SECONDS))

    control.close()
    assertTrue(closedByServer(mediaIn))
    assertTrue(events.disconnected.await(2, TimeUnit.SECONDS))

    // Eski belirtecle yeni medya baglantisi kabul edilmez
    val (again, againIn) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.MEDIA, token), again.getOutputStream())
    assertTrue(closedByServer(againIn))
  }

  @Test
  fun `yeni kontrol baglantisi eskisini kapatir ve eski belirteci gecersiz kilar`() {
    val s = startServer()
    val (_, oldToken) = openSession(s).let { (c, t) -> c to t }
    val oldControlIn = sockets.first().let { BufferedInputStream(it.getInputStream()) }
    openSession(s)
    // Eski kontrol baglantisi kapanir (bekleyen ping'ler okunduktan sonra akis biter)
    var ended = false
    repeat(50) { if (!ended) ended = runCatching { ControlCodec.read(oldControlIn) == null }.getOrDefault(true) }
    assertTrue(ended)
    val (media, mediaIn) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.MEDIA, oldToken), media.getOutputStream())
    assertTrue(closedByServer(mediaIn))
  }

  @Test
  fun `belirtec tek kullanimliktir`() {
    val s = startServer()
    val (_, token) = openSession(s)
    val (media, _) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.MEDIA, token), media.getOutputStream())
    assertTrue(events.connected.await(2, TimeUnit.SECONDS))

    // Ayni belirtecle ikinci medya baglantisi reddedilir; ilk baglanti acik kalir
    val (again, againIn) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.MEDIA, token), again.getOutputStream())
    assertTrue(closedByServer(againIn))
    assertFalse(events.disconnected.await(200, TimeUnit.MILLISECONDS))
  }

  @Test
  fun `suresi dolmus belirtecle medya reddedilir`() {
    val s = startServer()
    val (_, token) = openSession(s)
    clockMs.addAndGet(StreamServer.MEDIA_TOKEN_TTL_MS + 1)
    val (media, mediaIn) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.MEDIA, token), media.getOutputStream())
    assertTrue(closedByServer(mediaIn))
    assertFalse(events.connected.await(200, TimeUnit.MILLISECONDS))
  }

  @Test
  fun `sure dolmadan kullanilan belirtec kabul edilir`() {
    val s = startServer()
    val (_, token) = openSession(s)
    clockMs.addAndGet(StreamServer.MEDIA_TOKEN_TTL_MS)
    val (media, _) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.MEDIA, token), media.getOutputStream())
    assertTrue(events.connected.await(2, TimeUnit.SECONDS))
  }

  /** Kontrol baglantisinin `replaced` alip almadigini (ping'leri atlayarak) bekler. */
  private fun awaitReplaced(input: InputStream): ControlMessage.Replaced? {
    repeat(50) {
      val m = runCatching { ControlCodec.read(input) }.getOrNull() ?: return null
      if (m is ControlMessage.Replaced) return m
    }
    return null
  }

  @Test
  fun `baska cihaz takeover ile gelince devralir, eski cihaza replaced gider`() {
    val s = startServer()
    val (_, oldIn, _) = openSessionWithInput(s, "Telefon", takeover = true)
    openSession(s, device = "Tablet", takeover = true)
    assertEquals(ControlMessage.Replaced("Tablet"), awaitReplaced(oldIn))
    assertEquals(listOf("Telefon" to true, "Tablet" to true), events.controlConnections.toList())
  }

  /**
   * Cihazda gorulen hata (15 Aralik 2026): devralmada eski oturumun yavas "ayrildi" bildirimi, yeni oturumun
   * "baglandi" bildiriminden sonra bitip onun durumunu siliyordu (TV bekleme ekranina dusuyor, TDLS temizligi atlaniyordu).
   */
  @Test
  fun `devralmada eski oturumun ayrilmasi yeni oturumun baglanmasindan once biter`() {
    val s = startServer()
    val (_, oldToken) = openSession(s, device = "Telefon", takeover = true)
    val (oldMedia, _) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.MEDIA, oldToken), oldMedia.getOutputStream())
    assertTrue(events.connected.await(2, TimeUnit.SECONDS))

    events.disconnectDelayMs = 400
    val (_, newToken) = openSession(s, device = "Tablet", takeover = true)
    val (newMedia, _) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.MEDIA, newToken), newMedia.getOutputStream())

    val deadline = System.nanoTime() + 3_000_000_000L
    while (events.order.size < 3 && System.nanoTime() < deadline) Thread.sleep(10)
    assertEquals(listOf("baglandi", "ayrildi", "baglandi"), events.order.toList())
  }

  @Test
  fun `baska cihaz yansitirken otomatik yeniden deneme reddedilir`() {
    val s = startServer()
    val (active, activeIn, _) = openSessionWithInput(s, "Tablet", takeover = true)
    val (retry, retryIn) = connect(s)
    ControlCodec.write(
      ControlMessage.Hello(Protocol.VERSION, ControlMessage.Role.CONTROL, "Telefon", takeover = false),
      retry.getOutputStream(),
    )
    assertEquals(ControlMessage.HelloAck(Protocol.VERSION, paired = true), readControl(retryIn))
    assertEquals(ControlMessage.Replaced("Tablet"), awaitReplaced(retryIn))
    // Sunucu karsi tarafin kapatmasini bekler, kapatmazsa en gec ~2 sn'de kendisi kapatir
    retry.soTimeout = 4_000
    assertTrue(closedByServer(retryIn))
    // Etkin cihaz etkilenmedi: hala ping aliyor, replaced almadi
    assertTrue(ControlCodec.read(activeIn) is ControlMessage.Ping)
    assertEquals(listOf("Tablet" to true), events.controlConnections.toList())
    active.close()
  }

  @Test
  fun `ayni cihazin yeniden baglanmasi sessizce eskisinin yerini alir`() {
    val s = startServer()
    val (_, oldIn, _) = openSessionWithInput(s, "Telefon", takeover = true)
    openSession(s, device = "Telefon", takeover = false)
    assertNull(awaitReplaced(oldIn))
    assertEquals(listOf("Telefon" to true, "Telefon" to false), events.controlConnections.toList())
  }

  @Test
  fun `etkin cihaz kapaninca otomatik deneme kabul edilir`() {
    val s = startServer()
    val (active, _) = openSession(s, device = "Tablet", takeover = true)
    active.close()
    Thread.sleep(200)
    openSession(s, device = "Telefon", takeover = false) // start_ack geldiyse kabul edildi
  }

  @Test
  fun `ekran koruyucu hello_ack'te bildirilir, degisince acik oturuma gonderilir`() {
    val s = startServer()
    s.setScreensaver(true)
    val (control, input) = connect(s)
    ControlCodec.write(hello(ControlMessage.Role.CONTROL), control.getOutputStream())
    assertEquals(ControlMessage.HelloAck(Protocol.VERSION, paired = true, screensaver = true), readControl(input))
    ControlCodec.write(ControlMessage.Start(1920, 1080, 60, 8_000_000, audio = true), control.getOutputStream())
    assertTrue(readControl(input) is ControlMessage.StartAck)

    s.setScreensaver(false)
    assertEquals(ControlMessage.Screensaver(active = false), readControl(input))
  }
}
