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
}
