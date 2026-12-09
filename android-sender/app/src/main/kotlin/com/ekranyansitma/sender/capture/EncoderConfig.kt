package com.ekranyansitma.sender.capture

/** H.264 kodlayici ayarlari. */
data class EncoderConfig(
  val width: Int,
  val height: Int,
  val fps: Int,
  /** bit/sn */
  val bitrate: Int,
  val keyframeIntervalSec: Int,
) {
  companion object {
    const val DEFAULT_FPS = 60
    const val DEFAULT_BITRATE = 8_000_000
    const val DEFAULT_MAX_LONG_EDGE = 1920
    const val DEFAULT_KEYFRAME_INTERVAL_SEC = 2

    /** Kodlayicilar genelde 16'nin katlari olan boyutlarda en guvenilir calisir. */
    private const val ALIGNMENT = 16

    /**
     * Ekran boyutundan kodlama boyutunu hesaplar: en-boy orani korunarak uzun kenar
     * [maxLongEdge]'i gecmeyecek sekilde kucultulur, iki kenar da 16'nin katina asagi yuvarlanir.
     */
    fun forDisplay(
      displayWidth: Int,
      displayHeight: Int,
      maxLongEdge: Int = DEFAULT_MAX_LONG_EDGE,
      fps: Int = DEFAULT_FPS,
      bitrate: Int = DEFAULT_BITRATE,
    ): EncoderConfig {
      require(displayWidth > 0 && displayHeight > 0) { "Gecersiz ekran boyutu: ${displayWidth}x$displayHeight" }
      require(maxLongEdge >= ALIGNMENT) { "maxLongEdge en az $ALIGNMENT olmali" }
      val longEdge = maxOf(displayWidth, displayHeight)
      val target = minOf(longEdge, maxLongEdge)
      // Tamsayi aritmetigi: kayan noktada 1919,999 cikip 1904'e yuvarlanmasin
      fun fit(size: Int) = maxOf(ALIGNMENT, (size.toLong() * target / longEdge).toInt() / ALIGNMENT * ALIGNMENT)
      return EncoderConfig(fit(displayWidth), fit(displayHeight), fps, bitrate, DEFAULT_KEYFRAME_INTERVAL_SEC)
    }
  }
}
