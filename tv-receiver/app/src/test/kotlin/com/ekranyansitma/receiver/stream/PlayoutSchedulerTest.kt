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
  private inner class FakeTrack(val halUs: Long) {
    var queueEndUs = 0L
    var underruns = 0

    fun write(nowUs: Long, scheduler: PlayoutScheduler, captureUs: Long, countUnderrun: Boolean): Long {
      if (queueEndUs in 1 until nowUs && countUnderrun) underruns++
      val start = maxOf(nowUs, queueEndUs)
      val d = scheduler.decide(captureUs, nowUs, start + halUs, maxOf(0, queueEndUs - nowUs), chunkFrames)
      val silenceUs = d.silenceFrames * 1_000_000L / rate
      val keptUs = (chunkFrames - d.trimFrames) * 1_000_000L / rate
      queueEndUs = start + silenceUs + keptUs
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
  fun `ag takilmasindan sonra biriken gecikme eritilir`() {
    val delays = MutableList(1_500) { 40_000L }
    // 400 ms takilma: bu parcalar gec gelir, sonra hepsi birden
    for (i in 500 until 520) delays[i] = 40_000L + (520 - i) * chunkUs
    val scheduler = PlayoutScheduler(rate)
    val latencies = run(FakeTrack(halUs = 30_000), scheduler, delays)

    val before = latencies[480]
    val after = latencies.subList(1_300, 1_500)
    assertTrue("takilmadan once/sonra: $before / ${after.max()}", after.max() <= before + PlayoutScheduler.LATE_TOLERANCE_US)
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
