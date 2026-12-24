package com.ekranyansitma.sender.stream

import android.util.Log
import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameCodec
import com.ekranyansitma.protocol.MediaFrameType
import com.ekranyansitma.protocol.Protocol
import com.ekranyansitma.protocol.ProtocolException
import com.ekranyansitma.protocol.tls.Tls
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import kotlin.concurrent.thread

/**
 * Gonderici istemcisi (docs/protokol.md bolum 4–7). Baglanti turunu [connector] belirler:
 * release'te yalnizca TLS 1.3 ([TlsConnector]); sifresiz baglayici yalnizca debug derlemesinde vardir.
 *
 * Oturum akisi:
 * 1. kontrol: `hello` -> `hello_ack(paired)`; `paired=false` veya surum hatasi kalici hatadir (yeniden denenmez)
 * 2. kontrol: `playback_mode`, `start` -> `start_ack(session)`
 * 3. medya: `hello(session)` ardindan cerceveler (bolum 6)
 * Herhangi bir baglanti koparsa ikisi de kapatilir ve bastan denenir: en gec [RETRY_DELAY_MS] sonra, yerel ag
 * (Wi-Fi) yeniden gelirse hemen ([LocalNetwork]). Her denemede TLS el sikismasi yeniden yapilir, alicinin
 * parmak izi yeniden dogrulanir ve yeni (tek kullanimlik, sureli) oturum belirteci alinir. Alici her
 * saniye `ping` gonderdiginden kontrol baglantisi [CONTROL_IDLE_TIMEOUT_MS] sessiz kalirsa kopmus sayilir.
 *
 * Gecikme birikmesine karsi (docs/test-sonuclari/2026-12-09-faz3-gecikme-tablet-wifi.md): TCP gonderme
 * tamponu [SEND_BUFFER_BYTES] ile kucuk tutulur, [MAX_FRAME_AGE_US]'den eski kareler atilir ve anahtar
 * kare istenir: gecikmenin birikmesindense kisa bir donma tercih edilir.
 *
 * Ses onceligi (docs/test-sonuclari/2026-12-10-ses-oncelik-bit-hizi.md): ses, bekleyen goruntunun onune
 * gecer ([PriorityMediaQueue]); cekirdek tamponu kucuk oldugu icin ses ag takilmasinda goruntunun
 * arkasinda degil uygulama kuyrugunun basinda bekler. Ag sikisinca [BitrateGovernor] goruntu bit hizini
 * dusurur ([StreamSender.Listener.onVideoBitrateScale]).
 */
class StreamClient(
  private val host: String,
  private val port: Int,
  private val deviceName: String,
  private val connector: Connector,
  private val listener: StreamSender.Listener,
  private val network: LocalNetwork = LocalNetwork.Default,
) : StreamSender {

  /** Bagli (TLS'te el sikismasi bitmis) soket uretir; soket [network]'e bagli acilir. */
  interface Connector {
    val label: String

    fun connect(host: String, port: Int, network: LocalNetwork): Socket
  }

  /** Yeniden denenmeyecek hata: eslesme yok veya protokol surumu uyusmuyor. */
  private class FatalException(val problem: LinkProblem, message: String) : Exception(message)

  /** Yansitmayi baska cihaz devraldi; yeniden denenmez (bolum 4, v1.0.7). */
  private class ReplacedException(val by: String) : Exception("Yansıtmayı $by devraldı")

  private val queue = PriorityMediaQueue(videoCapacity = QUEUE_CAPACITY)
  private val worker = thread(start = false, name = "StreamClient-${connector.label}") { retryLoop() }
  private val controlWriteLock = Any()

  @Volatile private var startMessage: ControlMessage.Start? = null
  /** Kodlayicinin son SPS/PPS'i; her yeni medya baglantisinin basinda gonderilir. */
  @Volatile private var lastConfig: MediaFrame? = null
  /** Ses kodlayicisinin yapilandirmasi (Opus basligi). */
  @Volatile private var lastAudioConfig: MediaFrame? = null
  @Volatile private var connected = false
  @Volatile private var awaitingKeyframe = true
  @Volatile private var closed = false
  @Volatile private var controlSocket: Socket? = null
  @Volatile private var mediaSocket: Socket? = null
  @Volatile private var controlOut: OutputStream? = null
  @Volatile private var mediaError: String? = null
  /** Bu denemede TV'ye (TLS dahil) ulasildi mi; hatanin turunu ayirir. Yalnizca [worker] kullanir. */
  private var reached = false
  @Volatile private var playbackMode = ControlMessage.PlaybackMode.FILM
  /**
   * Kullanicinin baslattigi baglanti: ilk oturum acilana dek `hello(takeover=true)` gonderilir ve alicida
   * baska cihaz yansitiyorsa devralinir. Bir oturum acildiktan sonraki otomatik yeniden denemeler `false`
   * gonderir; boylece baska bir cihazi asla kendiliginden dusurmez.
   */
  @Volatile private var takeover = true

  override fun start(session: ControlMessage.Start) {
    startMessage = session
    worker.start()
  }

  override fun updateSession(session: ControlMessage.Start) {
    startMessage = session
  }

  override fun setPlaybackMode(mode: ControlMessage.PlaybackMode) {
    playbackMode = mode
    val out = controlOut ?: return
    // Cagri arayuz is parcacigindan gelebilir; ag islemi orada yapilamaz
    thread(name = "StreamClient-mode") {
      runCatching { writeControl(out, ControlMessage.SetPlaybackMode(mode)) }
        .onFailure { Log.w(TAG, "Mod gonderilemedi: ${it.message}") }
    }
  }

  override fun send(frame: MediaFrame) {
    when (frame.type) {
      MediaFrameType.VIDEO_CONFIG -> {
        lastConfig = frame
        if (connected) enqueue(frame)
      }
      MediaFrameType.VIDEO_FRAME -> {
        if (!connected) return
        if (awaitingKeyframe) {
          if (!frame.keyframe) return
          awaitingKeyframe = false
        }
        enqueue(frame)
      }
      MediaFrameType.AUDIO_CONFIG -> {
        lastAudioConfig = frame
        if (connected) enqueue(frame)
      }
      // Ses anahtar kare beklemez: her Opus karesi tek basina cozulebilir
      MediaFrameType.AUDIO_FRAME -> if (connected) enqueue(frame)
    }
  }

  override fun close() {
    closed = true
    val sockets = listOfNotNull(mediaSocket, controlSocket)
    val out = controlOut
    // TLS soketini kapatmak karsiya close_notify yazar (ag islemi); ana is parcaciginda yapilamaz
    thread(name = "StreamClient-close") {
      out?.let { runCatching { writeControl(it, ControlMessage.Stop("kullanici durdurdu")) } }
      sockets.forEach { runCatching { it.close() } }
    }
    worker.interrupt()
    network.close()
  }

  private fun enqueue(frame: MediaFrame) {
    when (queue.offer(frame)) {
      PriorityMediaQueue.Offer.ACCEPTED -> Unit
      PriorityMediaQueue.Offer.VIDEO_OVERFLOW -> {
        Log.w(TAG, "Goruntu kuyrugu dolu: kareler atildi, anahtar kare isteniyor")
        awaitingKeyframe = true
        listener.onKeyframeNeeded()
      }
      PriorityMediaQueue.Offer.AUDIO_OVERFLOW -> Log.w(TAG, "Ses kuyrugu dolu: en eski ses parcasi atildi")
    }
  }

  private fun retryLoop() {
    while (!closed) {
      listener.onStateChanged(StreamSender.State.Connecting)
      try {
        runSession()
        notifyFailed(mediaError ?: "Alıcı bağlantıyı kapattı", LinkProblem.LOST)
      } catch (e: ReplacedException) {
        Log.i(TAG, "Yansitmayi baska cihaz devraldi; yeniden denenmeyecek")
        if (!closed) listener.onStateChanged(StreamSender.State.Replaced(e.by))
        return
      } catch (e: FatalException) {
        Log.w(TAG, "Kalici hata: ${e.message}")
        notifyFailed(e.message, e.problem, retrying = false)
        return
      } catch (e: HandshakeTimeoutException) {
        if (closed) return
        Log.w(TAG, "TV el sikismaya ${HANDSHAKE_TIMEOUT_MS} ms icinde yanit vermedi (ilk baglanti=$takeover)")
        // Kullanicinin baslattigi baglanti: suresiz beklemek yerine durulur, ne yapacagi soylenir.
        // Oturum bir kez acildiysa (Wi-Fi donusu vb.) kendiliginden yeniden baglanma surer.
        if (takeover) {
          notifyFailed(e.message, LinkProblem.TV_NOT_RESPONDING, retrying = false)
          return
        }
        notifyFailed(e.message, LinkProblem.TV_NOT_RESPONDING)
      } catch (e: IOException) {
        if (!closed) {
          Log.w(TAG, "Baglanti hatasi: ${e.message}")
          notifyFailed(mediaError ?: e.message, if (reached) LinkProblem.LOST else LinkProblem.ofConnectError(e))
        }
      } catch (e: ProtocolException) {
        if (!closed) {
          Log.w(TAG, "Protokol hatasi: ${e.message}")
          notifyFailed(e.message, LinkProblem.OTHER)
        }
      } catch (e: InterruptedException) {
        return
      }
      if (closed) return
      try {
        network.awaitChange(RETRY_DELAY_MS)
      } catch (e: InterruptedException) {
        return
      }
    }
  }

  private fun notifyFailed(detail: String?, problem: LinkProblem, retrying: Boolean = true) {
    if (!closed) listener.onStateChanged(StreamSender.State.Failed(problem, detail, retrying))
  }

  /** Bir oturum: kontrol ve medya baglantilari acik kaldikca doner. */
  private fun runSession() {
    mediaError = null
    reached = false
    val control = connector.connect(host, port, network)
    reached = true
    controlSocket = control
    var mediaThread: Thread? = null
    try {
      // close() tam baglanirken geldiyse soketi gormemistir: "Durdur"dan sonra oturum acilmamali
      if (closed) return
      control.soTimeout = HANDSHAKE_TIMEOUT_MS
      val input = BufferedInputStream(control.getInputStream())
      val out = BufferedOutputStream(control.getOutputStream())
      writeControl(out, hello(ControlMessage.Role.CONTROL).copy(takeover = takeover))
      when (val reply = ControlCodec.read(input)) {
        is ControlMessage.HelloAck -> {
          if (reply.v != Protocol.VERSION) throw FatalException(LinkProblem.VERSION, "Alıcı farklı bir protokol sürümü kullanıyor (${reply.v})")
          if (!reply.paired) throw FatalException(LinkProblem.NOT_PAIRED, "Alıcı bu cihazla eşleşmemiş")
          if (!closed) listener.onScreensaver(reply.screensaver)
        }
        is ControlMessage.Replaced -> throw ReplacedException(reply.by)
        is ControlMessage.Error -> throw if (reply.code == "version") {
          FatalException(LinkProblem.VERSION, "Alıcı farklı bir protokol sürümü kullanıyor")
        } else {
          FatalException(LinkProblem.OTHER, "Alıcı hatası: ${reply.message}")
        }
        null -> throw IOException("Alıcı bağlantıyı kapattı")
        else -> throw ProtocolException("hello_ack beklenirken: $reply")
      }
      val sentMode = playbackMode
      writeControl(out, ControlMessage.SetPlaybackMode(sentMode))
      writeControl(out, checkNotNull(startMessage))
      val token = awaitStartAck(input, out)
      takeover = false
      control.soTimeout = CONTROL_IDLE_TIMEOUT_MS
      controlOut = out
      // Baglanirken degistirilen mod: o sirada controlOut yoktu, setPlaybackMode gonderemedi
      playbackMode.let { if (it != sentMode) writeControl(out, ControlMessage.SetPlaybackMode(it)) }
      Log.i(TAG, "Oturum acildi (${connector.label}): $host:$port, mod=$playbackMode")
      mediaThread = thread(name = "StreamClient-media") { mediaSession(token, control) }
      controlLoop(input, out)
    } finally {
      controlOut = null
      controlSocket = null
      connected = false
      runCatching { control.close() }
      mediaSocket?.let { runCatching { it.close() } }
      mediaThread?.join(JOIN_TIMEOUT_MS)
    }
  }

  /** `start_ack` gelene dek bekler; arada gelen ping'lere yanit verir. */
  private fun awaitStartAck(input: InputStream, out: OutputStream): String {
    while (true) {
      val message = ControlCodec.read(input) ?: throw IOException("Alıcı bağlantıyı kapattı")
      val receivedUs = nowUs()
      when (message) {
        is ControlMessage.StartAck -> return message.session
        is ControlMessage.Replaced -> throw ReplacedException(message.by)
        is ControlMessage.Ping -> pong(message, receivedUs, out)
        is ControlMessage.Screensaver -> listener.onScreensaver(message.active)
        is ControlMessage.Error -> throw FatalException(LinkProblem.OTHER, "Alıcı oturumu reddetti: ${message.message}")
        else -> Log.w(TAG, "start_ack beklenirken: $message")
      }
    }
  }

  /**
   * Alicinin ping'lerine hemen pong ile yanit verir (bolum 7). Zaman damgalari System.nanoTime()
   * tabanli (CLOCK_MONOTONIC): kodlayicinin pts'si de ayni saatte.
   */
  private fun controlLoop(input: InputStream, out: OutputStream) {
    while (!closed) {
      val message = try {
        ControlCodec.read(input) ?: return
      } catch (e: SocketTimeoutException) {
        throw IOException("Alıcıdan ${CONTROL_IDLE_TIMEOUT_MS / 1000} sn yanıt yok")
      }
      val receivedUs = nowUs()
      when (message) {
        is ControlMessage.Ping -> pong(message, receivedUs, out)
        is ControlMessage.Screensaver -> listener.onScreensaver(message.active)
        is ControlMessage.KeyframeRequest -> {
          Log.i(TAG, "Alici anahtar kare istedi")
          listener.onKeyframeNeeded()
        }
        is ControlMessage.Stop -> {
          Log.i(TAG, "Alici oturumu kapatti: ${message.reason ?: "-"}")
          return
        }
        is ControlMessage.Replaced -> throw ReplacedException(message.by)
        else -> Log.w(TAG, "Beklenmeyen kontrol mesaji: $message")
      }
    }
  }

  private fun mediaSession(token: String, control: Socket) {
    try {
      val s = connector.connect(host, port, network)
      mediaSocket = s
      s.use {
        if (closed || control.isClosed) return
        val out = BufferedOutputStream(s.getOutputStream(), WRITE_BUFFER_BYTES)
        ControlCodec.write(hello(ControlMessage.Role.MEDIA, token), out)
        queue.clear()
        lastConfig?.let { MediaFrameCodec.write(it, out) }
        lastAudioConfig?.let { MediaFrameCodec.write(it, out) }
        out.flush()
        awaitingKeyframe = true
        connected = true
        Log.i(TAG, "Medya baglandi: $host:$port")
        listener.onStateChanged(StreamSender.State.Connected)
        listener.onKeyframeNeeded()
        watchForClose(s)
        val stats = SendStats()
        val governor = BitrateGovernor()
        applyBitrate(governor.scale, "oturum basi")
        var reportAtUs = nowUs() + STATS_INTERVAL_US
        while (!closed && !s.isClosed) {
          val now = nowUs()
          if (now >= reportAtUs) {
            Log.i(STATS_TAG, stats.takeReport(now - reportAtUs + STATS_INTERVAL_US) + " | bit hizi carpani=${"%.2f".format(governor.scale)}")
            reportAtUs = now + STATS_INTERVAL_US
          }
          governor.tick(now)?.let { applyBitrate(it, "ag duzeldi") }
          val frame = queue.poll(POLL_TIMEOUT_MS) ?: continue
          val ageUs = nowUs() - frame.ptsUs
          if (frame.type == MediaFrameType.VIDEO_FRAME && ageUs > MAX_FRAME_AGE_US) {
            stats.onStaleVideoDrop(1 + queue.videoSize())
            dropStale(ageUs)
            governor.onStaleDrop(nowUs())?.let { applyBitrate(it, "bayat kare") }
            continue
          }
          // Bayat ses de atilir (gecikme birikmesin); anahtar kare gerekmez, sadece o 20 ms kaybolur
          if (frame.type == MediaFrameType.AUDIO_FRAME && ageUs > MAX_FRAME_AGE_US) {
            stats.onAudioDropped()
            continue
          }
          val writeStart = nowUs()
          MediaFrameCodec.write(frame, out)
          val writeUs = nowUs() - writeStart
          when (frame.type) {
            MediaFrameType.VIDEO_FRAME -> {
              stats.onVideo(frame.payload.size, frame.keyframe, ageUs, writeUs)
              governor.onVideoWrite(nowUs(), ageUs, writeUs)?.let {
                applyBitrate(it, "sikisma (yazma ${writeUs / 1000} ms, yas ${ageUs / 1000} ms)")
              }
            }
            MediaFrameType.AUDIO_FRAME -> stats.onAudio(ageUs, writeUs)
            else -> Unit
          }
        }
      }
    } catch (e: IOException) {
      if (!closed && !control.isClosed) {
        mediaError = "Medya bağlantısı koptu: ${e.message}"
        Log.w(TAG, mediaError!!)
      }
    } catch (e: InterruptedException) {
      // oturum kapaniyor
    } finally {
      connected = false
      mediaSocket = null
      // Medya koptuysa oturum da biter (alici kontrol kapaninca medyayi kapatir; tersi de gecerli).
      // Kullanici kapattiysa kontrolu burada KAPATMA: close() once `stop` yazar, sonra kendisi kapatir;
      // burada kapatmak `stop`'un aliciya hic gitmemesine yol acan bir yarisa neden oluyordu.
      if (!closed) runCatching { control.close() }
    }
  }

  /**
   * Alici medya baglantisina hic yazmaz; okuma yonunde akis sonu gelirse baglantiyi kapatmistir.
   * Ekran duragan ve ses kapaliyken yazilacak kare olmadigindan kopma ancak boyle fark edilir.
   */
  private fun watchForClose(s: Socket) = thread(name = "StreamClient-media-watch", isDaemon = true) {
    try {
      while (s.getInputStream().read() != -1) Unit
      if (!closed && !s.isClosed) mediaError = "Alıcı medya bağlantısını kapattı"
    } catch (e: IOException) {
      // soket zaten kapandi
    }
    runCatching { s.close() }
  }

  private fun pong(ping: ControlMessage.Ping, receivedUs: Long, out: OutputStream) =
    writeControl(out, ControlMessage.Pong(ping.id, ping.t0, receivedUs, nowUs()))

  private fun writeControl(out: OutputStream, message: ControlMessage) {
    synchronized(controlWriteLock) { ControlCodec.write(message, out) }
  }

  private fun hello(role: ControlMessage.Role, session: String? = null) =
    ControlMessage.Hello(v = Protocol.VERSION, role = role, deviceName = deviceName, session = session)

  private fun nowUs() = System.nanoTime() / 1_000

  private fun applyBitrate(scale: Float, reason: String) {
    Log.i(GOVERNOR_TAG, "Goruntu bit hizi carpani ${"%.2f".format(scale)} ($reason)")
    listener.onVideoBitrateScale(scale)
  }

  /** Kuyruktaki goruntu kareleri de en az bu kadar eski; hepsi atilir (ses korunur), anahtar kare beklenir. */
  private fun dropStale(ageUs: Long) {
    val dropped = 1 + queue.clearVideo()
    awaitingKeyframe = true
    listener.onKeyframeNeeded()
    Log.w(TAG, "Bayat kare: ${ageUs / 1_000} ms gecikmis, $dropped kare atildi, anahtar kare isteniyor")
  }

  /** TLS 1.3 baglayici; karsi tarafin parmak izi [context]'in guven yoneticisiyle dogrulanir. */
  class TlsConnector(private val context: SSLContext) : Connector {
    override val label = "TLS"

    override fun connect(host: String, port: Int, network: LocalNetwork): Socket {
      val plain = tcpSocket(host, port, network)
      try {
        // Zaman asimi olmadan, baglantiyi kabul etmeyen (donmus) alicida el sikisma suresiz bekler
        plain.soTimeout = HANDSHAKE_TIMEOUT_MS
        val secure = Tls.configure(context.socketFactory.createSocket(plain, host, port, true) as SSLSocket)
        val started = System.nanoTime()
        try {
          secure.startHandshake()
        } catch (e: SocketTimeoutException) {
          throw HandshakeTimeoutException()
        }
        // Zaman asimi yalniz el sikisma icindi: medya baglantisinda gondericiye veri gelmez, sure dolunca kopardi
        secure.soTimeout = 0
        Log.i(TAG, "TLS: ${secure.session.protocol} ${secure.session.cipherSuite} el sikisma " +
          "${(System.nanoTime() - started) / 1_000_000} ms, alici ${Tls.shortFingerprint(Tls.peerFingerprint(secure))}")
        return secure
      } catch (e: Exception) {
        runCatching { plain.close() }
        throw e
      }
    }
  }

  companion object {
    private const val TAG = "StreamClient"
    /** Gonderim ozeti etiketi: `adb logcat -s SendStats` */
    private const val STATS_TAG = "SendStats"
    private const val STATS_INTERVAL_US = 5_000_000L
    /** Bit hizi kararlari: `adb logcat -s BitrateGovernor` */
    private const val GOVERNOR_TAG = "BitrateGovernor"
    /** Alicidaki SecureReceiver.PORT ile ayni olmali. */
    const val TLS_PORT = 47801
    /** 60 fps goruntu + 50 kare/sn ses ile ~0,5 sn; daha fazlasi biriktiyse ag yetismiyor demektir. */
    private const val QUEUE_CAPACITY = 60
    private const val CONNECT_TIMEOUT_MS = 3_000
    private const val HANDSHAKE_TIMEOUT_MS = 5_000
    private const val POLL_TIMEOUT_MS = 200L
    private const val RETRY_DELAY_MS = 1_000L
    /** Alici her saniye ping gonderir (protokol bolum 7); bu kadar sessizlik kopma demektir. */
    private const val CONTROL_IDLE_TIMEOUT_MS = 4_000
    private const val JOIN_TIMEOUT_MS = 2_000L
    private const val WRITE_BUFFER_BYTES = 64 * 1024
    /**
     * Linux bu degeri ikiye katlar (~64 KB = 8 Mbit/sn'de ~64 ms). Eskiden 128 KB'ti (~256 KB): ag takilmasinda
     * ~250 ms'lik goruntu cekirdekte birikiyor, ses onun arkasinda kaliyor ve gonderici sikismayi hic
     * gormuyordu (docs/test-sonuclari/2026-12-10-ses-oncelik-bit-hizi.md). Yerel agda RTT ~5–10 ms ile
     * 64 KB, 50 Mbit/sn'den fazlasina yeter.
     */
    private const val SEND_BUFFER_BYTES = 32 * 1024
    /** Yakalamadan bu kadar sonra hala gonderilmemis kare gostermeye degmez. */
    private const val MAX_FRAME_AGE_US = 150_000L

    /** Kucuk gonderme tamponlu, Nagle'siz TCP baglantisi (tampon connect'ten once ayarlanmali). */
    fun tcpSocket(host: String, port: Int, network: LocalNetwork = LocalNetwork.Default): Socket = Socket().apply {
      try {
        network.bind(this)
        tcpNoDelay = true
        sendBufferSize = SEND_BUFFER_BYTES
        connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
      } catch (e: IOException) {
        close()
        throw e
      }
    }
  }
}
