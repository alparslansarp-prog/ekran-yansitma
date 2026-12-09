package com.ekranyansitma.protocol.pairing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PinPairingTest {
  private val senderFp = "a".repeat(64)
  private val receiverFp = "b".repeat(64)

  /** Iki tarafi mesajlari birbirine aktararak calistirir; (gonderici dogruladi mi, alici dogruladi mi). */
  private fun run(sender: PinPairing, receiver: PinPairing): Pair<Boolean, Boolean> {
    val s1 = sender.round1()
    val r1 = receiver.round1()
    val s2 = sender.round2(r1)
    val r2 = receiver.round2(s1)
    val sTag = sender.confirmationTag(r2)
    val rTag = receiver.confirmationTag(s2)
    return sender.verify(rTag) to receiver.verify(sTag)
  }

  @Test
  fun `ayni PIN ile iki taraf da dogrular`() {
    val result = run(
      PinPairing(PinPairing.Role.SENDER, "042917", senderFp, receiverFp),
      PinPairing(PinPairing.Role.RECEIVER, "042917", senderFp, receiverFp),
    )
    assertEquals(true to true, result)
  }

  @Test
  fun `yanlis PIN ile iki taraf da reddeder`() {
    val result = run(
      PinPairing(PinPairing.Role.SENDER, "042918", senderFp, receiverFp),
      PinPairing(PinPairing.Role.RECEIVER, "042917", senderFp, receiverFp),
    )
    assertEquals(false to false, result)
  }

  @Test
  fun `araya giren TLS ucu (farkli parmak izleri) PIN dogru olsa da yakalanir`() {
    // Saldirgan J-PAKE mesajlarini oldugu gibi aktariyor; ama gonderici saldirganin sertifikasini gordu
    val attackerFp = "c".repeat(64)
    val result = run(
      PinPairing(PinPairing.Role.SENDER, "042917", senderFp, attackerFp),
      PinPairing(PinPairing.Role.RECEIVER, "042917", attackerFp, receiverFp),
    )
    assertEquals(false to false, result)
  }

  @Test
  fun `kendi mesajini geri yansitmak reddedilir`() {
    val sender = PinPairing(PinPairing.Role.SENDER, "111111", senderFp, receiverFp)
    val own = sender.round1()
    assertFailsWith<PairingException> { sender.round2(own) }
  }

  @Test
  fun `bozulmus mesaj reddedilir`() {
    val sender = PinPairing(PinPairing.Role.SENDER, "111111", senderFp, receiverFp)
    val receiver = PinPairing(PinPairing.Role.RECEIVER, "111111", senderFp, receiverFp)
    sender.round1()
    val r1 = receiver.round1()
    r1[r1.size - 5] = (r1[r1.size - 5].toInt() xor 0x01).toByte() // kanitin son baytlarindan biri
    assertFailsWith<PairingException> { sender.round2(r1) }
  }

  @Test
  fun `eksik veya cop mesaj reddedilir`() {
    val sender = PinPairing(PinPairing.Role.SENDER, "111111", senderFp, receiverFp)
    sender.round1()
    assertFailsWith<PairingException> { sender.round2(ByteArray(10)) }
    val sender2 = PinPairing(PinPairing.Role.SENDER, "111111", senderFp, receiverFp)
    sender2.round1()
    assertFailsWith<PairingException> { sender2.round2(ByteArray(0)) }
  }

  @Test
  fun `onay yanlis sirayla istenemez`() {
    val sender = PinPairing(PinPairing.Role.SENDER, "111111", senderFp, receiverFp)
    assertFailsWith<IllegalStateException> { sender.verify(ByteArray(32)) }
  }

  @Test
  fun `PIN bicimi`() {
    assertFailsWith<IllegalArgumentException> { PinPairing(PinPairing.Role.SENDER, "12345", senderFp, receiverFp) }
    assertFailsWith<IllegalArgumentException> { PinPairing(PinPairing.Role.SENDER, "12a456", senderFp, receiverFp) }
    repeat(50) { assertTrue(Regex("[0-9]{6}").matches(PinPairing.generatePin())) }
  }

  @Test
  fun `mesajlar makul boyutta`() {
    val sender = PinPairing(PinPairing.Role.SENDER, "111111", senderFp, receiverFp)
    val receiver = PinPairing(PinPairing.Role.RECEIVER, "111111", senderFp, receiverFp)
    val s1 = sender.round1()
    val s2 = sender.round2(receiver.round1())
    // 3072 bit sayilar: tur 1 ~2,3 KB, tur 2 ~1,2 KB; kontrol mesaji siniri 64 KB
    assertTrue(s1.size < 3_000, "tur 1: ${s1.size} bayt")
    assertTrue(s2.size < 1_500, "tur 2: ${s2.size} bayt")
    assertFalse(s1.isEmpty())
  }
}
