package com.ekranyansitma.receiver.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InputPtsQueueTest {

  private val rate = 48_000
  private val chunkFrames = 960
  private val chunkUs = 20_000L

  @Test
  fun `atilan parcadan sonra gercek pts korunur ve kod cozucu sapmasi olculur`() {
    val queue = InputPtsQueue()
    // 3. parca gondericide atildi: pts 40 ms yok
    val inputs = listOf(0L, 20_000L, 60_000L, 80_000L)
    inputs.forEach(queue::add)
    val real = inputs.indices.map { queue.take(codecPtsUs = it * chunkUs) }
    assertEquals(inputs, real)
    assertEquals(-20_000L, queue.codecDriftUs)
  }

  @Test
  fun `kayit yoksa kod cozucunun ptssi kullanilir ve temizleme eski kaydi birakmaz`() {
    val queue = InputPtsQueue()
    queue.add(5)
    queue.clear()
    assertEquals(123L, queue.take(123))
  }

  /**
   * 10 dakikalik oturum; gonderici her 500 parcada birini atar (olcumde 5 sn'de 1-3). Kod cozucu pts'yi
   * ornek sayarak uretir. Son hedef gecikmeyi dondurur (µs).
   */
  private fun targetAfterDrops(useRealPts: Boolean): Long {
    val scheduler = PlayoutScheduler(rate)
    val queue = InputPtsQueue()
    var queueEndUs = 0L
    var decoded = 0L
    for (i in 0 until 30_000) {
      if (i % 500 == 499) continue
      val capture = i * chunkUs
      val now = capture + 70_000
      queue.add(capture)
      val codecPts = decoded++ * chunkUs
      val real = queue.take(codecPts)
      val start = maxOf(now, queueEndUs)
      val d = scheduler.decide(if (useRealPts) real else codecPts, now, start + 20_000, maxOf(0, queueEndUs - now), chunkFrames)
      queueEndUs = start + (d.silenceFrames + chunkFrames - d.trimFrames) * 1_000_000L / rate
    }
    return scheduler.targetUs
  }

  @Test
  fun `parca atilan uzun oturumda hedef gecikme buyumez`() {
    // 70 ag + 20 donanim + 20 parca + 15 pay
    assertEquals(125_000.0, targetAfterDrops(useRealPts = true).toDouble(), 5_000.0)
    // Hatanin kendisi: kod cozucunun ptssi kullanilsaydi hedef tirmanirdi
    assertTrue(targetAfterDrops(useRealPts = false) > 500_000)
  }
}
