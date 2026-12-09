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
    fun await(match: (StreamSender.State) -> Boolean): StreamSender.State {
      val deadline = System.nanoTime() + 5_000_000_000L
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

    override fun connect(host: String, port: Int) = StreamClient.tcpSocket(host, port)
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
  private fun acceptControl(): Pair<Socket, InputStream> {
    val (s, input) = accept()
    val hello = ControlCodec.read(input) as ControlMessage.Hello
    assertEquals(ControlMessage.Role.CONTROL, hello.role)
    assertEquals(Protocol.VERSION, hello.v)
    assertEquals("test-cihaz", hello.deviceName)
    return s to input
  }

  /** hello_ack, playback_mode, start, start_ack; ardindan medya baglantisi. */
  private fun openSession(token: String = "belirtec"): Triple<Socket, Socket, InputStream> {
    val (control, controlIn) = acceptControl()
    ControlCodec.write(ControlMessage.HelloAck(Protocol.VERSION, paired = true), control.getOutputStream())
    assertEquals(ControlMessage.SetPlaybackMode(ControlMessage.PlaybackMode.FILM), ControlCodec.read(controlIn))
    assertEquals(start, ControlCodec.read(controlIn))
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
    assertEquals("Alıcı bu cihazla eşleşmemiş", failed.reason)
    receiver.soTimeout = 3_000 // yeniden deneme araligi 2 sn
    assertTrue(runCatching { receiver.accept().also { sockets += it } }.exceptionOrNull() is SocketTimeoutException)
  }

  @Test
  fun `surum hatasi anlasilir mesajla kalici hatadir`() {
    client.start(start)
    val (control, _) = acceptControl()
    ControlCodec.write(ControlMessage.Error("version", "Desteklenmeyen protokol surumu"), control.getOutputStream())
    val failed = listener.await { it is StreamSender.State.Failed } as StreamSender.State.Failed
    assertEquals("Alıcı farklı bir protokol sürümü kullanıyor", failed.reason)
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
}
