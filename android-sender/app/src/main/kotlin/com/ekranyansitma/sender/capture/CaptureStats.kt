package com.ekranyansitma.sender.capture

import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameType

/** Kodlayici ciktisinin istatistikleri. Kodlayici is parcaciginda yazilir, arayuzden okunur. */
class CaptureStats {
  private var frames = 0L
  private var keyframes = 0L
  private var configs = 0L
  private var frameBytes = 0L
  private var firstPtsUs: Long? = null
  private var lastPtsUs = 0L

  @Synchronized
  fun record(frame: MediaFrame) {
    when (frame.type) {
      MediaFrameType.VIDEO_CONFIG -> configs++
      MediaFrameType.VIDEO_FRAME -> {
        frames++
        if (frame.keyframe) keyframes++
        frameBytes += frame.payload.size
        if (firstPtsUs == null) firstPtsUs = frame.ptsUs
        lastPtsUs = frame.ptsUs
      }
      else -> Unit
    }
  }

  @Synchronized
  fun reset() {
    frames = 0
    keyframes = 0
    configs = 0
    frameBytes = 0
    firstPtsUs = null
    lastPtsUs = 0
  }

  @Synchronized
  fun snapshot(): Snapshot =
    Snapshot(frames, keyframes, configs, frameBytes, firstPtsUs?.let { lastPtsUs - it } ?: 0)

  data class Snapshot(
    val frames: Long,
    val keyframes: Long,
    val configs: Long,
    val frameBytes: Long,
    /** Ilk ve son karenin pts farki. */
    val durationUs: Long,
  ) {
    /** n kare arasinda n-1 aralik vardir. */
    val averageFps: Double
      get() = if (durationUs > 0 && frames > 1) (frames - 1) * 1_000_000.0 / durationUs else 0.0

    val averageBitrate: Double
      get() = if (durationUs > 0) frameBytes * 8 * 1_000_000.0 / durationUs else 0.0
  }
}
