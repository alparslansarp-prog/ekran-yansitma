package com.ekranyansitma.sender.stream

import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameCodec
import com.ekranyansitma.protocol.MediaFrameType
import com.ekranyansitma.protocol.Protocol
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.io.InputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Gonderici istemcisinin protokol akisi (docs/protokol.md bolum 4–7), yerel sifresiz soket
 * uzerinde sahte bir aliciyla.
 */
class StreamClientTest {

  private class States : StreamSender.Listener {
    val states = LinkedBlockingQueue<StreamSender.State>()
    @Volatile var keyframeRequests = 0

    override fun onStateChanged(state: StreamSender.State) {
      states += state
    }

    override fun onKeyframeNeeded() {
      keyframeRequests++
    }

    /** [match]'e uyan ilk durumu bekler; arada gelenleri atlar. */
    fun await(timeoutMs: Long = 5_000, match: (StreamSender.State) -> Boolean): StreamSender.State {
      val deadline = System.nanoTime() + timeoutMs * 1_000_000
      while (true) {
        val left = deadline - System.nanoTime()
        check(left > 0) { "beklenen durum gelmedi" }
        val s = states.poll(left, TimeUnit.NANOSECONDS) ?: continue
        if (match(s)) return s
      }
    }
  }

  private object Plain : StreamClient.Connector {
    override val label = "test"

    override fun connect(host: String, port: Int, network: LocalNetwork) = StreamClient.tcpSocket(host, port, network)
  }

  private val receiver = ServerSocket(0).apply { soTimeout = 5_000 }
  private val listener = States()
  private val client = StreamClient("127.0.0.1", receiver.localPort, "test-cihaz", Plain, listener)
  private val sockets = mutableListOf<Socket>()
  private val start = ControlMessage.Start(1920, 1080, 60, 8_000_000, audio = true)

  @After
  fun tearDown() {
    client.close()
    sockets.forEach { runCatching { it.close() } }
    receiver.close()
  }

  private fun accept(): Pair<Socket, InputStream> {
    val s = receiver.accept().also { sockets += it }
    s.soTimeout = 5_000
    return s to BufferedInputStream(s.getInputStream())
  }

  /** Kontrol baglantisini kabul eder, hello'yu dogrular. */
  /** Son kabul edilen kontrol baglantisinin hello'su. */
  private var lastHello: ControlMessage.Hello? = null

  private fun acceptControl(): Pair<Socket, InputStream> {
    val (s, input) = accept()
    val hello = ControlCodec.read(input) as ControlMessage.Hello
    lastHello = hello
    assertEquals(ControlMessage.Role.CONTROL, hello.role)
    assertEquals(Protocol.VERSION, hello.v)
    assertEquals("test-cihaz", hello.deviceName)
    return s to input
  }

  /** hello_ack, playback_mode, start, start_ack; ardindan medya baglantisi. */
  private fun openSession(token: String = "belirtec", expected: ControlMessage.Start = start): Triple<Socket, Socket, InputStream> {
    val (control, controlIn) = acceptControl()
    ControlCodec.write(ControlMessage.HelloAck(Protocol.VERSION, paired = true), control.getOutputStream())
    assertEquals(ControlMessage.SetPlaybackMode(ControlMessage.PlaybackMode.FILM), ControlCodec.read(controlIn))
    assertEquals(expected, ControlCodec.read(controlIn))
    ControlCodec.write(ControlMessage.StartAck(token), control.getOutputStream())
    val (media, mediaIn) = accept()
    val hello = ControlCodec.read(mediaIn) as ControlMessage.Hello
    assertEquals(ControlMessage.Role.MEDIA, hello.role)
    assertEquals(token, hello.session)
    return Triple(control, media, mediaIn)
  }

  private fun nowUs() = System.nanoTime() / 1_000

  @Test
  fun `tam akis - start bilgisi, belirtecli medya, once yapilandirma sonra anahtar kare`() {
    val config = MediaFrame(MediaFrameType.VIDEO_CONFIG, 0, byteArrayOf(0, 0, 0, 1, 0x67))
    client.send(config) // baglanmadan once gelir; baglaninca ilk gonderilen olmali
    client.start(start)
    val (_, _, mediaIn) = openSession()
    listener.await { it == StreamSender.State.Connected }
    assertEquals(MediaFrameType.VIDEO_CONFIG, MediaFrameCodec.read(mediaIn)!!.type)

    client.send(MediaFrame(MediaFrameType.VIDEO_FRAME, nowUs(), byteArrayOf(1), keyframe = false)) // atlanir
    client.send(MediaFrame(MediaFrameType.VIDEO_FRAME, nowUs(), byteArrayOf(2), keyframe = true))
    val frame = MediaFrameCodec.read(mediaIn)!!
    assertTrue(frame.keyframe)
    assertEquals(2, frame.payload.single().toInt())
    assertTrue(listener.keyframeRequests >= 1)
  }

  @Test
  fun `baglanirken degistirilen mod aliciya yine ulasir`() {
    client.start(start)
    val (control, controlIn) = acceptControl()
    ControlCodec.write(ControlMessage.HelloAck(Protocol.VERSION, paired = true), control.getOutputStream())
    ControlCodec.read(controlIn) // playback_mode (Film)
    ControlCodec.read(controlIn) // start
    // Kullanici tam bu arada modu degistirir: oturum henuz acilmadi
    client.setPlaybackMode(ControlMessage.PlaybackMode.LOW_LATENCY)
    ControlCodec.write(ControlMessage.StartAck("belirtec"), control.getOutputStream())
    assertEquals(ControlMessage.SetPlaybackMode(ControlMessage.PlaybackMode.LOW_LATENCY), ControlCodec.read(controlIn))
  }

  @Test
  fun `start_ack beklenirken gelen ping'e pong doner`() {
    client.start(start)
    val (control, controlIn) = acceptControl()
    ControlCodec.write(ControlMessage.HelloAck(Protocol.VERSION, paired = true), control.getOutputStream())
    ControlCodec.write(ControlMessage.Ping(7, 123), control.getOutputStream())
    ControlCodec.read(controlIn) // playback_mode
    ControlCodec.read(controlIn) // start
    val pong = ControlCodec.read(controlIn) as ControlMessage.Pong
    assertEquals(7, pong.id)
    assertEquals(123, pong.t0)
  }

  @Test
  fun `eslesmemis alici kalici hatadir, yeniden denenmez`() {
    client.start(start)
    val (control, _) = acceptControl()
    ControlCodec.write(ControlMessage.HelloAck(Protocol.VERSION, paired = false), control.getOutputStream())
    val failed = listener.await { it is StreamSender.State.Failed } as StreamSender.State.Failed
    assertEquals("Alıcı bu cihazla eşleşmemiş", failed.detail)
    receiver.soTimeout = 3_000 // yeniden deneme araligi 2 sn
    assertTrue(runCatching { receiver.accept().also { sockets += it } }.exceptionOrNull() is SocketTimeoutException)
  }

  @Test
  fun `surum hatasi anlasilir mesajla kalici hatadir`() {
    client.start(start)
    val (control, _) = acceptControl()
    ControlCodec.write(ControlMessage.Error("version", "Desteklenmeyen protokol surumu"), control.getOutputStream())
    val failed = listener.await { it is StreamSender.State.Failed } as StreamSender.State.Failed
    assertEquals("Alıcı farklı bir protokol sürümü kullanıyor", failed.detail)
  }

  @Test
  fun `alici medyayi kapatirsa oturum biter ve yeniden baglanir`() {
    client.start(start)
    val (control, media, _) = openSession("ilk")
    listener.await { it == StreamSender.State.Connected }
    media.close()
    // Istemci kontrol baglantisini da kapatir
    val controlIn = BufferedInputStream(control.getInputStream())
    var ended = false
    repeat(20) { if (!ended) ended = runCatching { ControlCodec.read(controlIn) == null }.getOrDefault(true) }
    assertTrue(ended)
    listener.await { it is StreamSender.State.Failed }
    // ve bastan yeni bir oturum acar
    openSession("ikinci")
    listener.await { it == StreamSender.State.Connected }
  }

  @Test
  fun `ekran donunce yeni yapilandirma ayni oturumda gider, yeniden baglaninca yeni boyut bildirilir`() {
    client.send(MediaFrame(MediaFrameType.VIDEO_CONFIG, 0, byteArrayOf(1)))
    client.start(start)
    val (control, _, mediaIn) = openSession("ilk")
    listener.await { it == StreamSender.State.Connected }
    assertEquals(1, MediaFrameCodec.read(mediaIn)!!.payload.single().toInt())

    val rotated = start.copy(width = 1080, height = 1920)
    client.updateSession(rotated)
    client.send(MediaFrame(MediaFrameType.VIDEO_CONFIG, 0, byteArrayOf(2)))
    client.send(MediaFrame(MediaFrameType.VIDEO_FRAME, nowUs(), byteArrayOf(3), keyframe = true))
    assertEquals(2, MediaFrameCodec.read(mediaIn)!!.payload.single().toInt())
    assertEquals(3, MediaFrameCodec.read(mediaIn)!!.payload.single().toInt())

    control.close()
    val (_, _, secondMedia) = openSession("ikinci", expected = rotated)
    assertEquals(2, MediaFrameCodec.read(secondMedia)!!.payload.single().toInt())
  }

  @Test
  fun `kapatinca aliciya stop gider`() {
    client.start(start)
    val (control, _, _) = openSession()
    listener.await { it == StreamSender.State.Connected }
    client.close()
    val controlIn = BufferedInputStream(control.getInputStream())
    var stop: ControlMessage? = null
    while (stop == null) {
      val m = ControlCodec.read(controlIn) ?: break
      if (m is ControlMessage.Stop) stop = m
    }
    assertTrue(stop is ControlMessage.Stop)
  }

  @Test
  fun `tam baglanirken kapatilirsa oturum acilmaz`() {
    val connecting = java.util.concurrent.CountDownLatch(1)
    val release = java.util.concurrent.CountDownLatch(1)
    // TLS el sikismasi surerken "Durdur": soket hazir oldugunda istemci coktan kapatilmis olur
    val slow = object : StreamClient.Connector {
      override val label = "yavas"

      override fun connect(host: String, port: Int, network: LocalNetwork): Socket {
        val s = StreamClient.tcpSocket(host, port, network)
        connecting.countDown()
        while (true) {
          try {
            release.await()
            return s
          } catch (e: InterruptedException) {
            // gercek TLS el sikismasi da kesilmeyi gormez
          }
        }
      }
    }
    val states = States()
    val c = StreamClient("127.0.0.1", receiver.localPort, "test-cihaz", slow, states)
    c.start(start)
    assertTrue(connecting.await(5, TimeUnit.SECONDS))
    c.close()
    release.countDown()
    val (s, input) = accept()
    assertEquals("kapatildiktan sonra hicbir sey gonderilmemeli", -1, input.read())
    s.close()
    receiver.soTimeout = 2_500
    assertTrue("yeniden baglanmamali", runCatching { receiver.accept() }.exceptionOrNull() is SocketTimeoutException)
    assertEquals(listOf<StreamSender.State>(StreamSender.State.Connecting), states.states.toList())
  }

  @Test
  fun `eslesme silinmisse hata kalicidir`() {
    client.start(start)
    val (control, _) = acceptControl()
    ControlCodec.write(ControlMessage.HelloAck(Protocol.VERSION, paired = false), control.getOutputStream())
    val failed = listener.await { it is StreamSender.State.Failed } as StreamSender.State.Failed
    assertEquals(LinkProblem.NOT_PAIRED, failed.problem)
    assertEquals(false, failed.retrying)
  }

  @Test
  fun `uygulama kapali, oturum koptu ve yeniden deneme ayirt edilir`() {
    client.start(start)
    val (control, media, _) = openSession("ilk")
    listener.await { it == StreamSender.State.Connected }
    receiver.close() // TV uygulamasi kapandi: artik kimse dinlemiyor
    media.close()
    control.close()
    assertEquals(LinkProblem.LOST, (listener.await { it is StreamSender.State.Failed } as StreamSender.State.Failed).problem)
    assertEquals(LinkProblem.TV_APP_CLOSED, (listener.await { it is StreamSender.State.Failed } as StreamSender.State.Failed).problem)
  }

  @Test
  fun `alici sessiz kalirsa kopma algilanir ve yeniden baglanir`() {
    client.start(start)
    openSession("ilk")
    listener.await { it == StreamSender.State.Connected }
    // Alici ping gondermeyi birakti (TV kapandi, ag sessizce gitti): soket acik ama hic mesaj yok
    val failedAt = System.nanoTime()
    val failed = listener.await(timeoutMs = 8_000) { it is StreamSender.State.Failed } as StreamSender.State.Failed
    val waitedMs = (System.nanoTime() - failedAt) / 1_000_000
    assertTrue("4 sn civarinda algilanmali, $waitedMs ms surdu", waitedMs in 3_000..6_000)
    assertTrue(failed.detail.orEmpty(), failed.detail.orEmpty().contains("yanıt yok"))
    openSession("ikinci")
    listener.await { it == StreamSender.State.Connected }
  }

  /** Yerel agi olmayan, sonra gelen sahte ag: bind ag yokken hata verir, awaitChange cagrilarini sayar. */
  private class FakeNetwork : LocalNetwork {
    @Volatile var up = false
    val waits = java.util.concurrent.atomic.AtomicInteger()
    val binds = java.util.concurrent.atomic.AtomicInteger()

    override fun bind(socket: Socket) {
      binds.incrementAndGet()
      if (!up) throw NoLocalNetworkException()
    }

    override fun awaitChange(timeoutMs: Long) {
      waits.incrementAndGet()
      Thread.sleep(minOf(timeoutMs, 50))
    }

    override fun close() = Unit
  }

  @Test
  fun `yerel ag yokken baglanti kurulmaz, ag gelince baglanir`() {
    val net = FakeNetwork()
    val states = States()
    val c = StreamClient("127.0.0.1", receiver.localPort, "test-cihaz", Plain, states, net)
    try {
      c.start(start)
      val failed = states.await { it is StreamSender.State.Failed } as StreamSender.State.Failed
      assertEquals(LinkProblem.NO_WIFI, failed.problem)
      // Ag yokken aliciya hic baglanti gelmez
      receiver.soTimeout = 300
      assertTrue(runCatching { receiver.accept() }.exceptionOrNull() is SocketTimeoutException)
      assertTrue(net.waits.get() >= 1)
      receiver.soTimeout = 5_000
      net.up = true
      val (control, _) = acceptControl()
      sockets += control
    } finally {
      c.close()
    }
  }

  @Test
  fun `ilk baglanti devralir, kopma sonrasi otomatik deneme devralmaz`() {
    client.start(start)
    val (control, media, _) = openSession("ilk")
    assertEquals(true, lastHello?.takeover)
    listener.await { it == StreamSender.State.Connected }
    media.close()
    control.close()
    listener.await { it is StreamSender.State.Failed }
    openSession("ikinci")
    assertEquals(false, lastHello?.takeover)
  }

  @Test
  fun `oturumdayken replaced gelirse yeniden baglanmaz`() {
    client.start(start)
    val (control, _, _) = openSession("ilk")
    listener.await { it == StreamSender.State.Connected }
    ControlCodec.write(ControlMessage.Replaced("Tablet"), control.getOutputStream())
    assertEquals(StreamSender.State.Replaced("Tablet"), listener.await { it is StreamSender.State.Replaced })
    receiver.soTimeout = 2_500
    assertTrue("yeniden baglanmamali", runCatching { receiver.accept() }.exceptionOrNull() is SocketTimeoutException)
  }

  @Test
  fun `alici baskasiyla mesgulse replaced alinir ve yeniden denenmez`() {
    client.start(start)
    val (control, controlIn) = acceptControl()
    ControlCodec.write(ControlMessage.HelloAck(Protocol.VERSION, paired = true), control.getOutputStream())
    ControlCodec.read(controlIn) // playback_mode
    ControlCodec.read(controlIn) // start
    ControlCodec.write(ControlMessage.Replaced("Galaxy A37"), control.getOutputStream())
    assertEquals(StreamSender.State.Replaced("Galaxy A37"), listener.await { it is StreamSender.State.Replaced })
    receiver.soTimeout = 2_500
    assertTrue("yeniden baglanmamali", runCatching { receiver.accept() }.exceptionOrNull() is SocketTimeoutException)
  }
}
