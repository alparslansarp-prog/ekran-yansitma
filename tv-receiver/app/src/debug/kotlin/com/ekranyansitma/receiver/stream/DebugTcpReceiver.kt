package com.ekranyansitma.receiver.stream

import android.util.Log
import com.ekranyansitma.protocol.ClockSync
import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.MediaFrameCodec
import com.ekranyansitma.protocol.Protocol
import com.ekranyansitma.protocol.ProtocolException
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
 * FAZ 3 prototip sunucusu, yalnizca debug derlemesinde.
 * [tls] `null` ise SIFRESIZ ve kimlik dogrulamasiz TCP; degilse TLS 1.3 ve istemci sertifikasi zorunlu
 * (docs/protokol.md bolum 8 soru 2). Eslesme akisi henuz yok: her gondericinin sertifikasi kabul edilir,
 * parmak izi kayda yazilir.
 *
 * Tek portta dinler; her baglantinin ilk mesaji `hello`'dur ve rolunu soyler (docs/protokol.md bolum 4):
 * - medya: ardindan bolum 6.1 bicimindeki cerceveler
 * - kontrol: alici buradan duzenli `ping` gonderir, gelen `pong`'larla saat farkini olcer (bolum 7)
 * Ayni anda tek gonderici: ayni rolde yeni baglanti gelirse eskisi kapatilir.
 */
internal class DebugTcpReceiver(
  private val port: Int,
  private val listener: StreamReceiver.Listener,
  private val tls: SSLContext?,
) : StreamReceiver {
  private val label = if (tls == null) "sifresiz" else "TLS"


  private val lock = Any()
  @Volatile private var server: ServerSocket? = null
  private var media: Socket? = null
  private var control: Socket? = null
  private var controlOut: OutputStream? = null

  override fun start() {
    thread(name = "DebugTcpReceiver-$label") { acceptLoop() }
  }

  override fun stop() {
    val sockets = synchronized(lock) { listOfNotNull(server, media, control) }
    // TLS soketini kapatmak ag islemidir (close_notify); stop() arayuz is parcacigindan cagrilir
    thread(name = "DebugTcpReceiver-close") { sockets.forEach { runCatching { it.close() } } }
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
      val created = tls?.serverSocketFactory?.createServerSocket()?.let { Tls.configure(it as SSLServerSocket) } ?: ServerSocket()
      created.use { ss ->
        ss.reuseAddress = true
        ss.bind(InetSocketAddress(port))
        server = ss
        Log.i(TAG, "Dinleniyor ($label): port $port")
        while (!ss.isClosed) {
          val socket = try {
            ss.accept()
          } catch (e: IOException) {
            break // stop() sunucuyu kapatti
          }
          thread(name = "DebugTcpReceiver-conn") { handle(socket) }
        }
      }
    } catch (e: IOException) {
      Log.e(TAG, "Sunucu acilamadi", e)
    }
  }

  private fun handle(socket: Socket) {
    val peer = socket.inetAddress.hostAddress ?: "?"
    val input: InputStream
    val hello: ControlMessage.Hello
    try {
      socket.tcpNoDelay = true
      socket.soTimeout = HELLO_TIMEOUT_MS
      if (socket is SSLSocket) {
        val started = System.nanoTime()
        socket.startHandshake()
        Log.i(TAG, "TLS: ${socket.session.protocol} ${socket.session.cipherSuite} el sikisma " +
          "${(System.nanoTime() - started) / 1_000_000} ms, gonderici parmak izi ${Tls.peerFingerprint(socket)}")
      }
      input = BufferedInputStream(socket.getInputStream(), READ_BUFFER_BYTES)
      hello = ControlCodec.read(input) as? ControlMessage.Hello
        ?: throw ProtocolException("Ilk mesaj hello degil")
      if (hello.v != Protocol.VERSION) throw ProtocolException("Protokol surumu uyusmuyor: ${hello.v}")
      socket.soTimeout = 0
    } catch (e: Exception) {
      Log.w(TAG, "Baglanti reddedildi ($peer): ${e.message}")
      socket.close()
      return
    }
    Log.i(TAG, "${hello.role} baglantisi: $peer (${hello.deviceName})")
    when (hello.role) {
      ControlMessage.Role.MEDIA -> mediaSession(socket, input, peer)
      ControlMessage.Role.CONTROL -> controlSession(socket, input)
    }
  }

  private fun mediaSession(socket: Socket, input: InputStream, peer: String) {
    synchronized(lock) {
      media?.close()
      media = socket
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

  private fun controlSession(socket: Socket, input: InputStream) {
    val out = BufferedOutputStream(socket.getOutputStream())
    synchronized(lock) {
      control?.close()
      control = socket
      controlOut = out
    }
    listener.onControlConnected()
    val pinger = thread(name = "DebugTcpReceiver-ping") { pingLoop(out) }
    try {
      while (true) {
        val message = ControlCodec.read(input) ?: break
        val receivedUs = nowUs()
        when (message) {
          is ControlMessage.Pong -> try {
            listener.onClockSample(ClockSync.sample(message, receivedUs))
          } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Gecersiz pong: ${e.message}")
          }
          is ControlMessage.SetPlaybackMode -> listener.onPlaybackModeChanged(message.mode)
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
      synchronized(lock) {
        if (control === socket) {
          control = null
          controlOut = null
        }
      }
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

  /** Ping ve anahtar kare istegi farkli is parcaciklarindan yazilir. */
  private fun writeControl(out: OutputStream, message: ControlMessage) {
    synchronized(out) { ControlCodec.write(message, out) }
  }

  /** Kod cozucunun cizim zamanlari da ayni monotonik saatte (System.nanoTime). */
  private fun nowUs() = System.nanoTime() / 1_000

  companion object {
    private const val TAG = "DebugTcpReceiver"
    private const val READ_BUFFER_BYTES = 256 * 1024
    private const val HELLO_TIMEOUT_MS = 5_000
    private const val INITIAL_PINGS = 10
    private const val INITIAL_PING_INTERVAL_MS = 100L
    private const val PING_INTERVAL_MS = 1_000L
  }
}
