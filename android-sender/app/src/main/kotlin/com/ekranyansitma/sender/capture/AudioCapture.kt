package com.ekranyansitma.sender.capture

import android.Manifest
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.MediaCodec
import android.media.MediaFormat
import android.media.projection.MediaProjection
import android.util.Log
import androidx.annotation.RequiresPermission
import com.ekranyansitma.protocol.LatencyStats
import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameType
import kotlin.concurrent.thread

/**
 * Telefonda calan sesi yakalar (AudioPlaybackCapture, Android 10+) ve Opus'a kodlar
 * (docs/protokol.md bolum 6: tip 3 ses yapilandirmasi, tip 4 ses karesi).
 *
 * Sinirlar (Android'in kurali, bizim secimimiz degil):
 * - Yalnizca medya, oyun ve tanimsiz kullanim amacli sesler yakalanir; aramalar, bildirimler yakalanmaz.
 * - Uygulamalar yakalanmayi reddedebilir (allowAudioPlaybackCapture=false veya FLAG kullanarak);
 *   o uygulamalarin sesi aliciya gitmez.
 * - Ses telefonda da calmaya devam eder; yakalama yerel cikisi susturmaz.
 *
 * pts: yakalanan ilk ornegin zamani, System.nanoTime() tabaninda (goruntu pts'siyle ayni saat;
 * ses/goruntu senkronu buna dayanir). AudioRecord.getTimestamp ile hesaplanir.
 */
class AudioCapture @RequiresPermission(Manifest.permission.RECORD_AUDIO) constructor(
  projection: MediaProjection,
  private val onFrame: (MediaFrame) -> Unit,
  private val onError: (Exception) -> Unit,
) {
  private val record: AudioRecord
  private val codec: MediaCodec = MediaCodec.createEncoderByType(MIME)
  private val worker = thread(start = false, name = "AudioCapture") { loop() }

  @Volatile private var running = false

  /** Yakalama ani -> kodlanmis parcanin cikisi (yalnizca isci is parcacigi kullanir). */
  private val stageLatency = LatencyStats()
  /** Yakalama ani -> parcanin AudioRecord'dan okunmasi (tampon birikmesini gosterir). */
  private val readLatency = LatencyStats()

  /** Kodlayiciya verilen parcalar: (ilk ornegin sirasi, yakalama ani µs). Yalnizca isci is parcacigi. */
  private val inputs = ArrayDeque<LongArray>()
  private var samplesQueued = 0L
  private var firstInputPtsUs = -1L
  private var lastLogNs = 0L

  val codecName: String = codec.name

  init {
    val config = AudioPlaybackCaptureConfiguration.Builder(projection)
      .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
      .addMatchingUsage(AudioAttributes.USAGE_GAME)
      .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
      .build()
    val format = AudioFormat.Builder()
      .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
      .setSampleRate(SAMPLE_RATE)
      .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
      .build()
    val minBuffer = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_STEREO, AudioFormat.ENCODING_PCM_16BIT)
    record = AudioRecord.Builder()
      .setAudioFormat(format)
      .setBufferSizeInBytes(maxOf(minBuffer, CHUNK_BYTES * 4))
      .setAudioPlaybackCaptureConfig(config)
      .build()
    val encoderFormat = MediaFormat.createAudioFormat(MIME, SAMPLE_RATE, CHANNELS).apply {
      setInteger(MediaFormat.KEY_BIT_RATE, BITRATE)
      setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, CHUNK_BYTES)
    }
    try {
      codec.configure(encoderFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
    } catch (e: Exception) {
      record.release()
      codec.release()
      throw e
    }
  }

  fun start() {
    running = true
    record.startRecording()
    codec.start()
    worker.start()
    Log.i(TAG, "Ses yakalama basladi: $codecName $SAMPLE_RATE Hz $CHANNELS kanal ${BITRATE / 1000} kbit/sn")
  }

  fun release() {
    running = false
    // read() en fazla bir parca (20 ms) bloklar
    worker.join(JOIN_TIMEOUT_MS)
    runCatching { record.stop() }
    record.release()
    runCatching { codec.stop() }
    codec.release()
  }

  private fun loop() {
    val pcm = ByteArray(CHUNK_BYTES)
    val info = MediaCodec.BufferInfo()
    val ts = AudioTimestamp()
    var framesRead = 0L
    try {
      while (running) {
        val n = record.read(pcm, 0, pcm.size)
        if (n <= 0) {
          if (n < 0) Log.w(TAG, "AudioRecord.read hatasi: $n")
          continue
        }
        val frames = n / BYTES_PER_FRAME
        val ptsUs = captureTimeUs(framesRead, frames, ts)
        framesRead += frames
        readLatency.add(System.nanoTime() / 1_000 - ptsUs)
        val index = codec.dequeueInputBuffer(INPUT_TIMEOUT_US)
        if (index >= 0) {
          codec.getInputBuffer(index)!!.apply { clear(); put(pcm, 0, n) }
          codec.queueInputBuffer(index, 0, n, ptsUs, 0)
          inputs.addLast(longArrayOf(samplesQueued, ptsUs))
          if (inputs.size > MAX_TRACKED_INPUTS) inputs.removeFirst()
          if (firstInputPtsUs < 0) firstInputPtsUs = ptsUs
          samplesQueued += frames
        } else {
          Log.w(TAG, "Kodlayici girdi tamponu yok, ${frames * 1000 / SAMPLE_RATE} ms ses atildi")
        }
        drain(info)
      }
    } catch (e: Exception) {
      if (running) onError(e)
    }
  }

  /**
   * Kodlayici ciktisinin gercek yakalama ani. c2 Opus kodlayicisi cikis pts'sini girdi pts'sinden
   * degil, ilk girdinin pts'si + ornek sayisi olarak uretiyor (olculdu). Yakalama hattindaki
   * gercek zaman bundan saparsa (telefonda ~100 ms sapma olculdu) senkron bozulur. Bu yuzden
   * ciktinin ornek konumu bulunur ve o ornegi iceren girdinin AudioRecord zamanina cevrilir.
   */
  private fun realPtsUs(encoderPtsUs: Long): Long {
    if (firstInputPtsUs < 0) return encoderPtsUs
    val sample = (encoderPtsUs - firstInputPtsUs) * SAMPLE_RATE / 1_000_000
    var match: LongArray? = null
    for (entry in inputs) {
      if (entry[0] <= sample) match = entry else break
    }
    val m = match ?: return encoderPtsUs
    return m[1] + (sample - m[0]) * 1_000_000 / SAMPLE_RATE
  }

  /**
   * [frameIndex]. ornegin yakalanma ani. AudioRecord, bir ornek konumu ile o ornegin monotonik
   * saatteki zamanini verir; aradaki fark ornek hizindan hesaplanir. Zaman damgasi yoksa
   * (ilk birkac okumada olabilir) okuma bittigi an eksi parcanin suresi kullanilir.
   */
  private fun captureTimeUs(frameIndex: Long, frames: Int, ts: AudioTimestamp): Long =
    if (record.getTimestamp(ts, AudioTimestamp.TIMEBASE_MONOTONIC) == AudioRecord.SUCCESS) {
      ts.nanoTime / 1_000 + (frameIndex - ts.framePosition) * 1_000_000 / SAMPLE_RATE
    } else {
      System.nanoTime() / 1_000 - frames * 1_000_000L / SAMPLE_RATE
    }

  private fun drain(info: MediaCodec.BufferInfo) {
    while (true) {
      val index = codec.dequeueOutputBuffer(info, 0)
      if (index < 0) return
      val buffer = codec.getOutputBuffer(index)
      if (buffer != null && info.size > 0) {
        val bytes = ByteArray(info.size)
        buffer.position(info.offset)
        buffer.get(bytes, 0, info.size)
        val type = if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) MediaFrameType.AUDIO_CONFIG else MediaFrameType.AUDIO_FRAME
        val ptsUs = if (type == MediaFrameType.AUDIO_FRAME) realPtsUs(info.presentationTimeUs) else info.presentationTimeUs
        if (type == MediaFrameType.AUDIO_FRAME) logStage(ptsUs)
        onFrame(MediaFrame(type, ptsUs, bytes))
      }
      codec.releaseOutputBuffer(index, false)
    }
  }

  private fun logStage(ptsUs: Long) {
    val now = System.nanoTime()
    stageLatency.add(now / 1_000 - ptsUs)
    if (now - lastLogNs >= LOG_INTERVAL_NS) {
      lastLogNs = now
      readLatency.summary()?.let { Log.i(TAG, "ses yakalama->okuma: ${it.format()}") }
      stageLatency.summary()?.let { Log.i(TAG, "ses yakalama->kodlayici cikisi: ${it.format()}") }
      readLatency.reset()
      stageLatency.reset()
    }
  }

  companion object {
    private const val TAG = "AudioCapture"
    private const val LOG_INTERVAL_NS = 5_000_000_000L
    /** Protokol v1'de ses bicimi sabit: Opus, 48 kHz, stereo (docs/protokol.md bolum 6.1). */
    const val MIME = MediaFormat.MIMETYPE_AUDIO_OPUS
    const val SAMPLE_RATE = 48_000
    const val CHANNELS = 2
    const val BITRATE = 128_000
    private const val BYTES_PER_FRAME = 2 * CHANNELS
    /** 20 ms'lik parcalar: Opus'un varsayilan kare boyu. */
    private const val CHUNK_BYTES = SAMPLE_RATE / 50 * BYTES_PER_FRAME
    private const val INPUT_TIMEOUT_US = 10_000L
    /** ~1 sn'lik girdi gecmisi; kodlayici bundan fazla geride kalmaz. */
    private const val MAX_TRACKED_INPUTS = 50
    private const val JOIN_TIMEOUT_MS = 500L
  }
}
