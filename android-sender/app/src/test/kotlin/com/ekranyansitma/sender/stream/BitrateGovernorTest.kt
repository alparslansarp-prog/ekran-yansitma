package com.ekranyansitma.sender.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BitrateGovernorTest {
  private val ms = 1_000L

  @Test
  fun `normal yazmada degisiklik yok`() {
    val g = BitrateGovernor()
    assertNull(g.onVideoWrite(nowUs = 0, ageUs = 40 * ms, writeUs = 5 * ms))
    assertNull(g.tick(10_000 * ms))
    assertEquals(1f, g.scale)
  }

  @Test
  fun `sikismada 0,7 ile duser, 500 ms icinde ikinci kez dusmez`() {
    val g = BitrateGovernor()
    assertEquals(0.7f, g.onVideoWrite(0, 40 * ms, 50 * ms)!!, 1e-6f)
    assertNull(g.onVideoWrite(200 * ms, 150 * ms, 5 * ms))
    assertEquals(0.49f, g.onStaleDrop(600 * ms)!!, 1e-6f)
  }

  @Test
  fun `500 ms icinde ikinci sikisma dusurmez ama geri cikisi erteler`() {
    val g = BitrateGovernor()
    g.onStaleDrop(0)
    assertNull(g.onVideoWrite(400 * ms, 120 * ms, 1 * ms))
    assertNull(g.tick(3_200 * ms)) // 0,4 + 3 = 3,4 sn dolmadi
    assertEquals(0.725f, g.tick(3_650 * ms)!!, 1e-4f)
  }

  @Test
  fun `alt sinirin altina inmez`() {
    val g = BitrateGovernor(minScale = 0.25f)
    var t = 0L
    repeat(20) { g.onStaleDrop(t); t += 600 * ms }
    assertEquals(0.25f, g.scale, 1e-6f)
  }

  @Test
  fun `3 sn sikismasizliktan sonra saniyede yuzde 10 geri cikar`() {
    val g = BitrateGovernor()
    g.onStaleDrop(0) // 0,7
    assertNull(g.tick(2_900 * ms))
    // 3 sn dolmadan yeni sikisma: yeniden duser ve geri cikis sayaci bastan baslar
    assertEquals(0.49f, g.onVideoWrite(2_950 * ms, 120 * ms, 1 * ms)!!, 1e-6f)
    assertNull(g.tick(5_900 * ms))
    assertEquals(0.515f, g.tick(6_200 * ms)!!, 1e-4f) // 2,95 + 3 = 5,95'ten 1 adim (250 ms) = +0,025
    assertEquals(1f, g.tick(60_000 * ms)!!, 1e-6f)
    assertNull(g.tick(61_000 * ms))
  }

  /** Her anahtar kare yazmayi 30 ms'den uzun bloke eder (olcum: 45-130 ms); aradaki kareler sorunsuzdur. */
  private fun runWithKeyframes(intervalSec: Int, totalSec: Int = 120): List<Float> {
    val g = BitrateGovernor()
    val scales = mutableListOf<Float>()
    val frameUs = 1_000_000L / 60
    var t = 0L
    while (t < totalSec * 1_000_000L) {
      val keyframe = t % (intervalSec * 1_000_000L) < frameUs
      g.onVideoWrite(t, ageUs = 20 * ms, writeUs = if (keyframe) 100 * ms else 2 * ms)
      g.tick(t)
      scales += g.scale
      t += frameUs
    }
    return scales
  }

  @Test
  fun `duzenli gelen buyuk anahtar karelerle en alt degerde kalmaz`() {
    val scales = runWithKeyframes(com.ekranyansitma.sender.capture.EncoderConfig.DEFAULT_KEYFRAME_INTERVAL_SEC)
    val steady = scales.drop(scales.size / 2)
    // Her anahtar kareden once tam hiza donmus olmali; ortalama da tam hiza yakin
    assertEquals(1f, steady.max(), 1e-6f)
    org.junit.Assert.assertTrue("en dusuk ${steady.min()}", steady.min() >= 0.69f)
    org.junit.Assert.assertTrue("ortalama ${steady.average()}", steady.average() > 0.8)
  }

  @Test
  fun `2 sn aralikla en alt degere cakilirdi (eski davranisin kaydi)`() {
    val steady = runWithKeyframes(intervalSec = 2).let { it.drop(it.size / 2) }
    assertEquals(0.25f, steady.max(), 1e-6f)
  }
}
