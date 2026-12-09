package com.ekranyansitma.sender.stream

import android.os.Build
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
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import kotlin.concurrent.thread

/**
 * FAZ 3 prototip istemcisi, yalnizca debug derlemesinde.
 * [tls] `null` ise SIFRESIZ ve kimlik dogrulamasiz TCP; degilse TLS 1.3 (alicinin parmak izi sabitlenmis,
 * bkz. docs/protokol.md bolum 8 soru 2). Eslesme akisi henuz yok.
 *
 * docs/protokol.md bolum 4'teki gibi aliciya iki baglanti acar; her birinin ilk mesaji `hello`'dur:
 * - medya: `hello(role=media)` ardindan ikili medya cerceveleri
 * - kontrol: `hello(role=control)` ardindan JSON mesajlar (ping/pong, anahtar kare istegi)
 * Prototipte eslesme ve oturum belirteci yok (`session` bos gider).
 *
 * Baglanti koparsa [RETRY_DELAY_MS] sonra yeniden dener. Ag yetisemezse bayat kareler atilir ve
 * anahtar kare istenir: gecikmenin birikmesindense kisa bir donma tercih edilir.
 *
 * Gecikme birikmesine karsi iki onlem (docs/test-sonuclari/2026-12-09-faz3-gecikme-tablet-wifi.md):
 * Wi-Fi yavasladiginda isletim sisteminin varsayilan TCP gonderme tamponunda 10 sn'ye kadar kare
 * biriktigi olculdu. Bu yuzden tampon [SEND_BUFFER_BYTES] ile kucultulur ve gonderilmeden once
 * [MAX_FRAME_AGE_US]'den eski kareler atilir.
 */
internal class DebugTcpSender(
  private val host: String,
  private val port: Int,
  private val listener: StreamSender.Listener,
  private val tls: SSLContext?,
) : StreamSender {

  private val queue = ArrayBlockingQueue<MediaFrame>(QUEUE_CAPACITY)
  private val mediaWorker = thread(start = false, name = "DebugTcpSender-media") { retryLoop("medya", reportState = true) { mediaSession(it) } }
  private val controlWorker = thread(start = false, name = "DebugTcpSender-control") { retryLoop("kontrol", reportState = false) { controlSession(it) } }

  /** Kodlayicinin son SPS/PPS'i; her yeni baglantinin basinda gonderilir. */
  @Volatile private var lastConfig: MediaFrame? = null
  /** Ses kodlayicisinin yapilandirmasi (Opus basligi); yeni baglantida goruntu yapilandirmasindan sonra gider. */
  @Volatile private var lastAudioConfig: MediaFrame? = null
  @Volatile private var connected = false
  @Volatile private var awaitingKeyframe = true
  @Volatile private var closed = false
  @Volatile private var mediaSocket: Socket? = null
  @Volatile private var controlSocket: Socket? = null
  @Volatile private var controlOut: BufferedOutputStream? = null
  @Volatile private var playbackMode = ControlMessage.PlaybackMode.FILM
  /** Kontrol akisina yazanlar (pong'lar ve mod mesaji) ayri is parcaciklarinda; karismasinlar. */
  private val controlWriteLock = Any()

  override fun setPlaybackMode(mode: ControlMessage.PlaybackMode) {
    playbackMode = mode
    val out = controlOut ?: return
    // Cagri arayuz is parcacigindan gelebilir; ag islemi orada yapilamaz
    thread(name = "DebugTcpSender-mode") {
      runCatching { synchronized(controlWriteLock) { ControlCodec.write(ControlMessage.SetPlaybackMode(mode), out) } }
        .onFailure { Log.w(TAG, "Mod gonderilemedi: ${it.message}") }
    }
  }

  override fun start() {
    mediaWorker.start()
    controlWorker.start()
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
    // TLS soketini kapatmak karsiya close_notify yazar (ag islemi): ana is parcaciginda
    // NetworkOnMainThreadException ile cokme olculdu. Kapatma arka planda yapilir.
    thread(name = "DebugTcpSender-close") { sockets.forEach { runCatching { it.close() } } }
    mediaWorker.interrupt()
    controlWorker.interrupt()
  }

  private fun enqueue(frame: MediaFrame) {
    if (!queue.offer(frame)) {
      Log.w(TAG, "Gonderim kuyrugu dolu: ${queue.size} kare atildi, anahtar kare isteniyor")
      queue.clear()
      awaitingKeyframe = true
      listener.onKeyframeNeeded()
    }
  }

  /**
   * [session] baglanti acikken calisir; baglanti kapaninca veya hata olunca beklenip yeniden denenir.
   * Arayuzdeki baglanti durumunu yalnizca medya baglantisi bildirir ([reportState]).
   */
  private fun retryLoop(name: String, reportState: Boolean, session: (Socket) -> Unit) {
    while (!closed) {
      try {
        if (reportState) listener.onStateChanged(StreamSender.State.Connecting)
        Socket().use { s ->
          s.tcpNoDelay = true
          s.sendBufferSize = SEND_BUFFER_BYTES
          s.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
          if (tls == null) {
            session(s)
          } else {
            (tls.socketFactory.createSocket(s, host, port, true) as SSLSocket).use { secure ->
              Tls.configure(secure)
              val started = System.nanoTime()
              secure.startHandshake()
              Log.i(TAG, "$name TLS: ${secure.session.protocol} ${secure.session.cipherSuite} " +
                "el sikisma ${(System.nanoTime() - started) / 1_000_000} ms, alici ${Tls.shortFingerprint(Tls.peerFingerprint(secure))}")
              session(secure)
            }
          }
        }
      } catch (e: IOException) {
        if (!closed) {
          Log.w(TAG, "$name baglanti hatasi: ${e.message}")
          if (reportState) listener.onStateChanged(StreamSender.State.Failed(e.message))
        }
      } catch (e: ProtocolException) {
        if (!closed) {
          Log.w(TAG, "$name protokol hatasi: ${e.message}")
          if (reportState) listener.onStateChanged(StreamSender.State.Failed(e.message))
        }
      } catch (e: InterruptedException) {
        break
      }
      if (!closed) {
        try {
          Thread.sleep(RETRY_DELAY_MS)
        } catch (e: InterruptedException) {
          break
        }
      }
    }
  }

  private fun hello(role: ControlMessage.Role) =
    ControlMessage.Hello(v = Protocol.VERSION, role = role, deviceName = Build.MODEL)

  private fun mediaSession(s: Socket) {
    mediaSocket = s
    try {
      val out = BufferedOutputStream(s.getOutputStream(), WRITE_BUFFER_BYTES)
      ControlCodec.write(hello(ControlMessage.Role.MEDIA), out)
      queue.clear()
      lastConfig?.let { MediaFrameCodec.write(it, out) }
      lastAudioConfig?.let { MediaFrameCodec.write(it, out) }
      awaitingKeyframe = true
      connected = true
      Log.i(TAG, "Medya baglandi: $host:$port")
      listener.onStateChanged(StreamSender.State.Connected)
      listener.onKeyframeNeeded()
      while (!closed) {
        val frame = queue.poll(POLL_TIMEOUT_MS, TimeUnit.MILLISECONDS) ?: continue
        if (frame.type == MediaFrameType.VIDEO_FRAME && nowUs() - frame.ptsUs > MAX_FRAME_AGE_US) {
          dropStale(frame)
          continue
        }
        // Bayat ses de atilir (gecikme birikmesin); anahtar kare gerekmez, sadece o 20 ms kaybolur
        if (frame.type == MediaFrameType.AUDIO_FRAME && nowUs() - frame.ptsUs > MAX_FRAME_AGE_US) continue
        MediaFrameCodec.write(frame, out)
      }
    } finally {
      connected = false
      mediaSocket = null
    }
  }

  /**
   * Alicinin ping'lerine hemen pong ile yanit verir (docs/protokol.md bolum 7).
   * Zaman damgalari System.nanoTime() tabanli (CLOCK_MONOTONIC): kodlayicinin pts'si de ayni saatte.
   */
  private fun controlSession(s: Socket) {
    controlSocket = s
    try {
      val input = BufferedInputStream(s.getInputStream())
      val out = BufferedOutputStream(s.getOutputStream())
      synchronized(controlWriteLock) {
        ControlCodec.write(hello(ControlMessage.Role.CONTROL), out)
        ControlCodec.write(ControlMessage.SetPlaybackMode(playbackMode), out)
      }
      controlOut = out
      Log.i(TAG, "Kontrol baglandi: $host:$port, mod=$playbackMode")
      while (!closed) {
        val message = ControlCodec.read(input) ?: break
        val receivedUs = nowUs()
        when (message) {
          is ControlMessage.Ping ->
            synchronized(controlWriteLock) { ControlCodec.write(ControlMessage.Pong(message.id, message.t0, receivedUs, nowUs()), out) }
          is ControlMessage.KeyframeRequest -> {
            Log.i(TAG, "Alici anahtar kare istedi")
            listener.onKeyframeNeeded()
          }
          else -> Log.w(TAG, "Beklenmeyen kontrol mesaji: $message")
        }
      }
    } finally {
      controlOut = null
      controlSocket = null
    }
  }

  private fun nowUs() = System.nanoTime() / 1_000

  /** Kuyruktaki kareler de en az bu kadar eski; hepsi atilir, yeni anahtar kare beklenir. */
  private fun dropStale(frame: MediaFrame) {
    val dropped = 1 + queue.size
    queue.clear()
    awaitingKeyframe = true
    listener.onKeyframeNeeded()
    Log.w(TAG, "Bayat kare: ${(nowUs() - frame.ptsUs) / 1_000} ms gecikmis, $dropped kare atildi, anahtar kare isteniyor")
  }

  companion object {
    private const val TAG = "DebugTcpSender"
    /** 60 fps goruntu + 50 kare/sn ses ile ~0,5 sn; daha fazlasi biriktiyse ag yetismiyor demektir. */
    private const val QUEUE_CAPACITY = 60
    private const val CONNECT_TIMEOUT_MS = 3_000
    private const val POLL_TIMEOUT_MS = 200L
    private const val RETRY_DELAY_MS = 2_000L
    private const val WRITE_BUFFER_BYTES = 64 * 1024
    /** Linux bu degeri ikiye katlar (~256 KB): 100 ms RTT'de bile ~20 Mbit/sn'ye yeter. */
    private const val SEND_BUFFER_BYTES = 128 * 1024
    /** Yakalamadan bu kadar sonra hala gonderilmemis kare gostermeye degmez. */
    private const val MAX_FRAME_AGE_US = 150_000L
  }
}
