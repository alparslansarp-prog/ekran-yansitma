package com.ekranyansitma.sender.pairing

import com.ekranyansitma.protocol.ControlMessage.PairReason
import com.ekranyansitma.protocol.Discovery
import com.ekranyansitma.protocol.Protocol
import com.ekranyansitma.protocol.pairing.PinExchange.SenderOutcome
import com.ekranyansitma.sender.discovery.FoundReceiver
import com.ekranyansitma.sender.pairing.PinPairingController.Notice
import com.ekranyansitma.sender.pairing.PinPairingController.State
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ekran akisi; ag yerine sahte TV, is parcacigi yerine dogrudan calistirma. */
class PinPairingControllerTest {
  private val tv = FoundReceiver("Salon TV (3bfa)", Discovery.Receiver("Salon TV", "3bfa-id", Protocol.VERSION), "192.168.1.20", 47801)
  private val tvFp = "e".repeat(64)

  /** Sirayla verilecek deneme sonuclari; her baglanti bir sonrakini tuketir. */
  private inner class FakeTv(vararg outcomes: () -> SenderOutcome) : PinPairingController.Opener {
    val queue = ArrayDeque(outcomes.toList())
    var opened = 0
    var closed = 0
    val pins = mutableListOf<String>()

    override fun open(host: String, port: Int): PinPairingController.Opened {
      opened++
      return PinPairingController.Opened.WaitingForPin(object : PinPairingController.PinSession {
        override val receiverFingerprint = tvFp

        override fun submit(pin: String): SenderOutcome {
          pins += pin
          return queue.removeFirst()()
        }

        override fun close() {
          closed++
        }
      })
    }
  }

  private val stored = mutableListOf<String>()

  private fun controller(fake: PinPairingController.Opener, store: (String) -> Unit = { stored += it }) =
    PinPairingController(fake, { _, fp -> store(fp) }, executor = { it.run() }, closer = { it.close() })

  @Test
  fun `dogru PIN ile eslesir ve TV'nin TLS parmak izi kaydedilir`() {
    val fake = FakeTv({ SenderOutcome.Paired })
    val c = controller(fake)
    c.start(tv)
    assertEquals(State.EnterPin("Salon TV"), c.state.value)
    c.submit(tv, "123456")
    assertEquals(State.Paired("Salon TV"), c.state.value)
    assertEquals(listOf(tvFp), stored)
    assertEquals(1, fake.closed)
  }

  @Test
  fun `yanlis PIN'de yeniden baglanir ve kalan hakki gosterir, uc yanlista yeni PIN uyarisi`() {
    val fake = FakeTv(
      { SenderOutcome.Rejected(PairReason.WRONG_PIN, 2) },
      { SenderOutcome.Rejected(PairReason.WRONG_PIN, 1) },
      { SenderOutcome.Rejected(PairReason.PIN_RENEWED, null) },
      { SenderOutcome.Paired },
    )
    val c = controller(fake)
    c.start(tv)
    c.submit(tv, "111111")
    assertEquals(State.EnterPin("Salon TV", Notice.WrongPin(2)), c.state.value)
    c.submit(tv, "222222")
    assertEquals(State.EnterPin("Salon TV", Notice.WrongPin(1)), c.state.value)
    c.submit(tv, "333333")
    assertEquals(State.EnterPin("Salon TV", Notice.Renewed), c.state.value)
    c.submit(tv, "444444")
    assertEquals(State.Paired("Salon TV"), c.state.value)
    assertEquals(4, fake.opened)
    assertEquals(4, fake.closed)
    assertEquals(listOf("111111", "222222", "333333", "444444"), fake.pins)
  }

  @Test
  fun `ucuncu yanlista TV PIN yolunu kilitlerse yeniden baglanmaz, bekleme suresini gosterir`() {
    val fake = FakeTv(
      { SenderOutcome.Rejected(PairReason.WRONG_PIN, 2) },
      { SenderOutcome.Rejected(PairReason.WRONG_PIN, 1) },
      { SenderOutcome.Rejected(PairReason.PIN_RENEWED, null, retryAfterSec = 30) },
    )
    val c = controller(fake)
    c.start(tv)
    c.submit(tv, "111111")
    c.submit(tv, "222222")
    c.submit(tv, "333333")
    assertEquals(State.Failed("Salon TV", PinPairingController.Error.LOCKED_AFTER_WRONG, retryAfterSec = 30), c.state.value)
    // Kilitli TV'ye hemen yeniden baglanilmaz
    assertEquals(3, fake.opened)
    assertEquals(3, fake.closed)
    assertTrue(stored.isEmpty())
  }

  @Test
  fun `PIN yolu kilitliyken kalan sure gosterilir ve kayit yok`() {
    val fake = FakeTv({ SenderOutcome.Rejected(PairReason.LOCKED, null, retryAfterSec = 12) })
    val c = controller(fake)
    c.start(tv)
    c.submit(tv, "123456")
    assertEquals(State.Failed("Salon TV", PinPairingController.Error.LOCKED, retryAfterSec = 12), c.state.value)
    assertEquals(1, fake.opened)
    assertTrue(stored.isEmpty())
  }

  @Test
  fun `TV mesgulse hata ve kayit yok`() {
    val c = controller(FakeTv({ SenderOutcome.Rejected(PairReason.BUSY, null) }))
    c.start(tv)
    c.submit(tv, "123456")
    assertEquals(State.Failed("Salon TV", PinPairingController.Error.BUSY), c.state.value)
    assertTrue(stored.isEmpty())
  }

  @Test
  fun `alici onayi tutmazsa kaydedilmez`() {
    val c = controller(FakeTv({ SenderOutcome.ReceiverNotVerified }))
    c.start(tv)
    c.submit(tv, "123456")
    assertEquals(State.Failed("Salon TV", PinPairingController.Error.NOT_VERIFIED), c.state.value)
    assertTrue(stored.isEmpty())
  }

  @Test
  fun `PIN girisi uzun surup baglanti koptuysa yeniden baglanir`() {
    val fake = FakeTv({ throw IOException("Read timed out") }, { SenderOutcome.Paired })
    val c = controller(fake)
    c.start(tv)
    c.submit(tv, "123456")
    assertEquals(State.EnterPin("Salon TV", Notice.TimedOut), c.state.value)
    c.submit(tv, "123456")
    assertEquals(State.Paired("Salon TV"), c.state.value)
  }

  @Test
  fun `TV'ye ulasilamazsa ag hatasi`() {
    val c = controller(PinPairingController.Opener { _, _ -> throw IOException("No route to host") })
    c.start(tv)
    assertEquals(State.Failed("Salon TV", PinPairingController.Error.NETWORK, "No route to host"), c.state.value)
  }

  @Test
  fun `iptal baglantiyi kapatir ve PIN gonderilmez`() {
    val fake = FakeTv({ SenderOutcome.Paired })
    val c = controller(fake)
    c.start(tv)
    c.cancel()
    assertEquals(State.Idle, c.state.value)
    assertEquals(1, fake.closed)
    c.submit(tv, "123456")
    assertTrue(fake.pins.isEmpty())
    assertTrue(stored.isEmpty())
  }

  @Test
  fun `kayit hata verirse eslesmis sayilmaz`() {
    val c = controller(FakeTv({ SenderOutcome.Paired })) { throw IllegalStateException("disk dolu") }
    c.start(tv)
    c.submit(tv, "123456")
    assertEquals(State.Failed("Salon TV", PinPairingController.Error.STORE, "disk dolu"), c.state.value)
  }

  @Test
  fun `ekran koruyucu uyarisi TV uyaninca kalkar`() {
    var dreaming = true
    val inner = FakeTv({ SenderOutcome.Paired })
    val c = controller(object : PinPairingController.Opener {
      override fun open(host: String, port: Int) = PinPairingController.Opened.WaitingForPin(
        (inner.open(host, port) as PinPairingController.Opened.WaitingForPin).session,
        screensaver = true,
      )

      override fun screensaverActive(host: String, port: Int) = dreaming
    })
    c.start(tv)
    c.refreshScreensaver(tv)
    assertEquals(State.EnterPin("Salon TV", screensaver = true), c.state.value)
    dreaming = false
    c.refreshScreensaver(tv)
    assertEquals(State.EnterPin("Salon TV"), c.state.value)
  }
}
