package com.ekranyansitma.receiver.stream

import android.util.Log
import android.view.Surface
import com.ekranyansitma.protocol.ClockSample
import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

/**
 * Baglantidan gelen kareleri, ekran yuzeyi hazir oldugunda kod cozucuye iletir.
 * Yuzey sonradan hazir olursa son yapilandirma (SPS/PPS) saklandigi icin yeniden baslatilabilir.
 */
class ReceiverController : StreamReceiver.Listener, VideoDecoder.Listener {

  data class State(
    val peer: String? = null,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val lastError: String? = null,
    /** Son raporlama araligindaki uctan uca gecikme (ms); saat farki bilinmeden `null`. */
    val latencyMedianMs: Double? = null,
    val latencyP95Ms: Double? = null,
  )

  /** Kod cozucu kare attiginda cagrilir; arayuz bunu `StreamReceiver.requestKeyframe`'e baglar. */
  @Volatile var keyframeRequester: () -> Unit = {}

  private val latency = LatencyMeter()
  @Volatile private var lastReportUs = 0L
  private val clockSamples = AtomicLong()
  /** Yalnizca kod cozucunun cikti is parcacigindan kullanilir. */
  private var consecutiveLateSkips = 0
  private val displayedFrames = AtomicLong()

  private val lock = Any()
  private var surface: Surface? = null
  private var decoder: VideoDecoder? = null
  private var lastConfig: MediaFrame? = null
  private val rendered = AtomicLong()

  private val _state = MutableStateFlow(State())
  val state: StateFlow<State> = _state.asStateFlow()

  val renderedFrames: Long
    get() = rendered.get()

  fun attachSurface(newSurface: Surface) {
    synchronized(lock) {
      surface = newSurface
      lastConfig?.let { startDecoder(it) }
    }
  }

  fun detachSurface() {
    synchronized(lock) {
      decoder?.release()
      decoder = null
      surface = null
    }
  }

  fun release() = detachSurface()

  override fun onConnected(peer: String) {
    Log.i(TAG, "Gonderici baglandi: $peer")
    latency.resetMeasurements()
    lastReportUs = nowUs()
    _state.update { State(peer = peer) }
  }

  override fun onFrame(frame: MediaFrame) {
    if (frame.type == MediaFrameType.VIDEO_FRAME) latency.onFrameArrived(frame.ptsUs, nowUs())
    synchronized(lock) {
      if (frame.type == MediaFrameType.VIDEO_CONFIG) {
        lastConfig = frame
        startDecoder(frame)
      } else {
        decoder?.submit(frame)
      }
    }
  }

  override fun onDisconnected(reason: String?) {
    Log.i(TAG, "Gonderici ayrildi: ${reason ?: "normal kapanis"}")
    latency.sessionReport()?.let { Log.i(LATENCY_TAG, "OTURUM OZETI: ${it.format()}") }
    synchronized(lock) {
      decoder?.release()
      decoder = null
      lastConfig = null
    }
    _state.update { State(lastError = reason) }
  }

  override fun onVideoSizeChanged(width: Int, height: Int) {
    _state.update { it.copy(videoWidth = width, videoHeight = height) }
  }

  override fun onFrameRendered(ptsUs: Long, handoffNs: Long) {
    rendered.incrementAndGet()
    latency.onFrameHandedOff(ptsUs, handoffNs / 1_000)
  }

  /**
   * Ag takilmasindan sonra biriken kareler gec gelir; bunlari cizmek goruntuyu "yavas cekim" gibi
   * geride oynatir. Yakalanalı [MAX_LATENESS_US]'den fazla olmus kareler cizilmez. Ag surekli
   * yavassa ekran donmasin diye art arda en fazla [MAX_CONSECUTIVE_LATE_SKIPS] kare atlanir.
   * Saat farki tahmini guvenilir degilse (RTT > [MAX_CLOCK_RTT_FOR_SKIP_US], hata RTT/2'ye kadar)
   * hic kare atlanmaz: kotu Wi-Fi'de RTT 800 ms'ye cikip tahminin ±400 ms saptigi olculdu.
   */
  override fun shouldRender(ptsUs: Long): Boolean {
    val clock = latency.clockSample() ?: return true
    if (clock.roundTripUs > MAX_CLOCK_RTT_FOR_SKIP_US) return true
    val lateness = nowUs() - (ptsUs - clock.offsetUs)
    if (lateness > MAX_LATENESS_US && consecutiveLateSkips < MAX_CONSECUTIVE_LATE_SKIPS) {
      consecutiveLateSkips++
      latency.onFrameSkippedLate(ptsUs)
      return false
    }
    consecutiveLateSkips = 0
    return true
  }

  override fun onControlConnected() {
    latency.resetClock()
    clockSamples.set(0)
  }

  override fun onClockSample(sample: ClockSample) {
    latency.onClockSample(sample)
    if (clockSamples.incrementAndGet() == 1L) {
      Log.i(LATENCY_TAG, "Ilk saat ornegi: fark=${sample.offsetUs} µs rtt=${sample.roundTripUs} µs")
    }
  }

  override fun onFrameDisplayed(ptsUs: Long, displayNs: Long, estimated: Boolean) {
    latency.onFrameDisplayed(ptsUs, displayNs / 1_000, estimated)
    displayedFrames.incrementAndGet()
    // Rapor araligi her zaman alicinin kendi saatiyle olculur (cihazin bildirdigi zamana guvenilmez)
    val now = nowUs()
    if (now - lastReportUs >= REPORT_INTERVAL_US) {
      lastReportUs = now
      val report = latency.takeIntervalReport()
      if (report == null) {
        Log.w(LATENCY_TAG, "Rapor yok: gosterilen kare=${displayedFrames.get()} saat ornegi=${clockSamples.get()}")
        return
      }
      Log.i(LATENCY_TAG, report.format())
      _state.update {
        it.copy(latencyMedianMs = report.total.medianUs / 1000.0, latencyP95Ms = report.total.p95Us / 1000.0)
      }
    }
  }

  override fun onKeyframeNeeded() {
    keyframeRequester()
  }

  /** Ag, ping ve kod cozucu zamanlari ayni monotonik saatte (CLOCK_MONOTONIC). */
  private fun nowUs() = System.nanoTime() / 1_000

  private fun startDecoder(config: MediaFrame) {
    val s = surface ?: return
    val d = decoder ?: VideoDecoder(s, this).also { decoder = it }
    d.submit(config)
  }

  companion object {
    private const val TAG = "ReceiverController"
    /** Gecikme raporlari bu etiketle yazilir: `adb logcat -s Latency` */
    private const val LATENCY_TAG = "Latency"
    private const val REPORT_INTERVAL_US = 5_000_000L
    private const val MAX_LATENESS_US = 300_000L
    private const val MAX_CONSECUTIVE_LATE_SKIPS = 30
    private const val MAX_CLOCK_RTT_FOR_SKIP_US = 100_000L
  }
}
