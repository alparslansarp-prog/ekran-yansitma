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
 * Takilma payi: seyrek ama tekrarlayan ag takilmalari (olcumde ~22 sn'de bir 200-300 ms) p95'e
 * girmez, hedef bir sonrakine hazirliksiz kalir. Bir parca medyandan [STALL_THRESHOLD_US]'den
 * fazla gec gelirse fark (en fazla [MAX_STALL_RESERVE_US]) takilma payi olarak hedefe eklenir;
 * takilmadan sonra gelen yigin kirpilmaz, tamponu doldurur. Pay son takilmadan [STALL_HOLD_US]
 * boyunca korunur, sonra [STALL_DECAY_PER_CHUNK_US] adimlarla erir. Iyi agda pay 0'dir.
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
  private var stallReserveUs = 0L
  private var lastStallUs = 0L

  /**
   * AudioTrack tamponunun kapasitesi (µs); 0 = sinirsiz. Hedef, tampona sigmayacak kadar
   * buyurse kod cozucu girisi dolar, parcalar atilir ve ag is parcacigi bekler (10 Aralik
   * 2026 olcumu: hedef 800 ms'ye tirmandi, ~4.000 parca atildi). Bu yuzden hedef
   * cikis yolu + kapasite - bir parca - [CAPACITY_SAFETY_US]'yi asmaz.
   */
  @Volatile var trackCapacityUs = 0L

  /** Su anki takilma payi (µs); teshis icin. */
  @Volatile var stallReserveMs = 0
    private set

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
    val arrivalDelay = nowUs - captureUs
    record(arrivalDelay, if (outputPath >= 0) outputPath else INVALID)
    if (count < WARMUP_CHUNKS) return Decision.WRITE

    val median = percentile(arrivalDelays, 50)
    updateStallReserve(arrivalDelay - median, nowUs)
    val path = minimum(outputPaths).let { if (it == INVALID) 0L else it }
    // Kuyruk bosken eski zaman damgasi gecmisi gosterir; parca en erken simdi + cikis yolunda calar.
    val predicted = maxOf(predictedPlayUs, nowUs + bufferedUs + path)
    val network = maxOf(percentile(arrivalDelays, 95), median + stallReserveUs)
    val capacityLimit = if (trackCapacityUs > 0) path + trackCapacityUs - chunkUs - CAPACITY_SAFETY_US else MAX_TARGET_US
    val wanted = (network + path + chunkUs + MARGIN_US).coerceAtMost(minOf(MAX_TARGET_US, capacityLimit))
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
    stallReserveUs = 0L
    lastStallUs = 0L
    stallReserveMs = 0
  }

  /** Takilmada payi buyutur; [STALL_HOLD_US] boyunca takilma yoksa her parcada biraz eritir. */
  private fun updateStallReserve(excessUs: Long, nowUs: Long) {
    if (excessUs > STALL_THRESHOLD_US) {
      stallReserveUs = maxOf(stallReserveUs, minOf(excessUs, MAX_STALL_RESERVE_US))
      lastStallUs = nowUs
    } else if (stallReserveUs > 0 && nowUs - lastStallUs > STALL_HOLD_US) {
      stallReserveUs = maxOf(0L, stallReserveUs - STALL_DECAY_PER_CHUNK_US)
    }
    stallReserveMs = (stallReserveUs / 1_000).toInt()
  }

  private fun record(arrivalDelayUs: Long, outputPathUs: Long) {
    arrivalDelays[next] = arrivalDelayUs
    outputPaths[next] = outputPathUs
    next = (next + 1) % windowSize
    if (count < windowSize) count++
  }

  private fun percentile(values: LongArray, p: Int): Long {
    values.copyInto(sorted, 0, 0, count)
    sorted.sort(0, count)
    return sorted[((count - 1) * p + 50) / 100]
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
    const val STALL_THRESHOLD_US = 80_000L
    const val MAX_STALL_RESERVE_US = 300_000L
    const val CAPACITY_SAFETY_US = 40_000L
    const val STALL_HOLD_US = 30_000_000L
    /** 20 ms'lik parcada 100 µs = saniyede 5 ms erime. */
    const val STALL_DECAY_PER_CHUNK_US = 100L
  }
}
