package com.ekranyansitma.sender.capture

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameType

/**
 * Donanim H.264 kodlayicisi. Girdi bir [Surface]'tir (VirtualDisplay buraya cizer);
 * cikti protokoldeki medya cerceveleridir (docs/protokol.md bolum 6).
 *
 * Geri cagrilar kodlayicinin kendi is parcaciginda gelir.
 */
class VideoEncoder(
  val config: EncoderConfig,
  private val onFrame: (MediaFrame) -> Unit,
  private val onError: (Exception) -> Unit,
) {
  private val thread = HandlerThread("VideoEncoder").apply { start() }
  private val codec: MediaCodec = MediaCodec.createEncoderByType(MIME)

  @Volatile private var released = false

  /** Kodlayicinin adi, orn. `c2.exynos.h264.encoder` (donanim) veya `c2.android.avc.encoder` (yazilim). */
  val codecName: String = codec.name

  val inputSurface: Surface

  init {
    val format = MediaFormat.createVideoFormat(MIME, config.width, config.height).apply {
      setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
      setInteger(MediaFormat.KEY_BIT_RATE, config.bitrate)
      setInteger(MediaFormat.KEY_FRAME_RATE, config.fps)
      // KEY_FRAME_RATE yalnizca ipucu: 120 Hz ekranda sinirsiz ~100 fps kodlandigi olculdu (Galaxy A37).
      // Bu ayar fazla kareleri kodlayicidan once atar. Anahtar kare araligi da kare sayisiyla
      // hesaplandigi icin fps sinirlanmazsa beklenenden sik anahtar kare cikar.
      setFloat(MediaFormat.KEY_MAX_FPS_TO_ENCODER, config.fps.toFloat())
      setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, config.keyframeIntervalSec)
      // 0 = gercek zamanli oncelik
      setInteger(MediaFormat.KEY_PRIORITY, 0)
      // B kare yok: kareler sirayla cikar, alici beklemeden cozer
      setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
      // Ekran durgunken de 100 ms'de bir kare gelsin; yeni baglanan alici bos ekran gormesin
      setLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, 100_000L)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        // Kodlayici kareleri biriktirmeden hemen versin
        setInteger(MediaFormat.KEY_LATENCY, 1)
      }
    }
    codec.setCallback(Callback(), Handler(thread.looper))
    codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
    inputSurface = codec.createInputSurface()
  }

  fun start() {
    codec.start()
    Log.i(TAG, "Kodlayici basladi: $codecName ${config.width}x${config.height} ${config.fps} fps ${config.bitrate} bit/sn")
  }

  /** Bir sonraki karenin anahtar kare olmasini ister (alici kod cozmeyi kaybettiginde). */
  fun requestKeyframe() {
    if (released) return
    codec.setParameters(Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0) })
  }

  /**
   * Kodlama bit hizini calisirken degistirir (ag sikisinca dusurmek icin; StreamClient/BitrateGovernor).
   * Kodlayici yeni degeri birkac kare icinde uygular.
   */
  fun setBitrate(bitsPerSecond: Int) {
    if (released) return
    codec.setParameters(Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_VIDEO_BITRATE, bitsPerSecond) })
  }

  fun release() {
    if (released) return
    released = true
    try {
      codec.stop()
    } catch (e: IllegalStateException) {
      Log.w(TAG, "Kodlayici durdurulurken hata", e)
    }
    codec.release()
    inputSurface.release()
    thread.quitSafely()
  }

  private inner class Callback : MediaCodec.Callback() {
    override fun onInputBufferAvailable(codec: MediaCodec, index: Int) {
      // Girdi Surface uzerinden gelir; tampon kullanilmaz
    }

    override fun onOutputBufferAvailable(codec: MediaCodec, index: Int, info: MediaCodec.BufferInfo) {
      if (released) return
      try {
        val buffer = codec.getOutputBuffer(index)
        if (buffer != null && info.size > 0) {
          val bytes = ByteArray(info.size)
          buffer.position(info.offset)
          buffer.limit(info.offset + info.size)
          buffer.get(bytes)
          val frame = if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
            MediaFrame(MediaFrameType.VIDEO_CONFIG, info.presentationTimeUs, bytes)
          } else {
            val keyframe = info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME != 0
            MediaFrame(MediaFrameType.VIDEO_FRAME, info.presentationTimeUs, bytes, keyframe)
          }
          onFrame(frame)
        }
        codec.releaseOutputBuffer(index, false)
      } catch (e: IllegalStateException) {
        // release() ile yarisa girdiyse sessizce birak; degilse gercek hata
        if (!released) onError(e)
      }
    }

    override fun onError(codec: MediaCodec, e: MediaCodec.CodecException) {
      if (!released) onError(e)
    }

    override fun onOutputFormatChanged(codec: MediaCodec, format: MediaFormat) {
      Log.i(TAG, "Cikti bicimi: $format")
    }
  }

  companion object {
    private const val TAG = "VideoEncoder"
    const val MIME = MediaFormat.MIMETYPE_VIDEO_AVC
  }
}
