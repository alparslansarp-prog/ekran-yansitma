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
    assertEquals(PinGate.Failure.Renewed(30_000L), gate.onFailure())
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

  private fun exhaust(): PinGate.Failure {
    gate.currentPin()
    repeat(2) { gate.onFailure() }
    return gate.onFailure()
  }

  @Test
  fun `deneme hakki her bittiginde PIN yolu artan sure kilitlenir`() {
    assertEquals(0L, gate.lockedForMs())
    assertEquals(PinGate.Failure.Renewed(30_000L), exhaust())
    assertEquals(30_000L, gate.lockedForMs())
    now += 29_999
    assertEquals(1L, gate.lockedForMs())
    now += 1
    assertEquals(0L, gate.lockedForMs())
    assertEquals(null, gate.lockedUntilMs())
    assertEquals(PinGate.Failure.Renewed(60_000L), exhaust())
    now += 60_000
    assertEquals(PinGate.Failure.Renewed(300_000L), exhaust())
    now += 300_000
    // Ust sinir: 5 dk'da kalir
    assertEquals(PinGate.Failure.Renewed(300_000L), exhaust())
    assertEquals(now + 300_000L, gate.lockedUntilMs())
  }

  @Test
  fun `dogru PIN kilidi ve bekleme sayacini sifirlar`() {
    exhaust()
    now += 30_000
    exhaust()
    gate.onSuccess()
    assertEquals(0L, gate.lockedForMs())
    assertEquals(PinGate.Failure.Renewed(30_000L), exhaust())
  }

  @Test
  fun `bir saat yanlis deneme olmazsa bekleme sayaci sifirlanir`() {
    exhaust()
    now += 30_000
    exhaust() // 60 sn
    now += PinGate.RESET_AFTER_MS
    assertEquals(PinGate.Failure.Renewed(30_000L), exhaust())
  }
}