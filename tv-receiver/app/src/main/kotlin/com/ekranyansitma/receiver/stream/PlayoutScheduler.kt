package com.ekranyansitma.receiver.stream

/**
 * Ses parcalarinin hoparlore cikis anini planlar (titresim tamponu / jitter buffer).
 *
 * Her parca, gondericideki yakalama anindan sabit bir [targetUs] sonra hoparlore cikmalidir.
 * Parca bu andan erken cikacaksa onune sessizlik eklenir (tampon dolar, ag dalgalanmasi yutulur);
 * [LATE_TOLERANCE_US]'den fazla gec cikacaksa basindan kirpilir (biriken gecikme eritilir).
 *
 * Hedef kendiliginden ayarlanir: son [windowSize] parcanin varis gecikmesinin p95'i + ses cikis
 * yolunun gecikmesi (cihazin ses donanimi; TV'de ~100 ms olculdu) + bir parca + pay. Ag kotulesince
 * hedef hemen yukselir, duzelince yavasca [DECAY_PER_CHUNK_US] adimlarla iner.
 *
 * Tum zamanlar alicinin System.nanoTime saatinde µs. Is parcacigi guvenli degildir; tek bir
 * is parcacigindan (ses cikti dongusu) cagrilir, [targetUs] baska is parcacigindan okunabilir.
 */
class PlayoutScheduler(private val sampleRate: Int, private val windowSize: Int = 250) {

  /** Yazmadan once yapilacak is: [silenceFrames] sessizlik ekle veya parcanin basindan [trimFrames] at. */
  data class Decision(val silenceFrames: Int, val trimFrames: Int) {
    companion object {
      val WRITE = Decision(0, 0)
    }
  }

  private val arrivalDelays = LongArray(windowSize)
  private val outputPaths = LongArray(windowSize)
  private val sorted = LongArray(windowSize)
  private var count = 0
  private var next = 0

  /** Yakalamadan hoparlore hedef sure (µs); 0 = henuz belirlenmedi. */
  @Volatile var targetUs = 0L
    private set

  /**
   * @param captureUs parcanin yakalama ani (gonderici saatinden alici saatine cevrilmis)
   * @param nowUs su an
   * @param predictedPlayUs parca simdi yazilirsa ilk orneginin hoparlore cikacagi an
   * @param bufferedUs AudioTrack'te calinmayi bekleyen ses (donanim yolu haric)
   */
  fun decide(captureUs: Long, nowUs: Long, predictedPlayUs: Long, bufferedUs: Long, chunkFrames: Int): Decision {
    val chunkUs = chunkFrames * 1_000_000L / sampleRate
    // Cikis yolu = hoparlore cikis - su an - tampondaki ses. Negatifse (kuyruk bosalmis, zaman damgasi
    // eskimis) gecersiz sayilir.
    val outputPath = predictedPlayUs - nowUs - bufferedUs
    record(nowUs - captureUs, if (outputPath >= 0) outputPath else INVALID)
    if (count < WARMUP_CHUNKS) return Decision.WRITE

    val path = minimum(outputPaths).let { if (it == INVALID) 0L else it }
    // Kuyruk bosken eski zaman damgasi gecmisi gosterir; parca en erken simdi + cikis yolunda calar.
    val predicted = maxOf(predictedPlayUs, nowUs + bufferedUs + path)
    val wanted = (percentile95(arrivalDelays) + path + chunkUs + MARGIN_US).coerceAtMost(MAX_TARGET_US)
    targetUs = if (targetUs == 0L || wanted >= targetUs) wanted else maxOf(wanted, targetUs - DECAY_PER_CHUNK_US)

    val errorUs = predicted - (captureUs + targetUs)
    return when {
      errorUs < -EARLY_TOLERANCE_US ->
        Decision(silenceFrames = framesOf(minOf(-errorUs, MAX_SILENCE_US)), trimFrames = 0)
      errorUs > LATE_TOLERANCE_US ->
        Decision(silenceFrames = 0, trimFrames = minOf(chunkFrames, framesOf(errorUs)))
      else -> Decision.WRITE
    }
  }

  fun reset() {
    count = 0
    next = 0
    targetUs = 0L
  }

  private fun record(arrivalDelayUs: Long, outputPathUs: Long) {
    arrivalDelays[next] = arrivalDelayUs
    outputPaths[next] = outputPathUs
    next = (next + 1) % windowSize
    if (count < windowSize) count++
  }

  private fun percentile95(values: LongArray): Long {
    values.copyInto(sorted, 0, 0, count)
    sorted.sort(0, count)
    return sorted[((count - 1) * 95 + 50) / 100]
  }

  private fun minimum(values: LongArray): Long {
    var m = Long.MAX_VALUE
    for (i in 0 until count) if (values[i] < m) m = values[i]
    return m
  }

  private fun framesOf(us: Long): Int = (us * sampleRate / 1_000_000L).toInt()

  /** Gecerli cikis yolu ornekleri arasindaki en kucuk deger (µs); yoksa null. Teshis icin. */
  fun outputPathUs(): Long? = if (count == 0) null else minimum(outputPaths).takeIf { it != INVALID }

  companion object {
    private const val INVALID = Long.MAX_VALUE
    const val WARMUP_CHUNKS = 10
    const val MARGIN_US = 15_000L
    const val EARLY_TOLERANCE_US = 10_000L
    const val LATE_TOLERANCE_US = 30_000L
    const val DECAY_PER_CHUNK_US = 500L
    const val MAX_SILENCE_US = 200_000L
    const val MAX_TARGET_US = 800_000L
  }
}
