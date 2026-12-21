package com.ekranyansitma.receiver.stream

/**
 * Goruntu kod cozucusu hata verdikten sonra ne zaman yeniden denenecegine karar verir: hatadan (ve her
 * denemeden) sonra en az [intervalUs] beklenir, boylece bozuk bir kod cozucu her karede yeniden acilmaz.
 * Hata yokken hic deneme istenmez. Tek is parcaciginda (ReceiverController kilidi altinda) kullanilir.
 */
class DecoderRetry(private val intervalUs: Long) {
  private var failedAtUs: Long? = null

  fun onFailed(nowUs: Long) {
    failedAtUs = nowUs
  }

  /** Dogruysa cagiran simdi yeniden dener; yeni deneme de basarisiz olursa [onFailed] yeniden cagrilir. */
  fun shouldRetry(nowUs: Long): Boolean {
    val failed = failedAtUs ?: return false
    if (nowUs - failed < intervalUs) return false
    failedAtUs = null
    return true
  }

  fun reset() {
    failedAtUs = null
  }
}
