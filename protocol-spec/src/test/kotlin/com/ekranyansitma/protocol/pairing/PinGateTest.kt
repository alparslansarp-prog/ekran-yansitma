package com.ekranyansitma.protocol.pairing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PinGateTest {
  private var now = 1_000_000L
  private val gate = PinGate(nowMs = { now })

  @Test
  fun `PIN 6 rakam ve tekrar istenince ayni kalir`() {
    val pin = gate.currentPin()
    assertTrue(Regex("[0-9]{6}").matches(pin))
    now += 60_000
    assertEquals(pin, gate.currentPin())
    assertEquals(3, gate.attemptsLeft())
  }

  @Test
  fun `iki yanlista ayni PIN kalir, ucuncude yeni PIN`() {
    val pin = gate.currentPin()
    assertEquals(PinGate.Failure.WrongPin(2), gate.onFailure())
    assertEquals(pin, gate.currentPin())
    assertEquals(PinGate.Failure.WrongPin(1), gate.onFailure())
    assertEquals(pin, gate.currentPin())
    assertEquals(PinGate.Failure.Renewed, gate.onFailure())
    // Yeni PIN tam hakla baslar (rastgele ayni gelme olasiligi 1/1.000.000; sabit tohumla test edilmez)
    assertEquals(3, gate.attemptsLeft())
    assertEquals(PinGate.Failure.WrongPin(2), gate.onFailure())
  }

  @Test
  fun `yenilenen PIN eskisinden farkli (100 deneme)`() {
    repeat(100) {
      val before = gate.currentPin()
      repeat(3) { gate.onFailure() }
      // Cakisma olasiligi her seferinde 1e-6; 100 tekrarda pratikte sifir
      assertNotEquals(before, gate.currentPin())
    }
  }

  @Test
  fun `suresi dolan PIN yenilenir ve sayac sifirlanir`() {
    val pin = gate.currentPin()
    gate.onFailure()
    now += PinGate.LIFETIME_MS
    assertEquals(3, gate.attemptsLeft())
    val fresh = gate.currentPin()
    assertNotEquals(pin, fresh)
    assertEquals(3, gate.attemptsLeft())
  }

  @Test
  fun `dogru denemeden sonra PIN silinir, sonraki eslesme yeni PIN ister`() {
    val pin = gate.currentPin()
    gate.onFailure()
    gate.onSuccess()
    assertEquals(3, gate.attemptsLeft())
    assertNotEquals(pin, gate.currentPin())
  }

  @Test
  fun `ayni anda tek deneme`() {
    assertTrue(gate.tryAcquire())
    assertFalse(gate.tryAcquire())
    gate.release()
    assertTrue(gate.tryAcquire())
  }
}
