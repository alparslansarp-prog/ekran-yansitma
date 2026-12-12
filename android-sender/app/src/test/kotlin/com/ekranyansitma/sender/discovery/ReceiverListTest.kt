package com.ekranyansitma.sender.discovery

import com.ekranyansitma.protocol.Discovery
import com.ekranyansitma.protocol.Protocol
import com.ekranyansitma.protocol.pairing.PairingRecords
import java.net.InetAddress
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiverListTest {
  private fun found(service: String, name: String, host: String = "192.168.1.20") =
    FoundReceiver(service, Discovery.Receiver(name, UUID.randomUUID().toString(), Protocol.VERSION), host, 47801)

  private fun ip(text: String) = InetAddress.getByName(text)

  @Test
  fun `IPv4 adres secilir, IPv6 ve dongu adresi atlanir`() {
    assertEquals("192.168.1.20", ReceiverList.pickHost(listOf(ip("fe80::1"), ip("127.0.0.1"), ip("192.168.1.20"))))
    assertNull(ReceiverList.pickHost(listOf(ip("fe80::1"))))
    assertNull(ReceiverList.pickHost(emptyList()))
  }

  @Test
  fun `ayni servis guncellenir, liste ada gore sirali`() {
    var list = emptyList<FoundReceiver>()
    list = ReceiverList.upsert(list, found("Salon TV (aaaa)", "Salon TV"))
    list = ReceiverList.upsert(list, found("Mutfak (bbbb)", "Mutfak"))
    list = ReceiverList.upsert(list, found("Salon TV (aaaa)", "Salon TV", host = "192.168.1.99"))
    assertEquals(listOf("Mutfak", "Salon TV"), list.map { it.info.name })
    assertEquals("192.168.1.99", list[1].host)
  }

  @Test
  fun `ayni adli iki TV ayri kalir`() {
    var list = ReceiverList.upsert(emptyList(), found("TV (aaaa)", "TV"))
    list = ReceiverList.upsert(list, found("TV (bbbb)", "TV"))
    assertEquals(2, list.size)
  }

  @Test
  fun `kaybolan servis listeden cikar`() {
    val list = ReceiverList.upsert(ReceiverList.upsert(emptyList(), found("A (1111)", "A")), found("B (2222)", "B"))
    assertEquals(listOf("B"), ReceiverList.remove(list, "A (1111)").map { it.info.name })
    assertEquals(2, ReceiverList.remove(list, "yok").size)
  }

  @Test
  fun `secilen TV adresi doldurur, yazili parmak izi korunur`() {
    val tv = found("Salon TV (aaaa)", "Salon TV", host = "192.168.16.130")
    val fp = "ab".repeat(32)
    assertEquals("192.168.16.130:47801#$fp", ReceiverList.targetFor(tv, "10.0.0.5#$fp"))
    assertEquals("192.168.16.130:47801#", ReceiverList.targetFor(tv, ""))
  }

  @Test
  fun `kayitli TV secilince parmak izi kayittan gelir`() {
    val tv = found("Salon TV (aaaa)", "Salon TV", host = "192.168.16.130")
    val other = found("Yatak TV (bbbb)", "Yatak TV")
    val fp = "cd".repeat(32)
    val records = PairingRecords().pair("Salon TV", fp, 1, id = tv.info.id)
    assertEquals("192.168.16.130:47801#$fp", ReceiverList.targetFor(tv, "10.0.0.5#" + "ab".repeat(32), records))
    assertEquals("192.168.1.20:47801#", ReceiverList.targetFor(other, "", records))
    assertTrue(ReceiverList.isKnown(tv, records))
    assertFalse(ReceiverList.isKnown(other, records))
  }
}
