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
 * Gecikme birikmesine karsi: calma tamponunda [MAX_BUFFERED_MS]'den fazla ses birikirse yeni gelen
 * parca atilir (ag takilmasindan sonra gelen yigin boylece eritilir). Iki cihazin ses saatleri hafifce farkli hizda isler; bu olmazsa gecikme yavasca buyur.
 *
 * [submit] tek bir is parcacigindan (ag) cagrilmalidir. Cikti ayri bir is parcaciginda calinir.
 */
class AudioPlayer(private val listener: Listener) {

  interface Listener {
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

  /** [codecPending]: kod cozucuye girmis ama henuz AudioTrack'e yazilmamis parca sayisi. */
  data class Stats(val underruns: Int, val droppedChunks: Long, val bufferedMs: Int, val codecPending: Long)

  private var codec: MediaCodec? = null
  private var track: AudioTrack? = null
  private var output: Thread? = null

  @Volatile private var running = false
  @Volatile private var dropped = 0L
  @Volatile private var framesWritten = 0L
  @Volatile private var chunksIn = 0L
  @Volatile private var chunksOut = 0L
  private var quietFrames = 0L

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
    return Stats(t.underrunCount, dropped, (buffered * 1000 / SAMPLE_RATE).toInt(), chunksIn - chunksOut)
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
      // Ag duzensizligini yutacak kadar, gecikme yaratmayacak kadar az
      .setBufferSizeInBytes(maxOf(minBuffer, TRACK_BUFFER_BYTES))
      .build()
    // Bazi cihazlarda en kucuk tampon buyuk (Tab S10+: 128 ms). Kullanilan kismi kisaltilir;
    // WRITE_BLOCKING bu sinirda bekler, sinirin altinda [MAX_BUFFERED_MS] kurali parca atar.
    t.bufferSizeInFrames = minOf(t.bufferCapacityInFrames, TRACK_IN_USE_FRAMES)
    t.play()
    Log.i(TAG, "Ses basladi: ${c.name}, AudioTrack tamponu ${t.bufferSizeInFrames * 1000 / SAMPLE_RATE} ms (kapasite ${t.bufferCapacityInFrames * 1000 / SAMPLE_RATE} ms), " +
      "dusuk-gecikme=${t.performanceMode == AudioTrack.PERFORMANCE_MODE_LOW_LATENCY}")
    codec = c
    track = t
    dropped = 0
    framesWritten = 0
    chunksIn = 0
    chunksOut = 0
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
    c.queueInputBuffer(index, 0, frame.payload.size, frame.ptsUs, flags)
    if (flags == 0) chunksIn++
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
          val head = t.playbackHeadPosition.toLong() and 0xFFFFFFFFL
          if (framesWritten - head > MAX_BUFFERED_FRAMES) {
            dropped++
          } else {
            val startFrame = framesWritten
            val onsetFrame = findOnset(buffer, info.offset, info.size)
            buffer.position(info.offset)
            buffer.limit(info.offset + info.size)
            val written = t.write(buffer, info.size, AudioTrack.WRITE_BLOCKING)
            if (written > 0) framesWritten += written / BYTES_PER_FRAME
            if (t.getTimestamp(ts)) {
              val playUs = ts.nanoTime / 1_000 + (startFrame - ts.framePosition) * 1_000_000 / SAMPLE_RATE
              listener.onAudioScheduled(info.presentationTimeUs, playUs)
              if (onsetFrame >= 0) listener.onAudioOnset(playUs + onsetFrame * 1_000_000L / SAMPLE_RATE)
            }
          }
        }
        c.releaseOutputBuffer(index, false)
      }
    } catch (e: IllegalStateException) {
      if (running) Log.e(TAG, "Ses cikti dongusu hatasi", e)
    }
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
    private const val MAX_BUFFERED_MS = 80
    private const val MAX_BUFFERED_FRAMES = SAMPLE_RATE * MAX_BUFFERED_MS / 1000
    /** ~60 ms */
    private const val TRACK_BUFFER_BYTES = SAMPLE_RATE * 60 / 1000 * BYTES_PER_FRAME
    /** Yazma [MAX_BUFFERED_MS] altinda hic beklemesin diye ondan biraz buyuk. */
    private const val TRACK_IN_USE_FRAMES = SAMPLE_RATE * 100 / 1000
    private const val INPUT_TIMEOUT_US = 20_000L
    private const val OUTPUT_TIMEOUT_US = 10_000L
    private const val JOIN_TIMEOUT_MS = 500L
  }
}
