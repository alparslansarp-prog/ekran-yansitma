package com.ekranyansitma.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ClockSyncTest {

  @Test
  fun `simetrik agda saat farki tam bulunur`() {
    // Alicinin saati 1 sn ileride, her yon 2 ms, alici 0,5 ms isliyor
    val offset = 1_000_000L
    val t0 = 10_000L
    val t1 = t0 + 2_000 + offset
    val t2 = t1 + 500
    val t3 = t2 - offset + 2_000
    assertEquals(ClockSample(offsetUs = offset, roundTripUs = 4_000), ClockSync.sample(t0, t1, t2, t3))
  }

  @Test
  fun `asimetrik agda hata gidis-donusun yarisini gecmez`() {
    // Gidis 1 ms, donus 9 ms: gercek fark 0 ama tahmin (1-9)/2 = -4 ms sapar
    val sample = ClockSync.sample(t0 = 0, t1 = 1_000, t2 = 1_000, t3 = 10_000)
    assertEquals(10_000, sample.roundTripUs)
    assertEquals(-4_000, sample.offsetUs)
  }

  @Test
  fun `pong mesajindan ornek alinir`() {
    val pong = ControlMessage.Pong(id = 1, t0 = 0, t1 = 5_000, t2 = 5_000)
    assertEquals(ClockSample(offsetUs = 0, roundTripUs = 10_000), ClockSync.sample(pong, t3 = 10_000))
  }

  @Test
  fun `en kisa gidis-donuslu ornek secilir`() {
    val samples = listOf(ClockSample(100, 9_000), ClockSample(10, 2_000), ClockSample(50, 5_000))
    assertEquals(ClockSample(10, 2_000), ClockSync.best(samples))
    assertNull(ClockSync.best(emptyList()))
  }

  @Test
  fun `zaman sirasi bozuk ornek reddedilir`() {
    assertFailsWith<IllegalArgumentException> { ClockSync.sample(t0 = 10, t1 = 0, t2 = 0, t3 = 5) }
    assertFailsWith<IllegalArgumentException> { ClockSync.sample(t0 = 0, t1 = 10, t2 = 5, t3 = 20) }
  }
}
