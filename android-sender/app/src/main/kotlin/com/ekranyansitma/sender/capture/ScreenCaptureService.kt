package com.ekranyansitma.sender.capture

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.view.Display
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.LatencyStats
import com.ekranyansitma.protocol.MediaFrameType
import com.ekranyansitma.protocol.pairing.PairingRecords
import com.ekranyansitma.sender.MainActivity
import com.ekranyansitma.sender.R
import com.ekranyansitma.sender.pairing.PairingStore
import com.ekranyansitma.sender.stream.LinkProblem
import com.ekranyansitma.sender.stream.LinkStatus
import com.ekranyansitma.sender.stream.StreamSender
import com.ekranyansitma.sender.stream.Transport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Ekran yakalama servisi. Android 14+ kurali geregi `mediaProjection` tipinde on plan servisidir ve
 * MediaProjection yalnizca startForeground'dan SONRA alinir.
 *
 * Kodlanan kareler istatistige yazilir ve (varsa) derleme tipinin `Transport`'u ile aliciya gonderilir.
 */
class ScreenCaptureService : Service() {
  private val mainHandler = Handler(Looper.getMainLooper())
  private val ioScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

  /** Baglanilan TV (kayit icin): hedef metni ve listeden secildiyse adi/kimligi. */
  private var target = ""
  private var receiverName: String? = null
  private var receiverId: String? = null
  private var projection: MediaProjection? = null
  private var virtualDisplay: VirtualDisplay? = null
  private var encoder: VideoEncoder? = null
  private var sender: StreamSender? = null
  private var audio: AudioCapture? = null

  /** Ag durumuna gore son bit hizi carpani; ekran donunce yeni kodlayiciya da uygulanir. */
  private var bitrateScale = 1f
  /** Yakalanan icerigin son bildirilen boyutu; [applyResize] buna gore kodlayiciyi yeniler. */
  private var pendingSize: Pair<Int, Int>? = null
  private val applyResize = Runnable { pendingSize?.let { (w, h) -> reconfigure(w, h) } }

  /** Android 13 ve oncesi: ekranin donmesi buradan ogrenilir (14+: MediaProjection.Callback). */
  private val displayListener = object : DisplayManager.DisplayListener {
    override fun onDisplayChanged(displayId: Int) {
      if (displayId == Display.DEFAULT_DISPLAY) displaySize().let { (w, h) -> onContentSize(w, h) }
    }

    override fun onDisplayAdded(displayId: Int) = Unit

    override fun onDisplayRemoved(displayId: Int) = Unit
  }

  /**
   * Yakalama ani (pts) ile kodlayici cikisi arasindaki sure. pts, VirtualDisplay karesinin
   * System.nanoTime() tabanli zaman damgasidir; bu olcum hem kodlama suresini verir hem de
   * pts'nin gercekten bu saatte oldugunu dogrular (deger makul degilse alicidaki gecikme hesabi da yanlistir).
   */
  private val encodeLatency = LatencyStats()
  private var statsTicks = 0

  /** Baglanti uzun suredir kurulamadi: arayuz ve bildirim ne yapilacagini anlatir. */
  private val showAdvice = Runnable {
    adviceScheduled = false
    CaptureSession.link.value?.takeIf { !it.connected }?.let { setLink(it.copy(advice = true)) }
  }
  private var adviceScheduled = false
  private var shownNotification: String? = null

  /** Tek yakalamanin geri cagrilari; durduktan sonra gec gelen olaylar yeni duruma karismasin. */
  private inner class SenderListener : StreamSender.Listener {
    /** Olusturulunca atanir; [sender] baskaysa veya `null` ise olay bayattir. */
    var owner: StreamSender? = null

    private fun onMain(block: () -> Unit) {
      mainHandler.post { if (sender != null && sender === owner) block() }
    }

    override fun onStateChanged(state: StreamSender.State) = onMain { onLinkState(state) }

    override fun onKeyframeNeeded() = onMain { forceKeyframe() }

    override fun onScreensaver(active: Boolean) = onMain {
      setLink((CaptureSession.link.value ?: LinkStatus()).copy(screensaver = active))
    }

    override fun onVideoBitrateScale(scale: Float) {
      onMain {
        bitrateScale = scale
        val enc = encoder ?: return@onMain
        enc.setBitrate((enc.config.bitrate * scale).toInt())
      }
    }
  }

  private val statsLogger = object : Runnable {
    override fun run() {
      val s = CaptureSession.stats.snapshot()
      Log.i(TAG, "kare=${s.frames} anahtar=${s.keyframes} config=${s.configs} " +
        "fps=${"%.1f".format(s.averageFps)} bitrate=${"%.2f".format(s.averageBitrate / 1_000_000)} Mbit/sn")
      if (++statsTicks % LATENCY_LOG_EVERY_S == 0) {
        encodeLatency.summary()?.let { Log.i(TAG, "yakalama->kodlayici cikisi: ${it.format()}") }
        encodeLatency.reset()
      }
      mainHandler.postDelayed(this, 1_000)
    }
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_START -> {
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val data = IntentCompat.getParcelableExtra(intent, EXTRA_DATA, Intent::class.java)
        if (data == null) {
          fail("Ekran yakalama izni verisi eksik")
        } else {
          getSystemService(NotificationManager::class.java).cancel(STOPPED_NOTIFICATION_ID)
          receiverName = intent.getStringExtra(EXTRA_RECEIVER_NAME)
          startInForeground()
          target = intent.getStringExtra(EXTRA_TARGET).orEmpty()
          receiverId = intent.getStringExtra(EXTRA_RECEIVER_ID)
          startCapture(resultCode, data, target)
        }
      }
      ACTION_STOP -> {
        Log.i(TAG, "Kullanici durdurdu")
        // onDestroy beklenmez: yakalama ve gonderim bu satirda biter
        finish(CaptureState.Idle)
      }
    }
    return START_NOT_STICKY
  }

  /**
   * Oturum acildi: TV'nin parmak izi TLS'te dogrulandi ve TV eslesmeyi kabul etti. TV kayda eklenir
   * (yoksa) ve baglanti gecmise yazilir. Sifresiz debug hedefinde (parmak izi yok) bir sey yazilmaz.
   */
  private fun recordVerifiedConnection() {
    val fingerprint = target.substringAfter('#', "").trim().lowercase()
    if (!PairingRecords.isValidFingerprint(fingerprint)) return
    val name = receiverName ?: target.substringBefore('#').substringBefore(':').trim()
    val id = receiverId
    ioScope.launch {
      runCatching { PairingStore.get(applicationContext).onVerifiedConnection(name, fingerprint, id) }
        .onFailure { Log.w(TAG, "Eslesme kaydi yazilamadi", it) }
    }
  }

  private fun onLinkState(state: StreamSender.State) {
    when {
      state is StreamSender.State.Replaced -> return onReplaced(state.by)
      state is StreamSender.State.Failed && !state.retrying -> return stopWith(
        when (state.problem) {
          LinkProblem.NOT_PAIRED -> StopReason.NOT_PAIRED
          LinkProblem.VERSION -> StopReason.VERSION
          LinkProblem.TV_NOT_RESPONDING -> StopReason.TV_NOT_RESPONDING
          else -> StopReason.ERROR
        },
        state.detail,
      )
      state is StreamSender.State.Connected -> recordVerifiedConnection()
    }
    val link = (CaptureSession.link.value ?: LinkStatus()).next(state)
    if (link.connected) {
      mainHandler.removeCallbacks(showAdvice)
      adviceScheduled = false
    } else if (!link.advice && !adviceScheduled) {
      adviceScheduled = true
      mainHandler.postDelayed(showAdvice, ADVICE_AFTER_MS)
    }
    setLink(link)
  }

  private fun setLink(link: LinkStatus) {
    CaptureSession.updateLink(link)
    updateNotification()
  }

  /**
   * TV (parmak izi TLS'te dogrulandi) bu telefonu tanimadigini soyledi: kayit artik gecersiz. Silinir ki liste
   * "Baglan" yerine "Esles" gostersin.
   */
  private fun forgetReceiver() {
    val fingerprint = target.substringAfter('#', "").trim().lowercase()
    ioScope.launch {
      runCatching { PairingStore.get(applicationContext).unpair(fingerprint) }
        .onFailure { Log.w(TAG, "Eslesme kaydi silinemedi", it) }
    }
  }

  override fun onDestroy() {
    stopCapture()
    if (CaptureSession.state.value is CaptureState.Running) CaptureSession.update(CaptureState.Idle)
    // Yazma suruyorsa bitsin diye iptal edilmez: SupervisorJob'lu kapsam surec boyunca yasar
    super.onDestroy()
  }

  private fun startCapture(resultCode: Int, data: Intent, target: String) {
    if (projection != null) return
    try {
      val manager = getSystemService(MediaProjectionManager::class.java)
      val mp = manager.getMediaProjection(resultCode, data) ?: return fail("Ekran yakalama izni alinamadi")
      projection = mp
      // Android 14+: sanal ekran olusturmadan once callback kaydi zorunlu
      mp.registerCallback(object : MediaProjection.Callback() {
        override fun onStop() {
          if (projection !== mp) return // kendimiz durdurduk
          val locked = isScreenLocked()
          Log.i(TAG, "Yakalama sistem tarafindan durduruldu (ekran kilitli=$locked)")
          stopWith(if (locked) StopReason.SCREEN_LOCKED else StopReason.SYSTEM)
        }

        // Android 14+: yakalanan ekranin (veya tek uygulamanin) boyutu degisti, orn. cihaz dondu
        override fun onCapturedContentResize(width: Int, height: Int) = onContentSize(width, height)
      }, mainHandler)

      val (width, height) = displaySize()
      val config = EncoderConfig.forDisplay(width, height)
      CaptureSession.stats.reset()
      // Gonderici kodlayicidan ONCE olusturulur ki ilk SPS/PPS kacmasin
      val listener = SenderListener()
      val snd = Transport.createSender(this, target, listener)
      listener.owner = snd
      sender = snd
      setLink(LinkStatus())
      snd?.setPlaybackMode(CaptureSession.playbackMode.value)
      CaptureSession.activeSender = snd
      bitrateScale = 1f
      val enc = createEncoder(config, snd)
      encoder = enc
      enc.start()
      val audioStatus = startAudio(mp, snd)
      snd?.start(startMessage(config))
      virtualDisplay = mp.createVirtualDisplay(
        "EkranYansitma",
        config.width,
        config.height,
        resources.displayMetrics.densityDpi,
        DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
        enc.inputSurface,
        null,
        null,
      )
      CaptureSession.update(CaptureState.Running(config, enc.codecName, audioStatus, receiverLabel()))
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        getSystemService(DisplayManager::class.java).registerDisplayListener(displayListener, mainHandler)
      }
      mainHandler.postDelayed(statsLogger, 1_000)
    } catch (e: Exception) {
      Log.e(TAG, "Yakalama baslatilamadi", e)
      fail(e.message)
    }
  }

  private fun startMessage(config: EncoderConfig) =
    ControlMessage.Start(config.width, config.height, config.fps, config.bitrate, audio = audio != null)

  private fun createEncoder(config: EncoderConfig, snd: StreamSender?): VideoEncoder = VideoEncoder(
    config,
    onFrame = {
      if (it.type == MediaFrameType.VIDEO_FRAME) encodeLatency.add(System.nanoTime() / 1_000 - it.ptsUs)
      CaptureSession.stats.record(it)
      snd?.send(it)
    },
    onError = { e -> mainHandler.post { if (encoder != null) fail("Kodlayici hatasi: ${e.message}") } },
  )

  /** Boyut bildirimi dondurme animasyonu sirasinda art arda gelebilir; son deger kisa sure beklenip uygulanir. */
  private fun onContentSize(width: Int, height: Int) {
    if (width <= 0 || height <= 0) return
    pendingSize = width to height
    mainHandler.removeCallbacks(applyResize)
    mainHandler.postDelayed(applyResize, RESIZE_DEBOUNCE_MS)
  }

  /**
   * Yakalanan icerigin boyutu degisti (ekran dondu): kodlayici yeni boyutla yeniden kurulur. Yeni
   * kodlayicinin ilk ciktisi yeni SPS/PPS + anahtar karedir; alici goruntuyu buna gore yeniden kurar
   * (docs/protokol.md bolum 6.2). Ses ve baglanti kesilmez.
   */
  private fun reconfigure(width: Int, height: Int) {
    val old = encoder ?: return
    val vd = virtualDisplay ?: return
    val config = EncoderConfig.forDisplay(width, height)
    if (config.width == old.config.width && config.height == old.config.height) return
    val startedNs = System.nanoTime()
    try {
      // Once eski kodlayici biter: yeni yapilandirmadan sonra eski boyutta kare gonderilmesin
      vd.surface = null
      old.release()
      val enc = createEncoder(config, sender)
      encoder = enc
      enc.start()
      if (bitrateScale < 1f) enc.setBitrate((config.bitrate * bitrateScale).toInt())
      sender?.updateSession(startMessage(config))
      vd.resize(config.width, config.height, resources.displayMetrics.densityDpi)
      vd.surface = enc.inputSurface
      (CaptureSession.state.value as? CaptureState.Running)?.let { CaptureSession.update(it.copy(config = config)) }
      Log.i(TAG, "Ekran boyutu degisti: ${old.config.width}x${old.config.height} -> ${config.width}x${config.height} " +
        "(${(System.nanoTime() - startedNs) / 1_000_000} ms)")
    } catch (e: Exception) {
      Log.e(TAG, "Ekran dondukten sonra kodlayici kurulamadi", e)
      fail(e.message)
    }
  }

  /**
   * Ses istege bagli: izin yoksa veya cihaz desteklemiyorsa yalnizca goruntu gonderilir.
   * @return arayuzde gosterilecek durum
   */
  private fun startAudio(mp: MediaProjection, snd: StreamSender?): AudioStatus {
    if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
      Log.i(TAG, "Ses kapali: RECORD_AUDIO izni yok")
      return AudioStatus.NO_PERMISSION
    }
    return try {
      val capture = AudioCapture(
        mp,
        onFrame = { snd?.send(it) },
        onError = { e -> mainHandler.post { onAudioError(e) } },
      )
      audio = capture
      capture.start()
      AudioStatus.ON
    } catch (e: Exception) {
      Log.e(TAG, "Ses baslatilamadi", e)
      AudioStatus.ERROR
    }
  }

  /** Ses yansitma surerken bozuldu: goruntu devam eder, arayuz sesin kapandigini gosterir. */
  private fun onAudioError(e: Exception) {
    Log.e(TAG, "Ses hatasi, ses kapatiliyor", e)
    stopAudio()
    (CaptureSession.state.value as? CaptureState.Running)?.let { CaptureSession.update(it.copy(audio = AudioStatus.ERROR)) }
  }

  private fun stopAudio() {
    audio?.release()
    audio = null
  }

  private fun stopCapture() {
    mainHandler.removeCallbacks(statsLogger)
    mainHandler.removeCallbacks(applyResize)
    mainHandler.removeCallbacks(showAdvice)
    adviceScheduled = false
    pendingSize = null
    getSystemService(DisplayManager::class.java).unregisterDisplayListener(displayListener)
    stopAudio()
    CaptureSession.activeSender = null
    sender?.close()
    sender = null
    CaptureSession.updateLink(null)
    virtualDisplay?.release()
    virtualDisplay = null
    encoder?.release()
    encoder = null
    // Once alan bosaltilir: onStop geri cagrisi "sistem durdurdu" sanilmasin
    val mp = projection
    projection = null
    mp?.stop()
  }

  /**
   * Anahtar kare ister. Ekran durgunsa kodlayiciya ~1 sn sonra hic kare gelmedigi olculdu
   * (docs/test-sonuclari/2026-12-09-faz3-adim2-ekran-yakalama.md); yuzeyi ayirip yeniden
   * baglamak VirtualDisplay'e yeni bir kare cizdirir.
   */
  private fun forceKeyframe() {
    val enc = encoder ?: return
    val vd = virtualDisplay ?: return
    enc.requestKeyframe()
    vd.surface = null
    vd.surface = enc.inputSurface
  }

  /** Baska cihaz yansitmayi devraldi: yakalama tamamen durur, yeniden baglanma yalnizca kullanicidan. */
  private fun onReplaced(by: String) {
    Log.i(TAG, "Yansitma baska cihaz tarafindan devralindi; yakalama durduruluyor")
    val name = by.replace(Regex("\\s+"), " ").trim().take(MAX_PEER_NAME_CHARS)
    notifyStopped(getString(R.string.capture_state_replaced, name))
    finish(CaptureState.Replaced(name))
  }

  private fun fail(message: String?) {
    Log.e(TAG, "Yansitma hatasi: $message")
    stopWith(StopReason.ERROR, message)
  }

  /** Kullanici istemeden durma: neden ekranda ve (uygulama arka plandaysa gorulsun diye) bildirimde anlatilir. */
  private fun stopWith(reason: StopReason, detail: String? = null) {
    Log.i(TAG, "Yansitma durdu: $reason ${detail.orEmpty()}")
    val receiver = receiverLabel()
    if (reason == StopReason.NOT_PAIRED) forgetReceiver()
    notifyStopped(StatusTexts.stopped(this, reason, receiver, detail))
    finish(CaptureState.Stopped(reason, receiver, detail))
  }

  private fun finish(state: CaptureState) {
    stopCapture()
    CaptureSession.update(state)
    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  private fun isScreenLocked(): Boolean =
    getSystemService(KeyguardManager::class.java).isKeyguardLocked || !getSystemService(PowerManager::class.java).isInteractive

  /** TV'nin adi; elle yazilmis adreste (debug) adres. */
  private fun receiverLabel(): String =
    receiverName?.trim()?.ifEmpty { null } ?: target.substringBefore('#').trim().ifEmpty { getString(R.string.receiver_unknown) }

  /** Fiziksel ekran boyutu (piksel), mevcut yonelimde. */
  private fun displaySize(): Pair<Int, Int> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val bounds = getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
      bounds.width() to bounds.height()
    } else {
      @Suppress("DEPRECATION")
      val metrics = android.util.DisplayMetrics().also {
        getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(it)
      }
      metrics.widthPixels to metrics.heightPixels
    }

  private fun startInForeground() {
    val nm = getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(
      NotificationChannel(CHANNEL_ID, getString(R.string.capture_channel_name), NotificationManager.IMPORTANCE_LOW),
    )
    ServiceCompat.startForeground(
      this, NOTIFICATION_ID, captureNotification(getString(R.string.link_connecting)),
      ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
    )
  }

  private fun openAppIntent() = PendingIntent.getActivity(
    this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
  )

  private fun captureNotification(text: String): Notification {
    val stop = PendingIntent.getService(
      this, 1, Intent(this, ScreenCaptureService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
    )
    return NotificationCompat.Builder(this, CHANNEL_ID)
      // Gecici sistem simgesi; FAZ 9'da uygulamanin kendi simgesiyle degisecek
      .setSmallIcon(android.R.drawable.presence_video_online)
      .setContentTitle(getString(R.string.capture_notification_title, receiverLabel()))
      .setContentText(text)
      .setStyle(NotificationCompat.BigTextStyle().bigText(text))
      .setContentIntent(openAppIntent())
      .addAction(0, getString(R.string.capture_stop), stop)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .build()
  }

  /** Surekli bildirimi baglanti durumuna gore yeniler (yalnizca metin degisince). */
  private fun updateNotification() {
    val link = CaptureSession.link.value ?: return
    val text = StatusTexts.link(this, link)
    if (text == shownNotification) return
    shownNotification = text
    getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, captureNotification(text))
  }

  private fun notifyStopped(text: String) {
    val notification = NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(android.R.drawable.presence_video_online)
      .setContentTitle(getString(R.string.stopped_notification_title))
      .setContentText(text)
      .setStyle(NotificationCompat.BigTextStyle().bigText(text))
      .setContentIntent(openAppIntent())
      .setAutoCancel(true)
      .build()
    getSystemService(NotificationManager::class.java).notify(STOPPED_NOTIFICATION_ID, notification)
  }

  companion object {
    private const val TAG = "ScreenCapture"
    private const val LATENCY_LOG_EVERY_S = 5
    private const val RESIZE_DEBOUNCE_MS = 100L
    private const val CHANNEL_ID = "capture"
    private const val NOTIFICATION_ID = 1
    private const val STOPPED_NOTIFICATION_ID = 2
    /** Bu kadar sure baglanti kurulamazsa ayrintili yardim metni gosterilir. */
    private const val ADVICE_AFTER_MS = 15_000L
    private const val ACTION_START = "com.ekranyansitma.sender.capture.START"
    private const val ACTION_STOP = "com.ekranyansitma.sender.capture.STOP"
    private const val MAX_PEER_NAME_CHARS = 40
    private const val EXTRA_RESULT_CODE = "resultCode"
    private const val EXTRA_DATA = "data"
    private const val EXTRA_TARGET = "target"
    private const val EXTRA_RECEIVER_NAME = "receiverName"
    private const val EXTRA_RECEIVER_ID = "receiverId"

    /**
     * [data]: MediaProjectionManager.createScreenCaptureIntent() sonucunun Intent'i. Her oturum icin yeni izin gerekir.
     * [target]: alici adresi; bossa yalnizca kodlanir, gonderilmez.
     * [receiverName]/[receiverId]: TV kesif listesinden secildiyse adi ve mDNS kimligi (kayit icin).
     */
    fun start(context: Context, resultCode: Int, data: Intent, target: String, receiverName: String? = null, receiverId: String? = null) {
      val intent = Intent(context, ScreenCaptureService::class.java)
        .setAction(ACTION_START)
        .putExtra(EXTRA_RESULT_CODE, resultCode)
        .putExtra(EXTRA_DATA, data)
        .putExtra(EXTRA_TARGET, target)
        .putExtra(EXTRA_RECEIVER_NAME, receiverName)
        .putExtra(EXTRA_RECEIVER_ID, receiverId)
      ContextCompat.startForegroundService(context, intent)
    }

    fun stop(context: Context) {
      context.startService(Intent(context, ScreenCaptureService::class.java).setAction(ACTION_STOP))
    }
  }
}
