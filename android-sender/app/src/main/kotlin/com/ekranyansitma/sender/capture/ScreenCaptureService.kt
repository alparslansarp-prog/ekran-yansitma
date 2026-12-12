package com.ekranyansitma.sender.capture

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

  /**
   * Yakalama ani (pts) ile kodlayici cikisi arasindaki sure. pts, VirtualDisplay karesinin
   * System.nanoTime() tabanli zaman damgasidir; bu olcum hem kodlama suresini verir hem de
   * pts'nin gercekten bu saatte oldugunu dogrular (deger makul degilse alicidaki gecikme hesabi da yanlistir).
   */
  private val encodeLatency = LatencyStats()
  private var statsTicks = 0

  private val senderListener = object : StreamSender.Listener {
    override fun onStateChanged(state: StreamSender.State) {
      CaptureSession.updateLink(state)
      if (state is StreamSender.State.Connected) recordVerifiedConnection()
      if (state is StreamSender.State.Replaced) mainHandler.post { onReplaced(state.by) }
    }

    override fun onKeyframeNeeded() {
      mainHandler.post { forceKeyframe() }
    }

    override fun onVideoBitrateScale(scale: Float) {
      mainHandler.post {
        val enc = encoder ?: return@post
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
          startInForeground()
          target = intent.getStringExtra(EXTRA_TARGET).orEmpty()
          receiverName = intent.getStringExtra(EXTRA_RECEIVER_NAME)
          receiverId = intent.getStringExtra(EXTRA_RECEIVER_ID)
          startCapture(resultCode, data, target)
        }
      }
      ACTION_STOP -> stopSelf()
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
          Log.i(TAG, "Yakalama sistem tarafindan durduruldu")
          stopSelf()
        }
      }, mainHandler)

      val (width, height) = displaySize()
      val config = EncoderConfig.forDisplay(width, height)
      CaptureSession.stats.reset()
      // Gonderici kodlayicidan ONCE olusturulur ki ilk SPS/PPS kacmasin
      val snd = Transport.createSender(this, target, senderListener)
      sender = snd
      snd?.setPlaybackMode(CaptureSession.playbackMode.value)
      CaptureSession.activeSender = snd
      val enc = VideoEncoder(
        config,
        onFrame = {
          if (it.type == MediaFrameType.VIDEO_FRAME) encodeLatency.add(System.nanoTime() / 1_000 - it.ptsUs)
          CaptureSession.stats.record(it)
          snd?.send(it)
        },
        onError = { e -> mainHandler.post { fail("Kodlayici hatasi: ${e.message}") } },
      )
      encoder = enc
      enc.start()
      val audioStatus = startAudio(mp, snd)
      snd?.start(ControlMessage.Start(config.width, config.height, config.fps, config.bitrate, audio = audio != null))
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
      CaptureSession.update(CaptureState.Running(config, enc.codecName, audioStatus))
      mainHandler.postDelayed(statsLogger, 1_000)
    } catch (e: Exception) {
      Log.e(TAG, "Yakalama baslatilamadi", e)
      fail("Yakalama baslatilamadi: ${e.message}")
    }
  }

  /**
   * Ses istege bagli: izin yoksa veya cihaz desteklemiyorsa yalnizca goruntu gonderilir.
   * @return arayuzde gosterilecek durum
   */
  private fun startAudio(mp: MediaProjection, snd: StreamSender?): String {
    if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
      Log.i(TAG, "Ses kapali: RECORD_AUDIO izni yok")
      return getString(R.string.audio_off_permission)
    }
    return try {
      val capture = AudioCapture(
        mp,
        onFrame = { snd?.send(it) },
        onError = { e -> mainHandler.post { Log.e(TAG, "Ses hatasi, ses kapatiliyor", e); stopAudio() } },
      )
      audio = capture
      capture.start()
      getString(R.string.audio_on, capture.codecName)
    } catch (e: Exception) {
      Log.e(TAG, "Ses baslatilamadi", e)
      getString(R.string.audio_off_error, e.message.orEmpty())
    }
  }

  private fun stopAudio() {
    audio?.release()
    audio = null
  }

  private fun stopCapture() {
    mainHandler.removeCallbacks(statsLogger)
    stopAudio()
    CaptureSession.activeSender = null
    sender?.close()
    sender = null
    CaptureSession.updateLink(null)
    virtualDisplay?.release()
    virtualDisplay = null
    encoder?.release()
    encoder = null
    projection?.stop()
    projection = null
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
    stopCapture()
    CaptureSession.update(CaptureState.Replaced(by.replace(Regex("\\s+"), " ").trim().take(MAX_PEER_NAME_CHARS)))
    stopSelf()
  }

  private fun fail(message: String) {
    Log.e(TAG, message)
    stopCapture()
    CaptureSession.update(CaptureState.Failed(message))
    stopSelf()
  }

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
    val openApp = PendingIntent.getActivity(
      this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )
    val stop = PendingIntent.getService(
      this, 1, Intent(this, ScreenCaptureService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
    )
    val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
      // Gecici sistem simgesi; FAZ 9'da uygulamanin kendi simgesiyle degisecek
      .setSmallIcon(android.R.drawable.presence_video_online)
      .setContentTitle(getString(R.string.capture_notification_title))
      .setContentIntent(openApp)
      .addAction(0, getString(R.string.capture_stop), stop)
      .setOngoing(true)
      .build()
    ServiceCompat.startForeground(
      this, NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
    )
  }

  companion object {
    private const val TAG = "ScreenCapture"
    private const val LATENCY_LOG_EVERY_S = 5
    private const val CHANNEL_ID = "capture"
    private const val NOTIFICATION_ID = 1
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
