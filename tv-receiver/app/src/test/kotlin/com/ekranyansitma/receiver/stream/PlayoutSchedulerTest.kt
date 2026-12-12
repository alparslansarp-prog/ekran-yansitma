package com.ekranyansitma.receiver.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PlayoutSchedulerTest {

  private val rate = 48_000
  private val chunkFrames = 960 // 20 ms
  private val chunkUs = 20_000L

  /**
   * Basit AudioTrack modeli: yazilan ses sirayla gercek zamanda calinir; hoparlore [halUs] sonra cikar.
   * Kuyruk bosalinca (yeni parca gelmeden calacak ses biterse) kesinti sayilir.
   */
  private inner class FakeTrack(val halUs: Long, val reportedHalUs: (chunk: Int) -> Long = { halUs }) {
    var chunk = 0
    var queueEndUs = 0L
    var underruns = 0
    /** Yazmadan sonra tamponda bekleyen en fazla ses (µs); gercek AudioTrack bunu kapasiteyle sinirlar. */
    var maxQueuedUs = 0L

    fun write(nowUs: Long, scheduler: PlayoutScheduler, captureUs: Long, countUnderrun: Boolean): Long {
      if (queueEndUs in 1 until nowUs && countUnderrun) underruns++
      val start = maxOf(nowUs, queueEndUs)
      // Zamanlayiciya bildirilen cikis ani (AudioTrack zaman damgasi) gercekten sapabilir
      val d = scheduler.decide(captureUs, nowUs, start + reportedHalUs(chunk++), maxOf(0, queueEndUs - nowUs), chunkFrames)
      val silenceUs = d.silenceFrames * 1_000_000L / rate
      val keptUs = (chunkFrames - d.trimFrames) * 1_000_000L / rate
      queueEndUs = start + silenceUs + keptUs
      maxQueuedUs = maxOf(maxQueuedUs, queueEndUs - nowUs)
      // Parcanin (kirpilmamis kisminin) ilk orneginin hoparlore cikis ani - yakalama ani
      return start + silenceUs + halUs - (captureUs + d.trimFrames * 1_000_000L / rate)
    }
  }

  /** Parcalari varis sirasina gore isler; her biri icin oynatma gecikmesini dondurur. */
  private fun run(track: FakeTrack, scheduler: PlayoutScheduler, delays: List<Long>, skipUnderrunChunks: Int = 50): List<Long> {
    var lastArrival = 0L
    return delays.mapIndexed { i, delay ->
      val capture = 1_000_000L + i * chunkUs
      // TCP sirayi korur: bir parca oncekinden once varamaz
      val arrival = maxOf(capture + delay, lastArrival)
      lastArrival = arrival
      track.write(arrival, scheduler, capture, countUnderrun = i >= skipUnderrunChunks)
    }
  }

  @Test
  fun `dalgalanan agda isindiktan sonra kesinti olmaz ve gecikme sabit kalir`() {
    val random = Random(42)
    val delays = List(1_000) { 50_000L + random.nextLong(-20_000, 20_000) }
    val track = FakeTrack(halUs = 100_000)
    val scheduler = PlayoutScheduler(rate)
    val latencies = run(track, scheduler, delays)

    assertEquals(0, track.underruns)
    val steady = latencies.drop(100)
    val spread = steady.max() - steady.min()
    assertTrue("oynatma gecikmesi dalgalanmamali, fark=$spread", spread <= PlayoutScheduler.LATE_TOLERANCE_US + chunkUs)
  }

  @Test
  fun `hedef ses donanimi gecikmesini ve ag gecikmesini kapsar`() {
    val delays = List(300) { 50_000L }
    val scheduler = PlayoutScheduler(rate)
    run(FakeTrack(halUs = 100_000), scheduler, delays)
    // 50 ag + 100 donanim + 20 parca + 15 pay
    assertEquals(185_000.0, scheduler.targetUs.toDouble(), 2_000.0)
  }

  @Test
  fun `AudioTrack baslarken tek bir yanlis zaman damgasi hedefi dusurmez`() {
    // 12 Aralik 2026, Grundig TV: calma baslarken bir parcada cikis yolu 36 ms okundu (gercek ~100 ms).
    // En kucuk degeri kullanan zamanlayici bunu 250 parca (5 sn) tuttu: hedef ~140 ms, ~90 kesinti.
    val random = Random(7)
    val delays = List(600) { 57_000L + random.nextLong(-8_000, 12_000) }
    val track = FakeTrack(halUs = 100_000) { chunk -> if (chunk == 11) 36_000 else if (chunk == 10) 53_000 else 100_000 }
    val scheduler = PlayoutScheduler(rate)
    run(track, scheduler, delays, skipUnderrunChunks = 50)
    assertEquals(0, track.underruns)
  }

  /** [start]'tan baslayan [lengthUs]'lik takilma: o araliktaki parcalar takilma bitince hep birden gelir. */
  private fun stall(delays: MutableList<Long>, start: Int, lengthUs: Long) {
    val chunks = (lengthUs / chunkUs).toInt()
    for (i in start until start + chunks) delays[i] = delays[i] + (start + chunks - i) * chunkUs
  }

  @Test
  fun `ag takilmasindan sonra biriken gecikme bekleme suresi ve erime sonunda eritilir`() {
    val delays = MutableList(8_000) { 40_000L }
    stall(delays, 500, 400_000)
    val scheduler = PlayoutScheduler(rate)
    val latencies = run(FakeTrack(halUs = 30_000), scheduler, delays)

    val before = latencies[480]
    // Bekleme suresi icinde pay korunur
    assertTrue("pay korunmali: ${scheduler.stallReserveMs}", latencies[1_500] > before + 300_000)
    val after = latencies.subList(7_800, 8_000)
    assertTrue("takilmadan once/sonra: $before / ${after.max()}", after.max() <= before + PlayoutScheduler.LATE_TOLERANCE_US)
    assertEquals(0, scheduler.stallReserveMs)
  }

  @Test
  fun `tekrarlayan takilmalarda ilkinden sonra kesinti olmaz`() {
    val random = Random(7)
    val delays = MutableList(5_000) { 40_000L + random.nextLong(0, 15_000) }
    // ~22 sn'de bir 220 ms takilma (olcumdeki desen)
    val stalls = (600 until 5_000 step 1_100).toList()
    for (s in stalls) stall(delays, s, 220_000)
    val firstStallEnd = stalls.first() + 20

    val track = FakeTrack(halUs = 90_000)
    val scheduler = PlayoutScheduler(rate)
    run(track, scheduler, delays, skipUnderrunChunks = firstStallEnd)

    assertEquals("ilk takilmadan sonra kesinti", 0, track.underruns)
    assertTrue("pay takilmayi kapsamali: ${scheduler.stallReserveMs}", scheduler.stallReserveMs >= 180)
  }

  @Test
  fun `hedef ses tamponunun kapasitesini asmaz`() {
    val random = Random(11)
    val delays = MutableList(4_000) { 40_000L + random.nextLong(0, 15_000) }
    for (s in (600 until 4_000 step 1_100)) stall(delays, s, 280_000)
    val track = FakeTrack(halUs = 90_000)
    val scheduler = PlayoutScheduler(rate).apply { trackCapacityUs = 250_000 }
    run(track, scheduler, delays)

    assertTrue("tampon dolulugu ${track.maxQueuedUs} µs", track.maxQueuedUs <= 250_000)
    assertTrue("hedef ${scheduler.targetUs} µs", scheduler.targetUs <= 90_000 + 250_000 - chunkUs - PlayoutScheduler.CAPACITY_SAFETY_US)
  }

  @Test
  fun `iyi agda takilma payi sifir kalir`() {
    val random = Random(3)
    val delays = List(3_000) { 50_000L + random.nextLong(-20_000, 40_000) }
    val scheduler = PlayoutScheduler(rate)
    run(FakeTrack(halUs = 100_000), scheduler, delays)
    assertEquals(0, scheduler.stallReserveMs)
  }

  @Test
  fun `isinma bitene kadar hicbir sey eklenmez veya atilmaz`() {
    val scheduler = PlayoutScheduler(rate)
    repeat(PlayoutScheduler.WARMUP_CHUNKS - 1) {
      assertEquals(PlayoutScheduler.Decision.WRITE, scheduler.decide(0, 50_000, 60_000, 0, chunkFrames))
    }
    assertEquals(0L, scheduler.targetUs)
  }

  @Test
  fun `bos tamponla gelen ilk parcalarin onune sessizlik eklenir`() {
    val scheduler = PlayoutScheduler(rate)
    // Gecikmeler 10..100 ms; son parca hemen calarsa hedefin cok altinda kalir
    var decision = PlayoutScheduler.Decision.WRITE
    for (i in 0 until 20) {
      val delay = if (i % 2 == 0) 10_000L else 100_000L
      decision = scheduler.decide(captureUs = 0, nowUs = delay, predictedPlayUs = delay + 5_000, bufferedUs = 0, chunkFrames = chunkFrames)
    }
    assertTrue(decision.silenceFrames > 0)
    assertEquals(0, decision.trimFrames)
  }
}
