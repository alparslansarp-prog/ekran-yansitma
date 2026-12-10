package com.ekranyansitma.sender.stream

/**
 * Ag sikisinca goruntu bit hizini gecici dusurur, ag duzelince kademeli geri cikarir (AIMD).
 * Deger, kodlayicinin en yuksek bit hizinin carpani olarak verilir ([scale], 1 = tam).
 *
 * Sikisma isaretleri (gonderici tarafinda olculur; TCP gonderme tamponu kucuk tutuldugu icin ag
 * takilmasi burada yazma blokajı olarak gorunur):
 * - goruntu yazmasi [congestionWriteUs]'den uzun bloke kaldi,
 * - goruntu karesi yazilmaya baslarken [congestionAgeUs]'den yasliydi,
 * - bayat kare atildi.
 * Saf Kotlin; zaman disaridan verilir (birim testli). Tek is parcacigindan kullanilir.
 */
class BitrateGovernor(
  private val minScale: Float = 0.25f,
  private val decreaseFactor: Float = 0.7f,
  private val minDecreaseIntervalUs: Long = 500_000,
  private val recoverAfterUs: Long = 3_000_000,
  private val recoverPerSecond: Float = 0.1f,
  private val congestionWriteUs: Long = 30_000,
  private val congestionAgeUs: Long = 100_000,
) {
  var scale: Float = 1f
    private set

  private var lastCongestionUs = Long.MIN_VALUE / 2
  private var lastDecreaseUs = Long.MIN_VALUE / 2
  private var lastIncreaseUs = Long.MIN_VALUE / 2

  /** Her goruntu karesi yazildiktan sonra. Bit hizi degistiyse yeni [scale] doner. */
  fun onVideoWrite(nowUs: Long, ageUs: Long, writeUs: Long): Float? =
    if (writeUs > congestionWriteUs || ageUs > congestionAgeUs) congestion(nowUs) else null

  fun onStaleDrop(nowUs: Long): Float? = congestion(nowUs)

  /** Duzenli cagrilir (her kare/poll); sikisma yoksa geri cikar. */
  fun tick(nowUs: Long): Float? {
    if (scale >= 1f || nowUs - lastCongestionUs < recoverAfterUs) return null
    val since = maxOf(lastCongestionUs + recoverAfterUs, lastIncreaseUs)
    val steps = (nowUs - since) / STEP_US
    if (steps <= 0) return null
    lastIncreaseUs = since + steps * STEP_US
    scale = minOf(1f, scale + recoverPerSecond * steps * STEP_US / 1_000_000f)
    return scale
  }

  private fun congestion(nowUs: Long): Float? {
    lastCongestionUs = nowUs
    if (nowUs - lastDecreaseUs < minDecreaseIntervalUs || scale <= minScale) return null
    lastDecreaseUs = nowUs
    scale = maxOf(minScale, scale * decreaseFactor)
    return scale
  }

  private companion object {
    /** Geri cikis 250 ms'lik adimlarla (kodlayiciya her karede parametre gondermemek icin). */
    const val STEP_US = 250_000L
  }
}
