package com.ekranyansitma.receiver.stream

import android.util.Log
import android.view.Surface
import com.ekranyansitma.protocol.ClockSample
import com.ekranyansitma.protocol.ControlMessage.PlaybackMode
import com.ekranyansitma.protocol.LatencyStats
import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

/**
 * Baglantidan gelen kareleri, ekran yuzeyi hazir oldugunda kod cozucuye iletir.
 * Yuzey sonradan hazir olursa son yapilandirma (SPS/PPS) saklandigi icin yeniden baslatilabilir.
 */
class ReceiverController(
  /** Ag, ping ve kod cozucu zamanlari ayni monotonik saatte (CLOCK_MONOTONIC). */
  private val nowUs: () -> Long = { System.nanoTime() / 1_000 },
) : StreamReceiver.Listener, VideoDecoder.Listener, AudioPlayer.Listener {

  data class State(
    val peer: String? = null,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val lastError: String? = null,
    /** Son raporlama araligindaki uctan uca gecikme (ms); saat farki bilinmeden `null`. */
    val latencyMedianMs: Double? = null,
    val latencyP95Ms: Double? = null,
    /** Ses gecikmesi medyani (ms): yakalama -> hoparlor; ses yoksa `null`. */
    val audioLatencyMedianMs: Double? = null,
    /** Gondericinin bildirdigi oynatma modu; bildirmediyse `null` (Film uygulanir). */
    val playbackMode: PlaybackMode? = null,
    /** Bu cihazin goruntu kod cozucusu calismiyor (ses surebilir); ilk kare cizilince kalkar. */
    val videoError: Boolean = false,
  )

  /** Kod cozucu kare attiginda cagrilir; arayuz bunu `StreamReceiver.requestKeyframe`'e baglar. */
  @Volatile var keyframeRequester: () -> Unit = {}

  /** Gonderici ayrildi; parametre son IP adresi (bkz. [TdlsCleaner]). */
  @Volatile var onPeerGone: (String) -> Unit = {}

  private val latency = LatencyMeter()
  @Volatile private var lastReportUs = 0L
  private val clockSamples = AtomicLong()
  /** Yalnizca kod cozucunun cikti is parcacigindan kullanilir. */
  private var consecutiveLateSkips = 0
  private val displayedFrames = AtomicLong()

  /** Ses goruntuden bagimsiz: kod cozucusu ayri, kilidi ayri (biri digerini bekletmesin). */
  private val audioLock = Any()
  @Volatile private var audio: AudioPlayer? = null
  private var audioMuted = false

  /**
   * Film modunda (varsayilan) goruntu kareleri sesin hedef gecikmesine gore bekletilir; Oyun/sunum
   * modunda hemen kod cozucuye gider (docs/protokol.md bolum 8, soru 3).
   */
  @Volatile private var playbackMode = PlaybackMode.FILM
  /** Kod cozucuye verilis -> ekranda gosterim suresi (kayan ortalama, µs); Film modu bunu dusurur. */
  private val videoPathUs = AtomicLong(DEFAULT_VIDEO_PATH_US)
  private val submitTimes = ConcurrentHashMap<Long, Long>()
  private val delayer = FrameDelayer(dueUs = ::videoDueUs, sink = ::deliverVideo)
  private val audioInterval = LatencyStats()
  private val audioSession = LatencyStats()
  /** Ses parcasinin aliciya varis ani − yakalama ani (yakalama + kodlama + ag). */
  private val audioArrival = LatencyStats()

  private val lock = Any()
  private var surface: Surface? = null
  private var decoder: VideoDecoder? = null
  private var lastConfig: MediaFrame? = null
  private val rendered = AtomicLong()
  private val decoderRetry = DecoderRetry(DECODER_RETRY_US)

  /** TV'de kisa sure gosterilen "[ad] baglandi" bildirimi; [id] her yeni bildirimde artar. */
  data class Notice(val deviceName: String, val id: Long)

  private val _notice = MutableStateFlow<Notice?>(null)
  val notice: StateFlow<Notice?> = _notice.asStateFlow()

  /** TV'de kisa sure gosterilen oynatma modu bilgisi (baglaninca ve mod degisince). */
  data class ModeNotice(val mode: PlaybackMode, val id: Long)

  private val _modeNotice = MutableStateFlow<ModeNotice?>(null)
  val modeNotice: StateFlow<ModeNotice?> = _modeNotice.asStateFlow()

  /** Bu kontrol baglantisinda bildirilen son mod; ayni mod yeniden gelirse bilgi tekrarlanmaz. */
  @Volatile private var announcedMode: PlaybackMode? = null

  private val _state = MutableStateFlow(State())
  val state: StateFlow<State> = _state.asStateFlow()

  val renderedFrames: Long
    get() = rendered.get()

  fun attachSurface(newSurface: Surface) {
    val restarted = synchronized(lock) {
      surface = newSurface
      lastConfig?.let { startDecoder(it) } != null
    }
    // Yeni kod cozucu anahtar kare gelmeden cizemez; gonderici duragan ekranda hic kare uretmez (olculdu,
    // 24 Aralik 2026: TV'de ana ekrana cikip donunce veya ekran koruyucudan cikinca 40+ sn siyah ekran).
    // Cagri arayuz is parcacigindan gelir; ag islemi orada yapilamaz.
    if (restarted) thread(name = "ReceiverController-keyframe") { keyframeRequester() }
  }

  fun detachSurface() {
    synchronized(lock) {
      decoder?.release()
      decoder = null
      surface = null
    }
  }

  fun release() {
    delayer.close()
    detachSurface()
    stopAudio()
  }

  /** Uygulama arka plana gecince ses hemen kisilir, one donunce acilir. */
  fun setInBackground(background: Boolean) {
    synchronized(audioLock) {
      audioMuted = background
      audio?.let {
        it.muted = background
        Log.i(TAG, if (background) "Arka planda: ses kisildi" else "On planda: ses acildi")
      }
    }
  }

  private fun stopAudio() {
    synchronized(audioLock) {
      audio?.release()
      audio = null
    }
  }

  override fun onConnected(peer: String) {
    Log.i(TAG, "Gonderici baglandi: $peer")
    latency.resetMeasurements()
    audioInterval.reset()
    audioSession.reset()
    audioArrival.reset()
    lastReportUs = nowUs()
    _state.update { State(peer = peer) }
  }

  override fun onFrame(frame: MediaFrame) {
    if (frame.type == MediaFrameType.AUDIO_CONFIG || frame.type == MediaFrameType.AUDIO_FRAME) {
      if (frame.type == MediaFrameType.AUDIO_FRAME) {
        latency.clockSample()?.let { audioArrival.add(nowUs() - (frame.ptsUs - it.offsetUs)) }
      }
      synchronized(audioLock) {
        if (frame.type == MediaFrameType.AUDIO_CONFIG && audio == null) audio = AudioPlayer(this).also { it.muted = audioMuted }
        audio?.submit(frame)
      }
      return
    }
    if (frame.type == MediaFrameType.VIDEO_FRAME) latency.onFrameArrived(frame.ptsUs, nowUs())
    delayer.submit(frame)
  }

  /** Film modunda karenin kod cozucuye verilecegi an; `null` = hemen. */
  private fun videoDueUs(frame: MediaFrame): Long? {
    if (frame.type != MediaFrameType.VIDEO_FRAME) return null
    val delay = expectedVideoDelayUs()
    if (delay == 0L) return null
    val clock = latency.clockSample() ?: return null
    return frame.ptsUs - clock.offsetUs + delay - videoPathUs.get()
  }

  /** Karenin yakalamadan ekrana hedef suresi: Film modunda sesin hedefi, aksi halde 0 (en kisa). */
  private fun expectedVideoDelayUs(): Long =
    if (playbackMode == PlaybackMode.FILM) audio?.playoutTargetUs ?: 0L else 0L

  private fun deliverVideo(frame: MediaFrame) {
    if (frame.type == MediaFrameType.VIDEO_FRAME) {
      if (submitTimes.size > MAX_TRACKED_SUBMITS) submitTimes.clear()
      submitTimes[frame.ptsUs] = nowUs()
    }
    synchronized(lock) {
      if (frame.type == MediaFrameType.VIDEO_CONFIG) {
        lastConfig = frame
        startDecoder(frame)
      } else {
        retryDecoderIfDue()
        decoder?.submit(frame)
      }
    }
  }

  /** Kod cozucu hata verdiyse [DECODER_RETRY_US]'de bir yeniden acmayi dener; [lock] tutulurken cagrilir. */
  private fun retryDecoderIfDue() {
    val config = lastConfig ?: return
    if (!decoderRetry.shouldRetry(nowUs())) return
    Log.i(TAG, "Goruntu kod cozucusu yeniden deneniyor")
    startDecoder(config)
    if (decoder != null) keyframeRequester()
  }

  /** [VideoDecoder.submit] icinden, yani [lock] tutulurken cagrilir. */
  override fun onDecoderFailed() {
    decoder = null
    decoderRetry.onFailed(nowUs())
    _state.update { it.copy(videoError = true) }
  }

  override fun onDisconnected(reason: String?) {
    Log.i(TAG, "Gonderici ayrildi: ${reason ?: "normal kapanis"}")
    latency.sessionReport()?.let { Log.i(LATENCY_TAG, "OTURUM OZETI: ${it.format()}") }
    audioSession.summary()?.let { Log.i(LATENCY_TAG, "OTURUM OZETI SES: ${it.format()}") }
    stopAudio()
    delayer.clear()
    synchronized(lock) {
      decoder?.release()
      decoder = null
      lastConfig = null
      decoderRetry.reset()
    }
    _state.value.peer?.let(onPeerGone)
    _state.update { State(lastError = reason) }
  }

  override fun onVideoSizeChanged(width: Int, height: Int) {
    _state.update { it.copy(videoWidth = width, videoHeight = height) }
  }

  override fun onFrameRendered(ptsUs: Long, handoffNs: Long) {
    rendered.incrementAndGet()
    if (_state.value.videoError) _state.update { it.copy(videoError = false) }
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
    // Film modunda kare zaten bilerek bekletildi; gec sayilmasi hedefin otesinden baslar
    val lateness = nowUs() - (ptsUs - clock.offsetUs) - expectedVideoDelayUs()
    if (lateness > MAX_LATENESS_US && consecutiveLateSkips < MAX_CONSECUTIVE_LATE_SKIPS) {
      consecutiveLateSkips++
      latency.onFrameSkippedLate(ptsUs)
      return false
    }
    consecutiveLateSkips = 0
    return true
  }

  override fun onPlaybackModeChanged(mode: PlaybackMode) {
    Log.i(TAG, "Oynatma modu: $mode")
    playbackMode = mode
    if (announcedMode != mode) {
      announcedMode = mode
      _modeNotice.update { ModeNotice(mode, (it?.id ?: 0) + 1) }
    }
    delayer.wake()
    _state.update { it.copy(playbackMode = mode) }
  }

  override fun onControlConnected(deviceName: String, announce: Boolean) {
    latency.resetClock()
    clockSamples.set(0)
    announcedMode = null
    if (announce) _notice.update { Notice(deviceName, (it?.id ?: 0) + 1) }
  }

  override fun onClockSample(sample: ClockSample) {
    latency.onClockSample(sample)
    if (clockSamples.incrementAndGet() == 1L) {
      Log.i(LATENCY_TAG, "Ilk saat ornegi: fark=${sample.offsetUs} µs rtt=${sample.roundTripUs} µs")
    }
    reportIfDue()
  }

  override fun onFrameDisplayed(ptsUs: Long, displayNs: Long, estimated: Boolean) {
    latency.onFrameDisplayed(ptsUs, displayNs / 1_000, estimated)
    submitTimes.remove(ptsUs)?.let { submitted ->
      val sample = displayNs / 1_000 - submitted
      if (sample in 0..MAX_VIDEO_PATH_US) videoPathUs.getAndUpdate { it + (sample - it) / 16 }
    }
    displayedFrames.incrementAndGet()
  }

  /**
   * [REPORT_INTERVAL_US]'de bir gecikme raporu. Saat olcumunden (saniyede bir ping) cagrilir, goruntu karesinden
   * DEGIL: ekran duraganken kare gelmez, rapor dakikalarca gecikir ve eski goruntu olcumleri uzun bir araligin
   * ses olcumleriyle karsilastirilip olmayan bir ses-goruntu farki gosterirdi (19 Aralik 2026).
   * Aralik her zaman alicinin kendi saatiyle olculur (cihazin bildirdigi zamana guvenilmez).
   */
  private fun reportIfDue() {
    val now = nowUs()
    if (now - lastReportUs < REPORT_INTERVAL_US) return
    lastReportUs = now
    val report = latency.takeIntervalReport()
    val audioSummary = audioInterval.summary()
    audioInterval.reset()
    val arrival = audioArrival.summary()
    audioArrival.reset()
    if (report == null && audioSummary == null) return
    report?.let { Log.i(LATENCY_TAG, it.format()) }
    if (audioSummary != null) {
      val stats = synchronized(audioLock) { audio?.stats() }
      Log.i(LATENCY_TAG, "mod=$playbackMode ses ${audioSummary.format()} | goruntu yolu=${videoPathUs.get() / 1000} ms bekleyen=${delayer.pending()}" +
        (report?.let { " | A/V farki (ses - goruntu, medyan) ${LatencyStats.ms(audioSummary.medianUs - it.total.medianUs)} ms" } ?: " | goruntu duragan") +
        (arrival?.let { " | ses varis medyan=${LatencyStats.ms(it.medianUs)} p95=${LatencyStats.ms(it.p95Us)} ms" } ?: "") +
        (stats?.let {
          " | hedef=${it.targetMs} ms ses-donanimi=${it.outputPathMs} ms tampon=${it.bufferedMs} ms cozucude=${it.codecPending}" +
            " kesinti=${it.underruns} sessizlik=${it.silenceMs} ms kirpilan=${it.trimmedMs} ms atilan=${it.droppedChunks} takilma-payi=${it.stallReserveMs} ms kod-cozucu-sapmasi=${it.codecPtsDriftMs} ms"
        } ?: ""))
    }
    _state.update {
      it.copy(
        latencyMedianMs = report?.let { r -> r.total.medianUs / 1000.0 },
        latencyP95Ms = report?.let { r -> r.total.p95Us / 1000.0 },
        audioLatencyMedianMs = audioSummary?.let { a -> a.medianUs / 1000.0 },
      )
    }
  }

  /** Gecikme = hoparlore cikis ani − gondericide yakalama ani (goruntuyle ayni saat farki kullanilir). */
  override fun onAudioScheduled(ptsUs: Long, playUs: Long) {
    val clock = latency.clockSample() ?: return
    val value = playUs - (ptsUs - clock.offsetUs)
    audioInterval.add(value)
    audioSession.add(value)
  }

  override fun localCaptureUs(ptsUs: Long): Long? = latency.clockSample()?.let { ptsUs - it.offsetUs }

  override fun onAudioOnset(playUs: Long) {
    val clock = latency.clockSample() ?: return
    Log.i(LATENCY_TAG, "SES BASI gonderici saatinde=${playUs + clock.offsetUs} rtt=${clock.roundTripUs}")
  }

  override fun onKeyframeNeeded() {
    keyframeRequester()
  }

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
    private const val DEFAULT_VIDEO_PATH_US = 30_000L
    private const val MAX_VIDEO_PATH_US = 500_000L
    private const val MAX_TRACKED_SUBMITS = 600
    private const val DECODER_RETRY_US = 2_000_000L
  }
}
