package com.ekranyansitma.receiver.stream

import android.util.Log
import com.ekranyansitma.protocol.ClockSync
import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.MediaFrameCodec
import com.ekranyansitma.protocol.Protocol
import com.ekranyansitma.protocol.ProtocolException
import com.ekranyansitma.protocol.SessionToken
import com.ekranyansitma.protocol.tls.Tls
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import kotlin.concurrent.thread

/**
 * Alici sunucusu (docs/protokol.md bolum 4–7). Baglanti turunu [serverSockets] belirler:
 * release'te yalnizca TLS 1.3 ([tls]); sifresiz soket yalnizca debug derlemesinde vardir.
 *
 * Tek portta dinler; her baglantinin ilk mesaji `hello`'dur ve rolunu soyler:
 * - kontrol: `hello` -> `hello_ack(paired)` -> `start` -> `start_ack(session)`; sonra ping/pong,
 *   `playback_mode`, anahtar kare istegi. Alici buradan duzenli `ping` gonderir (bolum 7).
 * - medya: `hello(session)` -> bolum 6 cerceveleri. Belirtec acik oturumunkiyle ve TLS parmak izi
 *   kontrol baglantisininkiyle ayni olmali; degilse baglanti kapatilir.
 *
 * Ayni anda tek gonderici: yeni bir kontrol baglantisi eskisini (ve medyasini) kapatir.
 *
 * [isAuthorized]: karsi tarafin parmak izi (sifresizde `null`) eslesmis mi. Eslesmemisse `hello_ack`
 * `paired=false` doner ve baglanti kapatilir (eslesme akisi FAZ 4 adim 5–6'da eklenecek).
 */
class StreamServer(
  private val port: Int,
  private val listener: StreamReceiver.Listener,
  private val serverSockets: ServerSocketProvider,
  private val isAuthorized: (fingerprint: String?) -> Boolean,
) : StreamReceiver {

  /** Dinleme soketini uretir; turu (TLS veya sifresiz) loglarda [label] ile gorunur. */
  interface ServerSocketProvider {
    val label: String

    fun create(): ServerSocket
  }

  /** Acik oturum: `start_ack` ile verilen belirtec ve kontrol baglantisinin parmak izi. */
  private class Session(val token: String, val fingerprint: String?)

  private val lock = Any()
  @Volatile private var server: ServerSocket? = null

  /** Baglanilan port; dinleme baslamadan -1. [port] 0 ise sistemin verdigi port (testler). */
  @Volatile var localPort: Int = -1
    private set
  private var media: Socket? = null
  private var control: Socket? = null
  private var controlOut: OutputStream? = null
  private var session: Session? = null

  override fun start() {
    thread(name = "StreamServer-${serverSockets.label}") { acceptLoop() }
  }

  override fun stop() {
    val sockets = synchronized(lock) { listOfNotNull(server, media, control) }
    // TLS soketini kapatmak ag islemidir (close_notify); stop() arayuz is parcacigindan cagrilir
    thread(name = "StreamServer-close") { sockets.forEach { runCatching { it.close() } } }
  }

  override fun requestKeyframe() {
    val out = synchronized(lock) { controlOut } ?: return
    try {
      writeControl(out, ControlMessage.KeyframeRequest)
    } catch (e: IOException) {
      Log.w(TAG, "Anahtar kare istegi gonderilemedi: ${e.message}")
    }
  }

  private fun acceptLoop() {
    try {
      serverSockets.create().use { ss ->
        ss.reuseAddress = true
        ss.bind(InetSocketAddress(port))
        server = ss
        localPort = ss.localPort
        Log.i(TAG, "Dinleniyor (${serverSockets.label}): port $localPort")
        while (!ss.isClosed) {
          val socket = try {
            ss.accept()
          } catch (e: IOException) {
            break // stop() sunucuyu kapatti
          }
          thread(name = "StreamServer-conn") { handle(socket) }
        }
      }
    } catch (e: IOException) {
      Log.e(TAG, "Sunucu acilamadi (${serverSockets.label}, port $port)", e)
    }
  }

  private fun handle(socket: Socket) {
    val peer = socket.inetAddress.hostAddress ?: "?"
    val input: InputStream
    val hello: ControlMessage.Hello
    val fingerprint: String?
    try {
      socket.tcpNoDelay = true
      socket.soTimeout = HELLO_TIMEOUT_MS
      fingerprint = if (socket is SSLSocket) {
        val started = System.nanoTime()
        socket.startHandshake()
        Tls.peerFingerprint(socket).also {
          Log.i(TAG, "TLS: ${socket.session.protocol} ${socket.session.cipherSuite} el sikisma " +
            "${(System.nanoTime() - started) / 1_000_000} ms, gonderici parmak izi $it")
        }
      } else {
        null
      }
      input = BufferedInputStream(socket.getInputStream(), READ_BUFFER_BYTES)
      hello = ControlCodec.read(input) as? ControlMessage.Hello
        ?: throw ProtocolException("Ilk mesaj hello degil")
      if (hello.v != Protocol.VERSION) {
        runCatching {
          writeControl(socket.getOutputStream(), ControlMessage.Error("version", "Desteklenmeyen protokol surumu: ${hello.v}"))
        }
        throw ProtocolException("Protokol surumu uyusmuyor: ${hello.v}")
      }
      socket.soTimeout = 0
    } catch (e: Exception) {
      Log.w(TAG, "Baglanti reddedildi ($peer): ${e.message}")
      socket.close()
      return
    }
    Log.i(TAG, "${hello.role} baglantisi: $peer (${hello.deviceName})")
    when (hello.role) {
      ControlMessage.Role.MEDIA -> mediaSession(socket, input, peer, hello, fingerprint)
      ControlMessage.Role.CONTROL -> controlSession(socket, input, fingerprint)
    }
  }

  private fun mediaSession(socket: Socket, input: InputStream, peer: String, hello: ControlMessage.Hello, fingerprint: String?) {
    val accepted = synchronized(lock) {
      val s = session
      val ok = s != null && SessionToken.matches(s.token, hello.session) && s.fingerprint == fingerprint
      if (ok) {
        media?.close()
        media = socket
      }
      ok
    }
    if (!accepted) {
      Log.w(TAG, "Medya baglantisi reddedildi ($peer): oturum belirteci veya parmak izi uyusmuyor")
      socket.close()
      return
    }
    var reason: String? = null
    try {
      listener.onConnected(peer)
      while (true) {
        val frame = MediaFrameCodec.read(input) ?: break
        listener.onFrame(frame)
      }
    } catch (e: ProtocolException) {
      reason = "Protokol hatası: ${e.message}"
    } catch (e: IOException) {
      reason = "Bağlantı hatası: ${e.message}"
    } finally {
      socket.close()
      // Yerine yeni bir medya baglantisi geldiyse onu "ayrildi" diye bildirme
      val current = synchronized(lock) {
        (media === socket).also { if (it) media = null }
      }
      if (current) listener.onDisconnected(reason)
    }
  }

  private fun controlSession(socket: Socket, input: InputStream, fingerprint: String?) {
    val out = BufferedOutputStream(socket.getOutputStream())
    val paired = isAuthorized(fingerprint)
    try {
      writeControl(out, ControlMessage.HelloAck(Protocol.VERSION, paired))
    } catch (e: IOException) {
      socket.close()
      return
    }
    if (!paired) {
      Log.w(TAG, "Eslesmemis gonderici reddedildi: ${fingerprint ?: "(sifresiz)"}")
      socket.close()
      return
    }
    val previous = synchronized(lock) {
      val old = listOfNotNull(control, media)
      control = socket
      controlOut = out
      session = null
      old // eski medya kendi finally'sinde temizlenir ve ayrilma bildirilir
    }
    previous.forEach { runCatching { it.close() } }
    listener.onControlConnected()
    val pinger = thread(name = "StreamServer-ping") { pingLoop(out) }
    try {
      while (true) {
        val message = ControlCodec.read(input) ?: break
        val receivedUs = nowUs()
        when (message) {
          is ControlMessage.Start -> {
            val token = SessionToken.generate()
            synchronized(lock) { if (control === socket) session = Session(token, fingerprint) }
            writeControl(out, ControlMessage.StartAck(token))
            Log.i(TAG, "Oturum basladi: ${message.width}x${message.height} ${message.fps} fps ses=${message.audio}")
          }
          is ControlMessage.Pong -> try {
            listener.onClockSample(ClockSync.sample(message, receivedUs))
          } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Gecersiz pong: ${e.message}")
          }
          is ControlMessage.SetPlaybackMode -> listener.onPlaybackModeChanged(message.mode)
          is ControlMessage.Stop -> {
            Log.i(TAG, "Gonderici oturumu kapatti: ${message.reason ?: "-"}")
            break
          }
          else -> Log.w(TAG, "Beklenmeyen kontrol mesaji: $message")
        }
      }
    } catch (e: ProtocolException) {
      Log.w(TAG, "Kontrol protokol hatasi: ${e.message}")
    } catch (e: IOException) {
      Log.w(TAG, "Kontrol baglanti hatasi: ${e.message}")
    } finally {
      socket.close()
      pinger.interrupt()
      // Kontrol kapaninca oturum biter; medya da kapatilir
      val orphan = synchronized(lock) {
        if (control === socket) {
          control = null
          controlOut = null
          session = null
          media // alanı medya is parcacigi temizler; boylece onDisconnected bildirilir
        } else {
          null
        }
      }
      orphan?.let { runCatching { it.close() } }
    }
  }

  /** Baslangicta hizli bir seri (saat farki hemen bulunsun), sonra saniyede bir ping. */
  private fun pingLoop(out: OutputStream) {
    var id = 0L
    try {
      while (true) {
        id++
        writeControl(out, ControlMessage.Ping(id, nowUs()))
        Thread.sleep(if (id < INITIAL_PINGS) INITIAL_PING_INTERVAL_MS else PING_INTERVAL_MS)
      }
    } catch (e: InterruptedException) {
      // kontrol baglantisi kapandi
    } catch (e: IOException) {
      // okuma tarafi da hatayi gorup baglantiyi kapatacak
    }
  }

  /** Ping, yanitlar ve anahtar kare istegi farkli is parcaciklarindan yazilir. */
  private fun writeControl(out: OutputStream, message: ControlMessage) {
    synchronized(out) { ControlCodec.write(message, out) }
  }

  /** Kod cozucunun cizim zamanlari da ayni monotonik saatte (System.nanoTime). */
  private fun nowUs() = System.nanoTime() / 1_000

  companion object {
    private const val TAG = "StreamServer"
    private const val READ_BUFFER_BYTES = 256 * 1024
    private const val HELLO_TIMEOUT_MS = 5_000
    private const val INITIAL_PINGS = 10
    private const val INITIAL_PING_INTERVAL_MS = 100L
    private const val PING_INTERVAL_MS = 1_000L

    /** TLS 1.3 dinleme soketi; istemci sertifikasi zorunlu (mTLS). */
    fun tls(context: SSLContext) = object : ServerSocketProvider {
      override val label = "TLS"

      override fun create(): ServerSocket = Tls.configure(context.serverSocketFactory.createServerSocket() as SSLServerSocket)
    }
  }
}
