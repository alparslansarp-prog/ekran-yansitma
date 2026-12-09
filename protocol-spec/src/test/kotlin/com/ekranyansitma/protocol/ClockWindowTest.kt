package com.ekranyansitma.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ClockWindowTest {

  @Test
  fun `bos pencerede ornek yok`() {
    assertNull(ClockWindow().best())
  }

  @Test
  fun `en kisa gidis-donuslu ornek secilir`() {
    val w = ClockWindow(capacity = 5)
    w.add(ClockSample(offsetUs = 100, roundTripUs = 9_000))
    w.add(ClockSample(offsetUs = 200, roundTripUs = 3_000))
    w.add(ClockSample(offsetUs = 300, roundTripUs = 7_000))
    assertEquals(ClockSample(200, 3_000), w.best())
  }

  @Test
  fun `eski ornek pencereden duser`() {
    val w = ClockWindow(capacity = 2)
    w.add(ClockSample(offsetUs = 1, roundTripUs = 1_000)) // en iyi ama en eski
    w.add(ClockSample(offsetUs = 2, roundTripUs = 5_000))
    w.add(ClockSample(offsetUs = 3, roundTripUs = 4_000))
    assertEquals(ClockSample(3, 4_000), w.best())
  }
}
