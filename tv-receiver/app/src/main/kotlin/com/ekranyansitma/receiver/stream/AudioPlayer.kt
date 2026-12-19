package com.ekranyansitma.receiver.stream

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTimestamp
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaFormat
import android.util.Log
import java.nio.ByteOrder
import kotlin.math.abs
import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameType
import kotlin.concurrent.thread

/**
 * Gondericiden gelen Opus sesini cozer ve dusuk gecikmeli AudioTrack ile calar.
 * Protokol v1'de ses bicimi sabit: Opus, 48 kHz, stereo (docs/protokol.md bolum 6.1).
 *
 * Her parca, yakalama anindan sabit bir hedef sure sonra hoparlore cikacak sekilde yazilir
 * ([PlayoutScheduler]): erken kalirsa onune sessizlik eklenir, cok gec kalirsa basi kirpilir. Boylece
 * ag dalgalanmasi kesintiye, ag takilmasi kalici gecikmeye donusmez; iki cihazin ses saatlerinin
 * hafif farkli hizi da ayni yolla telafi edilir.
 *
 * [submit] tek bir is parcacigindan (ag) cagrilmalidir. Cikti ayri bir is parcaciginda calinir.
 */
class AudioPlayer(private val listener: Listener) {

  interface Listener {
    /** Gondericinin [ptsUs] anini alicinin saatine cevirir; saat farki henuz bilinmiyorsa null. */
    fun localCaptureUs(ptsUs: Long): Long?

    /**
     * [ptsUs]'li parcanin hoparlore cikacagi tahmini an, System.nanoTime saatinde µs.
     * AudioTrack'in zaman damgasindan hesaplanir; donanim cikis gecikmesi dahildir.
     */
    fun onAudioScheduled(ptsUs: Long, playUs: Long)

    /**
     * Uzun sessizlikten sonra ses basladi; ilk yuksek ornegin hoparlore cikis ani (µs, nanoTime).
     * Test sinyaliyle uctan uca ses gecikmesini pts'den bagimsiz olcmek icin.
     */
    fun onAudioOnset(playUs: Long) {}
  }

  /**
   * [codecPending]: kod cozucuye girmis ama henuz AudioTrack'e yazilmamis parca sayisi.
   * [underruns]: zamanlama basladiktan sonraki kesintiler (bkz. [underrunBaseline]).
   * [targetMs]: yakalamadan hoparlore hedef sure; [outputPathMs]: cihazin ses donanimi gecikmesi.
   * [silenceMs]/[trimmedMs]: baslangictan beri eklenen sessizlik / kirpilan ses.
   * [stallReserveMs]: hedefe eklenen takilma payi (bkz. [PlayoutScheduler]).
   * [codecPtsDriftMs]: kod cozucunun urettigi pts'nin gercek yakalama zamanindan sapmasi (bkz. [InputPtsQueue]).
   */
  data class Stats(
    val underruns: Int,
    val droppedChunks: Long,
    val bufferedMs: Int,
    val codecPending: Long,
    val targetMs: Int,
    val outputPathMs: Int?,
    val silenceMs: Long,
    val trimmedMs: Long,
    val stallReserveMs: Int,
    val codecPtsDriftMs: Long,
  )

  private var codec: MediaCodec? = null
  private var track: AudioTrack? = null
  private var output: Thread? = null

  @Volatile private var running = false
  @Volatile private var dropped = 0L
  @Volatile private var framesWritten = 0L
  @Volatile private var chunksIn = 0L
  @Volatile private var chunksOut = 0L
  @Volatile private var silenceFrames = 0L
  /**
   * AudioTrack, ilk ses gelmeden de calar ve bos gecen her donemi kesinti sayar. Duyulabilir
   * kesintiler zamanlama basladiktan sonrakilerdir; o andaki sayac buraya alinir.
   */
  @Volatile private var underrunBaseline = -1
  @Volatile private var trimmedFrames = 0L
  private var quietFrames = 0L
  private val scheduler = PlayoutScheduler(SAMPLE_RATE)
  private val inputPts = InputPtsQueue()
  private val zeros = ByteArray((PlayoutScheduler.MAX_SILENCE_US * SAMPLE_RATE / 1_000_000L).toInt() * BYTES_PER_FRAME)

  /**
   * Sesi kisar; calma ve zamanlama surer, boylece geri acilinca senkron bozulmaz. Uygulama arka plandayken
   * kullanilir (TV kalite maddesi TV-NP).
   */
  var muted = false
    set(value) {
      field = value
      track?.setVolume(if (value) 0f else 1f)
    }

  /** Yakalamadan hoparlore hedef sure (µs); henuz belirlenmediyse 0. Goruntu senkronu icin. */
  val playoutTargetUs: Long
    get() = scheduler.targetUs

  fun submit(frame: MediaFrame) {
    when (frame.type) {
      MediaFrameType.AUDIO_CONFIG -> {
        configure()
        queue(frame, MediaCodec.BUFFER_FLAG_CODEC_CONFIG)
      }
      MediaFrameType.AUDIO_FRAME -> queue(frame, 0)
      else -> Unit
    }
  }

  fun stats(): Stats? {
    val t = track ?: return null
    val buffered = (framesWritten - (t.playbackHeadPosition.toLong() and 0xFFFFFFFFL)).coerceAtLeast(0)
    return Stats(
      underruns = if (underrunBaseline < 0) 0 else t.underrunCount - underrunBaseline,
      droppedChunks = dropped,
      bufferedMs = (buffered * 1000 / SAMPLE_RATE).toInt(),
      codecPending = chunksIn - chunksOut,
      targetMs = (scheduler.targetUs / 1000).toInt(),
      outputPathMs = scheduler.outputPathUs()?.let { (it / 1000).toInt() },
      silenceMs = silenceFrames * 1000 / SAMPLE_RATE,
      trimmedMs = trimmedFrames * 1000 / SAMPLE_RATE,
      stallReserveMs = scheduler.stallReserveMs,
      codecPtsDriftMs = inputPts.codecDriftUs / 1000,
    )
  }

  fun release() {
    running = false
    output?.join(JOIN_TIMEOUT_MS)
    output = null
    codec?.let {
      runCatching { it.stop() }
      it.release()
    }
    codec = null
    track?.let {
      runCatching { it.stop() }
      it.release()
    }
    track = null
  }

  private fun configure() {
    release()
    val c = MediaCodec.createDecoderByType(MIME)
    c.configure(MediaFormat.createAudioFormat(MIME, SAMPLE_RATE, CHANNELS), null, null, 0)
    c.start()
    val minBuffer = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
    val t = AudioTrack.Builder()
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
          .build(),
      )
      .setAudioFormat(
        AudioFormat.Builder()
          .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
          .setSampleRate(SAMPLE_RATE)
          .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
          .build(),
      )
      .setTransferMode(AudioTrack.MODE_STREAM)
      .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
      // Gecikmeyi tampon boyu degil [PlayoutScheduler] belirler; tampon yalnizca hedefi tasiyacak kadar buyuk.
      .setBufferSizeInBytes(maxOf(minBuffer, TRACK_BUFFER_BYTES))
      .build()
    if (muted) t.setVolume(0f)
    t.play()
    scheduler.trackCapacityUs = t.bufferSizeInFrames * 1_000_000L / SAMPLE_RATE
    Log.i(TAG, "Ses basladi: ${c.name}, AudioTrack tamponu ${t.bufferSizeInFrames * 1000 / SAMPLE_RATE} ms (kapasite ${t.bufferCapacityInFrames * 1000 / SAMPLE_RATE} ms), " +
      "dusuk-gecikme=${t.performanceMode == AudioTrack.PERFORMANCE_MODE_LOW_LATENCY}")
    codec = c
    track = t
    dropped = 0
    framesWritten = 0
    silenceFrames = 0
    trimmedFrames = 0
    underrunBaseline = -1
    scheduler.reset()
    chunksIn = 0
    chunksOut = 0
    inputPts.clear()
    running = true
    output = thread(name = "AudioPlayerOutput") { drain(c, t) }
  }

  private fun queue(frame: MediaFrame, flags: Int) {
    val c = codec ?: return
    val index = c.dequeueInputBuffer(INPUT_TIMEOUT_US)
    if (index < 0) {
      dropped++
      return
    }
    val buffer = c.getInputBuffer(index) ?: return
    buffer.clear()
    buffer.put(frame.payload)
    if (flags == 0) {
      inputPts.add(frame.ptsUs)
      chunksIn++
    }
    c.queueInputBuffer(index, 0, frame.payload.size, frame.ptsUs, flags)
  }

  private fun drain(c: MediaCodec, t: AudioTrack) {
    val info = MediaCodec.BufferInfo()
    val ts = AudioTimestamp()
    try {
      while (running) {
        val index = c.dequeueOutputBuffer(info, OUTPUT_TIMEOUT_US)
        if (index < 0) continue
        val buffer = c.getOutputBuffer(index)
        if (buffer != null && info.size > 0) {
          chunksOut++
          val chunkFrames = info.size / BYTES_PER_FRAME
          val ptsUs = inputPts.take(codecPtsUs = info.presentationTimeUs)
          val decision = schedule(t, ts, ptsUs, chunkFrames)
          if (decision.silenceFrames > 0) {
            t.write(zeros, 0, decision.silenceFrames * BYTES_PER_FRAME, AudioTrack.WRITE_BLOCKING)
            framesWritten += decision.silenceFrames
            silenceFrames += decision.silenceFrames
          }
          val trim = decision.trimFrames
          trimmedFrames += trim
          if (trim < chunkFrames) {
            val startFrame = framesWritten
            val onsetFrame = findOnset(buffer, info.offset, info.size)
            buffer.position(info.offset + trim * BYTES_PER_FRAME)
            buffer.limit(info.offset + info.size)
            val written = t.write(buffer, (chunkFrames - trim) * BYTES_PER_FRAME, AudioTrack.WRITE_BLOCKING)
            if (written > 0) framesWritten += written / BYTES_PER_FRAME
            if (t.getTimestamp(ts)) {
              // Kirpilmamis ilk ornegin cikis ani; pts parcanin 0. ornegine ait oldugu icin geri kaydirilir
              val playUs = ts.nanoTime / 1_000 + (startFrame - trim - ts.framePosition) * 1_000_000 / SAMPLE_RATE
              listener.onAudioScheduled(ptsUs, playUs)
              if (onsetFrame >= trim) listener.onAudioOnset(playUs + onsetFrame * 1_000_000L / SAMPLE_RATE)
            }
          }
        }
        c.releaseOutputBuffer(index, false)
      }
    } catch (e: IllegalStateException) {
      if (running) Log.e(TAG, "Ses cikti dongusu hatasi", e)
    }
  }

  private fun schedule(t: AudioTrack, ts: AudioTimestamp, ptsUs: Long, chunkFrames: Int): PlayoutScheduler.Decision {
    val capture = listener.localCaptureUs(ptsUs) ?: return PlayoutScheduler.Decision.WRITE
    if (!t.getTimestamp(ts)) return PlayoutScheduler.Decision.WRITE
    val now = System.nanoTime() / 1_000
    val head = t.playbackHeadPosition.toLong() and 0xFFFFFFFFL
    val bufferedUs = (framesWritten - head).coerceAtLeast(0) * 1_000_000 / SAMPLE_RATE
    val predicted = ts.nanoTime / 1_000 + (framesWritten - ts.framePosition) * 1_000_000 / SAMPLE_RATE
    val decision = scheduler.decide(capture, now, predicted, bufferedUs, chunkFrames)
    if (underrunBaseline < 0 && scheduler.targetUs > 0) underrunBaseline = t.underrunCount
    return decision
  }

  /** En az [ONSET_QUIET_FRAMES] sessizlikten sonraki ilk yuksek ornegin parca icindeki sirasi, yoksa -1. */
  private fun findOnset(buffer: java.nio.ByteBuffer, offset: Int, size: Int): Int {
    val pcm = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
    pcm.position(offset)
    pcm.limit(offset + size)
    val samples = pcm.asShortBuffer()
    var result = -1
    val frames = samples.remaining() / CHANNELS
    for (f in 0 until frames) {
      if (abs(samples.get(f * CHANNELS).toInt()) > ONSET_THRESHOLD) {
        if (quietFrames >= ONSET_QUIET_FRAMES && result < 0) result = f
        quietFrames = 0
      } else {
        quietFrames++
      }
    }
    return result
  }

  companion object {
    private const val TAG = "AudioPlayer"
    private const val MIME = MediaFormat.MIMETYPE_AUDIO_OPUS
    private const val SAMPLE_RATE = 48_000
    private const val ONSET_THRESHOLD = 4_000
    private const val ONSET_QUIET_FRAMES = SAMPLE_RATE / 5
    private const val CHANNELS = 2
    private const val BYTES_PER_FRAME = 2 * CHANNELS
    /** 1 sn: hedef + takilma payi + eklenen sessizlik tamponda beklemeden yer bulsun. Doluluk
     *  [PlayoutScheduler] hedefiyle belirlenir; buyuk tampon kendiliginden gecikme eklemez. */
    private const val TRACK_BUFFER_BYTES = SAMPLE_RATE * 1000 / 1000 * BYTES_PER_FRAME
    // Ag is parcacigindan cagrilir: uzun bekleme goruntuyu ve sonraki sesi geciktirir (10 Aralik 2026 olcumu)
    private const val INPUT_TIMEOUT_US = 5_000L
    private const val OUTPUT_TIMEOUT_US = 10_000L
    private const val JOIN_TIMEOUT_MS = 500L
  }
}
