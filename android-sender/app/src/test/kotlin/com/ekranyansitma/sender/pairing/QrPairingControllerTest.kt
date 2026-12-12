package com.ekranyansitma.sender.pairing

import com.ekranyansitma.protocol.ControlMessage.PairReason
import com.ekranyansitma.protocol.ProtocolException
import com.ekranyansitma.protocol.pairing.QrPayload
import com.ekranyansitma.sender.pairing.QrPairingController.Error
import com.ekranyansitma.sender.pairing.QrPairingController.Result
import com.ekranyansitma.sender.pairing.QrPairingController.State
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** QR ekran akisi; ag yerine sahte TV, is parcacigi yerine dogrudan calistirma. */
class QrPairingControllerTest {
  private val id = "3bfa1c2d-0000-4000-8000-0123456789ab"
  private val fp = "e".repeat(64)
  private val qr = QrPayload(id, "192.168.16.130", 47801, fp, ByteArray(32) { 1 }, "Salon TV").encode()
  private val stored = mutableListOf<QrPairingController.Paired>()
  private val seen = mutableListOf<QrPayload>()

  private fun controller(store: (QrPairingController.Paired) -> Unit = { stored += it }, tv: (QrPayload) -> Result) =
    QrPairingController({ p -> seen += p; tv(p) }, store, executor = { it.run() })

  @Test
  fun `gecerli QR ile eslesir, TV QR'daki bilgilerle kaydedilir ve hedef hazirlanir`() {
    val c = controller { Result.Paired }
    c.start(qr)
    val done = c.state.value as State.Done
    assertEquals(QrPairingController.Paired("Salon TV", id, "192.168.16.130", 47801, fp), done.paired)
    assertEquals("192.168.16.130:47801#$fp", done.paired.target)
    assertEquals(listOf(done.paired), stored)
    assertEquals(fp, seen.single().fingerprint)
  }

  @Test
  fun `baska bir QR hic baglanmadan reddedilir`() {
    val c = controller { error("baglanilmamali") }
    c.start("https://ornek.com/kampanya")
    assertEquals(State.Failed(Error.NOT_OURS), c.state.value)
    c.start(qr.replace("v=1", "v=9"))
    assertEquals(State.Failed(Error.UNREADABLE), c.state.value)
    assertTrue(seen.isEmpty())
  }

  @Test
  fun `suresi dolmus veya kullanilmis QR icin yeniden tarama istenir, kayit yapilmaz`() {
    val c = controller { Result.Rejected(PairReason.QR_INVALID) }
    c.start(qr)
    assertEquals(State.Failed(Error.EXPIRED), c.state.value)
    assertTrue(stored.isEmpty())
  }

  @Test
  fun `adreste baska cihaz varsa eslesmez`() {
    val c = controller { throw WrongReceiverException() }
    c.start(qr)
    assertEquals(State.Failed(Error.WRONG_TV), c.state.value)
    assertTrue(stored.isEmpty())
  }

  @Test
  fun `ag ve protokol hatalari ayri bildirilir`() {
    controller { throw IOException("No route to host") }.also {
      it.start(qr)
      assertEquals(State.Failed(Error.NETWORK, "No route to host"), it.state.value)
    }
    controller { throw ProtocolException("surum") }.also {
      it.start(qr)
      assertEquals(State.Failed(Error.REJECTED, "surum"), it.state.value)
    }
  }

  @Test
  fun `kayit basarisizsa eslesti denmez`() {
    val c = controller(store = { throw IllegalStateException("disk dolu") }) { Result.Paired }
    c.start(qr)
    assertEquals(State.Failed(Error.STORE, "disk dolu"), c.state.value)
  }

  @Test
  fun `pencere kapaninca suren denemenin sonucu yok sayilir`() {
    val pending = mutableListOf<Runnable>()
    val c = QrPairingController({ Result.Paired }, { stored += it }, executor = { pending += it })
    c.start(qr)
    assertEquals(State.Connecting("Salon TV"), c.state.value)
    c.reset()
    pending.forEach(Runnable::run)
    assertEquals(State.Idle, c.state.value)
  }
}
