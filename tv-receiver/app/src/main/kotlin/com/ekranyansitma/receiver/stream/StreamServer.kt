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
 *   kontrol baglantisininkiyle ayni olmali; belirtec tek kullanimliktir ve `start_ack`'ten sonra
 *   [MEDIA_TOKEN_TTL_MS] icinde kullanilmalidir. Degilse baglanti kapatilir.
 *
 * Ayni anda tek gonderici (bolum 4, v1.0.7):
 * - ayni cihazin yeni kontrol baglantisi (kendi yeniden baglanmasi) eskisini sessizce kapatir;
 * - baska bir cihaz `hello(takeover=true)` ile gelirse (kullanici baslatti) yansitmayi devralir; eski cihaza
 *   `replaced(by)` gider ve o cihaz kendiliginden yeniden baglanmaz;
 * - baska bir cihaz `takeover=false` ile gelirse (otomatik yeniden deneme) `replaced(by=etkin cihaz)` ile
 *   reddedilir. Boylece iki gonderici birbirini dongu halinde dusuremez.
 * Gondericiden [CONTROL_IDLE_TIMEOUT_MS] boyunca hic mesaj (pong) gelmezse kontrol baglantisi kapatilir.
 *
 * [isAuthorized]: karsi tarafin parmak izi (sifresizde `null`) eslesmis mi; `hello`daki cihaz adi da verilir
 * (eslesmis cihazin kayitli adi yenilensin diye, yetki kararini etkilemez). Eslesmemisse `hello_ack`
 * `paired=false` doner. [pairing] verildiyse ve baglanti TLS ise gonderici ardindan `pair_request`
 * ile PIN (bolum 3.3) veya QR (3.2) eslesmesi baslatabilir; sonuc ne olursa olsun baglanti kapatilir, gonderici
 * eslestiyse yeniden baglanir. Sifresiz (debug) baglantida eslesme hic onerilmez.
 */
class StreamServer(
  private val port: Int,
  private val listener: StreamReceiver.Listener,
  private val serverSockets: ServerSocketProvider,
  private val pairing: PairingHandler? = null,
  private val nowMs: () -> Long = { System.nanoTime() / 1_000_000 },
  private val isAuthorized: (fingerprint: String?, deviceName: String) -> Boolean,
) : StreamReceiver {

  /** Eslesmemis gondericinin PIN veya QR eslesmesi (SecureReceiver). */
  fun interface PairingHandler {
    /**
     * [request] (`pair_request`) alindiktan sonra cagrilir; [input]/[out] kontrol baglantisi. PIN yolunda
     * okuma zaman asimi PIN girisine yetecek kadar ayarli. Sonuc mesajini (`pair_result`) kendisi yazar.
     *
     * @return gonderici eslesmis olarak kaydedildiyse `true`.
     */
    fun pair(request: ControlMessage.PairRequest, input: InputStream, out: OutputStream, senderFingerprint: String, deviceName: String): Boolean
  }

  /** Dinleme soketini uretir; turu (TLS veya sifresiz) loglarda [label] ile gorunur. */
  interface ServerSocketProvider {
    val label: String

    fun create(): ServerSocket
  }

  /** Bekleyen oturum: `start_ack` ile verilen belirtec, kontrol baglantisinin parmak izi ve verilis zamani. */
  private class Session(val token: String, val fingerprint: String?, val issuedAtMs: Long)

  private val lock = Any()

  /** Medya "baglandi"/"ayrildi" bildirimlerini siraya sokar; [lock]'tan once alinir, tersi yapilmaz. */
  private val mediaEvents = Any()
  @Volatile private var server: ServerSocket? = null

  /** Baglanilan port; dinleme baslamadan -1. [port] 0 ise sistemin verdigi port (testler). */
  @Volatile var localPort: Int = -1
    private set
  private var media: Socket? = null
  private var control: Socket? = null
  private var controlOut: OutputStream? = null
  private var session: Session? = null
  /** Etkin kontrol baglantisinin sahibi: kimlik (TLS'te parmak izi; sifresiz debug'da ad) ve gorunen ad. */
  private var activeDevice: String? = null
  private var activeName: String? = null
  @Volatile private var screensaver = false

  override fun setScreensaver(active: Boolean) {
    screensaver = active
    val out = synchronized(lock) { controlOut } ?: return
    // Cagri arayuz is parcacigindan gelir; ag islemi orada yapilamaz. Sira karismasin diye guncel deger yazilir.
    thread(name = "StreamServer-screensaver") {
      try {
        writeControl(out, ControlMessage.Screensaver(screensaver))
      } catch (e: IOException) {
        Log.w(TAG, "Ekran koruyucu durumu gonderilemedi: ${e.message}")
      }
    }
  }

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
      ControlMessage.Role.CONTROL -> controlSession(socket, input, fingerprint, hello)
    }
  }

  private fun mediaSession(socket: Socket, input: InputStream, peer: String, hello: ControlMessage.Hello, fingerprint: String?) {
    // Kabul + "baglandi" bildirimi, eski oturumun "ayrildi" bildirimiyle ayni kilit altinda: devralmada eski
    // oturumun (yavas) kapanisi yeni oturumun durumunu ezmesin diye bildirimler siraya girer.
    val accepted = synchronized(mediaEvents) {
      val ok = synchronized(lock) {
        val s = session
        val ok = s != null && SessionToken.matches(s.token, hello.session) && s.fingerprint == fingerprint &&
          nowMs() - s.issuedAtMs <= MEDIA_TOKEN_TTL_MS
        if (ok) {
          session = null // tek kullanimlik: ayni belirtecle ikinci medya baglantisi kabul edilmez
          media?.close()
          media = socket
        }
        ok
      }
      if (ok) listener.onConnected(peer)
      ok
    }
    if (!accepted) {
      Log.w(TAG, "Medya baglantisi reddedildi ($peer): oturum belirteci gecersiz, kullanilmis, suresi dolmus veya parmak izi uyusmuyor")
      socket.close()
      return
    }
    var reason: String? = null
    try {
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
      synchronized(mediaEvents) {
        val current = synchronized(lock) {
          (media === socket).also { if (it) media = null }
        }
        if (current) listener.onDisconnected(reason)
      }
    }
  }

  private fun controlSession(socket: Socket, input: InputStream, fingerprint: String?, hello: ControlMessage.Hello) {
    val deviceName = hello.deviceName
    val takeover = hello.takeover
    val out = BufferedOutputStream(socket.getOutputStream())
    // Eslesmek icin gelen cihaz taninsa bile oturum acamaz; yalnizca (yeniden) eslesebilir (v1.0.8)
    val paired = !hello.pairing && isAuthorized(fingerprint, deviceName)
    try {
      writeControl(out, ControlMessage.HelloAck(Protocol.VERSION, paired, screensaver))
    } catch (e: IOException) {
      socket.close()
      return
    }
    if (!paired) {
      if (hello.pairing) Log.i(TAG, "Eslesme baglantisi: $deviceName")
      else Log.w(TAG, "Eslesmemis gonderici reddedildi: ${fingerprint ?: "(sifresiz)"}")
      val handler = pairing
      if (handler != null && fingerprint != null) offerPairing(socket, input, out, handler, fingerprint, deviceName)
      socket.close()
      return
    }
    var busyWith: String? = null
    var displaced: Pair<Socket, OutputStream>? = null
    var oldMedia: Socket? = null
    var sameDeviceControl: Socket? = null
    val device = fingerprint ?: "sifresiz:$deviceName"
    synchronized(lock) {
      val current = control
      val otherDevice = current != null && activeDevice != device
      if (otherDevice && !takeover) {
        busyWith = activeName
      } else {
        if (otherDevice) displaced = current!! to controlOut!! else sameDeviceControl = current
        oldMedia = media // eski medya kendi finally'sinde temizlenir ve ayrilma bildirilir
        control = socket
        controlOut = out
        session = null
        activeDevice = device
        activeName = deviceName
      }
    }
    busyWith?.let { active ->
      Log.i(TAG, "Otomatik yeniden deneme reddedildi: $deviceName (yansitan: $active)")
      runCatching { writeControl(out, ControlMessage.Replaced(active)) }
      closeAfterPeer(socket, input)
      return
    }
    displaced?.let { (old, oldOut) ->
      Log.i(TAG, "Yansitmayi $deviceName devraldi; onceki gondericiye bildiriliyor")
      runCatching { writeControl(oldOut, ControlMessage.Replaced(deviceName)) }
      // Mesaj ulassin diye eski kontrol hemen kapatilmaz: gonderici kendisi kapatir, yoksa birazdan kapatilir
      thread(name = "StreamServer-displaced", isDaemon = true) {
        runCatching { Thread.sleep(DISPLACED_CLOSE_DELAY_MS) }
        runCatching { old.close() }
      }
    }
    listOfNotNull(oldMedia, sameDeviceControl).forEach { runCatching { it.close() } }
    socket.soTimeout = CONTROL_IDLE_TIMEOUT_MS
    listener.onControlConnected(deviceName, announce = takeover)
    val pinger = thread(name = "StreamServer-ping") { pingLoop(out) }
    try {
      while (true) {
        val message = ControlCodec.read(input) ?: break
        val receivedUs = nowUs()
        when (message) {
          is ControlMessage.Start -> {
            val token = SessionToken.generate()
            val current = synchronized(lock) {
              (control === socket).also { if (it) session = Session(token, fingerprint, nowMs()) }
            }
            if (current) {
              writeControl(out, ControlMessage.StartAck(token))
              Log.i(TAG, "Oturum basladi: ${message.width}x${message.height} ${message.fps} fps ses=${message.audio}")
            } else {
              // Bu arada baska cihaz devraldi; `replaced` gonderildi, oturum acilmaz
              Log.i(TAG, "Devralinmis baglantinin start istegi yok sayildi")
            }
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
          activeDevice = null
          activeName = null
          media // alanı medya is parcacigi temizler; boylece onDisconnected bildirilir
        } else {
          null
        }
      }
      orphan?.let { runCatching { it.close() } }
    }
  }

  /**
   * Eslesmemis gonderici [PAIR_REQUEST_TIMEOUT_MS] icinde `pair_request` gonderirse PIN veya QR eslesmesi.
   * Eski gonderici `hello_ack(paired=false)` sonrasi kendisi kapatir; burada akis sonu okunur.
   */
  private fun offerPairing(
    socket: Socket,
    input: InputStream,
    out: OutputStream,
    handler: PairingHandler,
    fingerprint: String,
    deviceName: String,
  ) {
    try {
      socket.soTimeout = PAIR_REQUEST_TIMEOUT_MS
      val request = ControlCodec.read(input) ?: return
      if (request !is ControlMessage.PairRequest) {
        writeControl(out, ControlMessage.PairResult(ok = false, reason = ControlMessage.PairReason.INVALID))
        Log.w(TAG, "Eslesme istegi beklenirken: ${request::class.simpleName}")
        return
      }
      if (request.method == ControlMessage.PairMethod.PIN) socket.soTimeout = PIN_ENTRY_TIMEOUT_MS
      val started = System.nanoTime()
      val paired = handler.pair(request, input, out, fingerprint, deviceName)
      Log.i(TAG, "${request.method} eslesmesi ${if (paired) "basarili" else "basarisiz"} ($deviceName, ${(System.nanoTime() - started) / 1_000_000} ms)")
    } catch (e: Exception) {
      Log.w(TAG, "Eslesme yarida kaldi: ${e.message}")
    } finally {
      // JDK TLS 1.3 kapatirken karsinin close_notify'ini okuma zaman asimina kadar bekleyebilir
      runCatching { socket.soTimeout = CLOSE_TIMEOUT_MS }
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
  /**
   * Reddedilen baglantiyi karsi taraf kapatana dek (en fazla [DISPLACED_CLOSE_DELAY_MS]) okuyup atar, sonra
   * kapatir. Hemen kapatmak, okunmamis veri yuzunden RST gonderip `replaced` mesajini yok edebilir.
   */
  private fun closeAfterPeer(socket: Socket, input: InputStream) {
    try {
      socket.soTimeout = DISPLACED_CLOSE_DELAY_MS.toInt()
      val buffer = ByteArray(4096)
      while (input.read(buffer) >= 0) Unit
    } catch (e: IOException) {
      // zaman asimi veya karsi taraf kapatti
    } finally {
      socket.close()
    }
  }

  private fun writeControl(out: OutputStream, message: ControlMessage) {
    synchronized(out) { ControlCodec.write(message, out) }
  }

  /** Kod cozucunun cizim zamanlari da ayni monotonik saatte (System.nanoTime). */
  private fun nowUs() = System.nanoTime() / 1_000

  companion object {
    private const val TAG = "StreamServer"
    private const val READ_BUFFER_BYTES = 256 * 1024
    private const val HELLO_TIMEOUT_MS = 5_000
    /** Alici saniyede bir ping atar, gonderici her birine pong doner; bu kadar sessizlik kopma demektir. */
    private const val CONTROL_IDLE_TIMEOUT_MS = 4_000
    /** `replaced` gonderilen baglantinin en gec kapatilacagi sure. */
    private const val DISPLACED_CLOSE_DELAY_MS = 2_000L
    /** `start_ack`'teki belirtecin medya baglantisinda kullanilabilecegi en uzun sure (protokol bolum 4). */
    const val MEDIA_TOKEN_TTL_MS = 10_000L
    /** `hello_ack(paired=false)`'tan sonra `pair_request` icin beklenen en uzun sure. */
    private const val PAIR_REQUEST_TIMEOUT_MS = 10_000
    /** Kullanicinin PIN'i TV'den okuyup telefona yazmasi icin (protokol bolum 3.3: en fazla 2 dk). */
    private const val PIN_ENTRY_TIMEOUT_MS = 120_000
    private const val CLOSE_TIMEOUT_MS = 1_000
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
