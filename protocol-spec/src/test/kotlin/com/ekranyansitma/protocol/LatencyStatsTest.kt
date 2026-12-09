package com.ekranyansitma.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LatencyStatsTest {

  @Test
  fun `olcum yoksa ozet yok`() {
    assertNull(LatencyStats().summary())
  }

  @Test
  fun `1-100 arasi degerlerde medyan 50 p95 95`() {
    val stats = LatencyStats()
    (100L downTo 1L).forEach { stats.add(it) } // sirasiz eklenir
    assertEquals(LatencyStats.Summary(count = 100, minUs = 1, medianUs = 50, p95Us = 95, maxUs = 100), stats.summary())
  }

  @Test
  fun `tek olcumde hepsi ayni`() {
    val stats = LatencyStats().apply { add(42_000) }
    assertEquals(LatencyStats.Summary(1, 42_000, 42_000, 42_000, 42_000), stats.summary())
  }

  @Test
  fun `yuzdelik en yakin sira ile`() {
    val sorted = listOf(10L, 20L, 30L, 40L)
    assertEquals(20, LatencyStats.percentile(sorted, 50))
    assertEquals(40, LatencyStats.percentile(sorted, 95))
    assertEquals(10, LatencyStats.percentile(sorted, 1))
  }

  @Test
  fun `reset temizler`() {
    val stats = LatencyStats().apply { add(1); reset() }
    assertNull(stats.summary())
  }

  @Test
  fun `bicim milisaniye ve nokta ondalikli`() {
    val s = LatencyStats.Summary(300, 35_100, 48_250, 61_000, 90_400)
    assertEquals("n=300 medyan=48.3 p95=61.0 min=35.1 maks=90.4 ms", s.format())
  }
}
