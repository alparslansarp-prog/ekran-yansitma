package com.ekranyansitma.sender.ui.main

import com.ekranyansitma.protocol.Discovery
import com.ekranyansitma.protocol.Protocol
import com.ekranyansitma.protocol.pairing.PairingRecords
import com.ekranyansitma.sender.discovery.FoundReceiver
import com.ekranyansitma.sender.stream.LinkStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeTargetTest {
  private fun found(id: String, name: String = "TV $id", version: Int = Protocol.VERSION) =
    FoundReceiver("$name ($id)", Discovery.Receiver(name, id, version), "192.168.1.20", 47801)

  private fun paired(vararg ids: String) =
    ids.fold(PairingRecords()) { records, id -> records.pair("TV $id", id.repeat(64), nowMs = 1L, id = id) }

  private val hidden = LastReceiver("192.168.1.9:47801#" + "c".repeat(64), "Eski TV", "c")

  @Test
  fun `eslesmis TV agdaysa o one cikar`() {
    val tv = found("a")
    assertEquals(HomeTarget.Ready(tv), HomeTarget.pick(listOf(found("b"), tv), paired("a"), lastId = null, hidden = null))
  }

  @Test
  fun `birden cok eslesmis TV varsa son baglanilan one cikar`() {
    val a = found("a")
    val b = found("b")
    assertEquals(HomeTarget.Ready(b), HomeTarget.pick(listOf(a, b), paired("a", "b"), lastId = "b", hidden = null))
    assertEquals(HomeTarget.Ready(a), HomeTarget.pick(listOf(a, b), paired("a", "b"), lastId = "yok", hidden = null))
  }

  @Test
  fun `agda eslesmis TV yoksa gorunmeyen son TV gosterilir`() {
    assertEquals(HomeTarget.Hidden(hidden), HomeTarget.pick(listOf(found("b")), paired("c"), lastId = "c", hidden = hidden))
  }

  @Test
  fun `eslesme yoksa hedef yok`() {
    assertEquals(HomeTarget.None, HomeTarget.pick(listOf(found("b")), PairingRecords(), lastId = null, hidden = null))
    assertEquals(HomeTarget.None, HomeTarget.pick(emptyList(), PairingRecords(), lastId = null, hidden = null))
  }

  @Test
  fun `surumu uyumsuz TV one cikmaz`() {
    val old = found("a", version = Protocol.VERSION + 1)
    assertEquals(HomeTarget.None, HomeTarget.pick(listOf(old), paired("a"), lastId = "a", hidden = null))
  }

  @Test
  fun `baglanti yokken baslik bekleme durumunu gosterir`() {
    assertEquals(true, linkWaiting(null))
    assertEquals(true, linkWaiting(LinkStatus(connected = false)))
    assertEquals(true, linkWaiting(LinkStatus(connected = false, screensaver = true)))
    assertEquals(false, linkWaiting(LinkStatus(connected = true)))
    // Ekran koruyucu acikken baglanti vardir: baslik "YANSITILIYOR" kalir, uyari ayrica gosterilir
    assertEquals(false, linkWaiting(LinkStatus(connected = true, screensaver = true)))
  }
}
