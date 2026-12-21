package com.ekranyansitma.receiver.stream

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameType
import java.io.IOException
import kotlin.concurrent.thread

/**
 * Donanim H.264 kod cozucusu; cozulen kareleri dogrudan [surface]'e cizer.
 *
 * [submit] tek bir is parcacigindan (ag) cagrilmalidir. Cikti ayri bir is parcaciginda bosaltilir.
 */
class VideoDecoder(private val surface: Surface, private val listener: Listener) {

  interface Listener {
    fun onVideoSizeChanged(width: Int, height: Int)

    /** Cozulen kare ekrana cizilsin mi? `false` ise kare atlanir (ornegin cok gec geldiyse). */
    fun shouldRender(ptsUs: Long): Boolean

    /** Kare ekrana teslim edildi (releaseOutputBuffer). [handoffNs]: System.nanoTime saatinde. */
    fun onFrameRendered(ptsUs: Long, handoffNs: Long)

    /**
     * Kare ekranda gosterildi. [displayNs]: System.nanoTime saatinde gosterim ani.
     * [estimated] ise cihaz gecersiz zaman bildirdi ve bildirimin geldigi an kullanildi
     * (gercek gosterimden once olabilir; bkz. LatencyMeter).
     */
    fun onFrameDisplayed(ptsUs: Long, displayNs: Long, estimated: Boolean)

    /** Kare atildi; gonderici anahtar kare gondermeden goruntu devam edemez. */
    fun onKeyframeNeeded()

    /**
     * Kod cozucu acilamadi veya calisirken hata verdi; serbest birakildi. Bu nesne yeniden kullanilabilir:
     * sonraki yapilandirma karesi yeni bir kod cozucu acar.
     */
    fun onDecoderFailed()
  }

  private var codec: MediaCodec? = null
  private var outputThread: Thread? = null
  private var renderedThread: HandlerThread? = null
  private var warnedInvalidDisplayTime = false

  @Volatile private var running = false

  /** Yapilandirmadan veya atilan bir kareden sonra P kareler cozulemez; anahtar kare beklenir. */
  private var awaitingKeyframe = true

  /**
   * Kod cozucu hatasi disari firlatilmaz: cihazin donanim kod cozucusu acilamayabilir veya calisirken
   * serbest kalabilir (Grundig Google TV'de olculdu, 21 Aralik 2026: OMX 0x80001000, ardindan
   * "Invalid to call at Released state"). Yakalanmayan hata butun uygulamayi kapatiyordu.
   */
  fun submit(frame: MediaFrame) {
    try {
      submitUnsafe(frame)
    } catch (e: IllegalStateException) { // MediaCodec.CodecException dahil
      fail(e)
    } catch (e: IllegalArgumentException) {
      fail(e)
    } catch (e: IOException) {
      fail(e)
    }
  }

  private fun fail(e: Exception) {
    Log.e(TAG, "Kod cozucu hatasi; serbest birakiliyor", e)
    release()
    awaitingKeyframe = true
    listener.onDecoderFailed()
  }

  private fun submitUnsafe(frame: MediaFrame) {
    when (frame.type) {
      MediaFrameType.VIDEO_CONFIG -> {
        configure()
        queue(frame, MediaCodec.BUFFER_FLAG_CODEC_CONFIG)
      }
      MediaFrameType.VIDEO_FRAME -> {
        if (codec == null) return
        if (awaitingKeyframe) {
          if (!frame.keyframe) return
          awaitingKeyframe = false
        }
        queue(frame, if (frame.keyframe) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
      }
      else -> Unit // ses sonraki adimlarda
    }
  }

  fun release() {
    val c = codec ?: return
    running = false
    outputThread?.join(OUTPUT_JOIN_TIMEOUT_MS)
    outputThread = null
    try {
      c.stop()
    } catch (e: IllegalStateException) {
      Log.w(TAG, "Kod cozucu durdurulurken hata: ${e.message}")
    }
    c.release()
    codec = null
    renderedThread?.quitSafely()
    renderedThread = null
  }

  private fun configure() {
    release()
    val c = MediaCodec.createDecoderByType(MIME)
    // Hemen kaydedilir: asagidaki adimlardan biri hata verirse release() bunu da serbest birakir
    codec = c
    // Gercek boyut SPS'ten okunur; buradaki deger yalnizca baslangic tahminidir
    val format = MediaFormat.createVideoFormat(MIME, NOMINAL_WIDTH, NOMINAL_HEIGHT).apply {
      setInteger(MediaFormat.KEY_PRIORITY, 0)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
        c.codecInfo.getCapabilitiesForType(MIME).isFeatureSupported(MediaCodecInfo.CodecCapabilities.FEATURE_LowLatency)
      ) {
        setInteger(MediaFormat.KEY_LOW_LATENCY, 1)
      }
    }
    c.configure(format, surface, null, 0)
    val rt = HandlerThread("VideoDecoderRendered").apply { start() }
    renderedThread = rt
    c.setOnFrameRenderedListener({ _, ptsUs, displayNs ->
      // c2.mtk.avc.decoder (Galaxy Tab S10+) gosterim ani yerine pts*1000 bildiriyor (olculdu).
      // Bildirilen zaman simdiden cok uzaksa gecersiz sayilir.
      val now = System.nanoTime()
      val valid = displayNs in (now - MAX_DISPLAY_AGE_NS)..now
      if (!valid && !warnedInvalidDisplayTime) {
        warnedInvalidDisplayTime = true
        Log.w(TAG, "Kod cozucu gecersiz gosterim zamani bildiriyor; bildirim ani kullanilacak (tahmini)")
      }
      listener.onFrameDisplayed(ptsUs, if (valid) displayNs else now, estimated = !valid)
    }, Handler(rt.looper))
    c.start()
    Log.i(TAG, "Kod cozucu basladi: ${c.name} dusuk-gecikme=${format.containsKey(MediaFormat.KEY_LOW_LATENCY)}")
    awaitingKeyframe = true
    running = true
    outputThread = thread(name = "VideoDecoderOutput") { drain(c) }
  }

  private fun queue(frame: MediaFrame, flags: Int) {
    val c = codec ?: return
    val index = c.dequeueInputBuffer(INPUT_TIMEOUT_US)
    if (index < 0) {
      // Kod cozucu yetisemiyor: kare atilir, sonraki anahtar kareye kadar beklenir
      Log.w(TAG, "Girdi tamponu yok, kare atildi (pts=${frame.ptsUs})")
      if (frame.type == MediaFrameType.VIDEO_FRAME) {
        awaitingKeyframe = true
        listener.onKeyframeNeeded()
      }
      return
    }
    val buffer = c.getInputBuffer(index) ?: return
    buffer.clear()
    buffer.put(frame.payload)
    c.queueInputBuffer(index, 0, frame.payload.size, frame.ptsUs, flags)
  }

  private fun drain(c: MediaCodec) {
    val info = MediaCodec.BufferInfo()
    try {
      while (running) {
        val index = c.dequeueOutputBuffer(info, OUTPUT_TIMEOUT_US)
        if (index >= 0) {
          // Hemen ciz: bekletmek gecikme ekler
          val render = listener.shouldRender(info.presentationTimeUs)
          c.releaseOutputBuffer(index, render)
          if (render) listener.onFrameRendered(info.presentationTimeUs, System.nanoTime())
        } else if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
          val f = c.outputFormat
          val width = if (f.containsKey("crop-right")) f.getInteger("crop-right") - f.getInteger("crop-left") + 1 else f.getInteger(MediaFormat.KEY_WIDTH)
          val height = if (f.containsKey("crop-bottom")) f.getInteger("crop-bottom") - f.getInteger("crop-top") + 1 else f.getInteger(MediaFormat.KEY_HEIGHT)
          Log.i(TAG, "Goruntu boyutu: ${width}x$height")
          listener.onVideoSizeChanged(width, height)
        }
      }
    } catch (e: IllegalStateException) {
      if (running) Log.e(TAG, "Cikti dongusu hatasi", e)
    }
  }

  companion object {
    private const val TAG = "VideoDecoder"
    private const val MIME = MediaFormat.MIMETYPE_VIDEO_AVC
    private const val NOMINAL_WIDTH = 1920
    private const val NOMINAL_HEIGHT = 1080
    private const val INPUT_TIMEOUT_US = 50_000L
    private const val OUTPUT_TIMEOUT_US = 10_000L
    private const val OUTPUT_JOIN_TIMEOUT_MS = 500L
    private const val MAX_DISPLAY_AGE_NS = 1_000_000_000L
  }
}
