package com.ekranyansitma.protocol.pairing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PairingRecordsTest {
  private val fpA = "a".repeat(64)
  private val fpB = "0123456789abcdef".repeat(4)

  @Test
  fun `eslesmemis cihaz eslesmis sayilmaz`() {
    val r = PairingRecords().pair("Salon TV", fpA, nowMs = 1)
    assertTrue(r.isPaired(fpA))
    assertFalse(r.isPaired(fpB))
    assertFalse(r.isPaired(null))
    assertFalse(PairingRecords().isPaired(fpA))
  }

  @Test
  fun `eslesme silinince cihaz reddedilir`() {
    val r = PairingRecords().pair("Salon TV", fpA, 1).pair("Tablet", fpB, 2).unpair(fpA)
    assertFalse(r.isPaired(fpA))
    assertTrue(r.isPaired(fpB))
  }

  @Test
  fun `gecersiz parmak izi eslesmeye giremez`() {
    for (bad in listOf("", "A".repeat(64), "a".repeat(63), "g".repeat(64), " " + "a".repeat(63))) {
      assertFailsWith<IllegalArgumentException>(bad) { PairingRecords().pair("x", bad, 1) }
    }
  }

  @Test
  fun `yeniden eslesme tek kayit birakir, son baglanti korunur`() {
    val r = PairingRecords().pair("Eski ad", fpA, 1, id = "kimlik")
      .recordConnection(fpA, 5)
      .pair("Yeni ad", fpA, 9)
    val d = r.devices.single()
    assertEquals("Yeni ad", d.name)
    assertEquals(9, d.pairedAtMs)
    assertEquals(5, d.lastConnectedMs)
    assertEquals("kimlik", d.id)
  }

  @Test
  fun `gecmis 50 kaydi asmaz, en eskiler silinir`() {
    var r = PairingRecords().pair("TV", fpA, 0)
    for (t in 1L..120L) r = r.recordConnection(fpA, t)
    assertEquals(PairingRecords.MAX_HISTORY, r.history.size)
    assertEquals(71L, r.history.first().atMs)
    assertEquals(120L, r.history.last().atMs)
    assertEquals(120L, r.devices.single().lastConnectedMs)
  }

  @Test
  fun `eslesmemis cihazin baglantisi yazilmaz`() {
    val r = PairingRecords().pair("TV", fpA, 0)
    assertEquals(r, r.recordConnection(fpB, 5))
  }

  @Test
  fun `baglantida bildirilen ad eslesme kaydini gunceller`() {
    val r = PairingRecords().pair("Redmi Note 13 Pro", fpA, 1).pair("Tablet", fpB, 2).recordConnection(fpA, 5, "Telefonum")
    assertEquals("Telefonum", r.find(fpA)!!.name)
    assertEquals("Telefonum", r.history.last().name)
    assertEquals(1L, r.find(fpA)!!.pairedAtMs)
    assertEquals(5L, r.find(fpA)!!.lastConnectedMs)
    assertEquals("Tablet", r.find(fpB)!!.name)
    assertEquals(2, r.devices.size)
  }

  @Test
  fun `eslesmemis cihaz ad bildirerek kayit olusturamaz ve baskasinin adini degistiremez`() {
    val r = PairingRecords().pair("Telefonum", fpA, 1)
    assertEquals(r, r.recordConnection(fpB, 5, "Telefonum 2"))
    assertFalse(r.recordConnection(fpB, 5, "Sahte").isPaired(fpB))
  }

  @Test
  fun `bos ad kaydi degistirmez, ad temizlenir ve kisaltilir`() {
    val r = PairingRecords().pair("Telefonum", fpA, 1)
    assertEquals("Telefonum", r.recordConnection(fpA, 2).find(fpA)!!.name)
    assertEquals("Telefonum", r.recordConnection(fpA, 2, null).find(fpA)!!.name)
    assertEquals("Telefonum", r.recordConnection(fpA, 2, "  \n ").find(fpA)!!.name)
    assertEquals("YeniAd", r.recordConnection(fpA, 2, " Yeni\nAd ").find(fpA)!!.name)
    assertEquals(PairingRecords.MAX_NAME_CHARS, r.recordConnection(fpA, 2, "x".repeat(200)).find(fpA)!!.name.length)
  }

  @Test
  fun `ad temizlenir ve kisaltilir`() {
    val r = PairingRecords()
      .pair("  Oturma\nOdasi  ", fpA, 0)
      .pair("x".repeat(63) + "😀", fpB, 0)
    assertEquals("OturmaOdasi", r.find(fpA)!!.name)
    assertEquals("x".repeat(63), r.find(fpB)!!.name)
    assertEquals("Adsiz cihaz", PairingRecords().pair(" \t ", fpA, 0).devices.single().name)
  }

  @Test
  fun `kodla-coz ayni kaydi verir`() {
    val r = PairingRecords().pair("Salon TV", fpA, 1, id = "id-1").pair("Tablet", fpB, 2).recordConnection(fpA, 3)
    assertEquals(r, PairingRecords.decode(r.encode()))
    assertEquals(PairingRecords(), PairingRecords.decode(ByteArray(0)))
  }

  @Test
  fun `kayitta yalnizca bilinen gizli olmayan alanlar var`() {
    val text = PairingRecords().pair("TV", fpA, 1, id = "id-1").recordConnection(fpA, 2).encode().decodeToString()
    val keys = Regex("\"([A-Za-z]+)\":").findAll(text).map { it.groupValues[1] }.toSet()
    assertEquals(
      setOf("devices", "history", "name", "fingerprint", "pairedAtMs", "lastConnectedMs", "id", "atMs"),
      keys,
      "yeni alan eklendiyse gizli olmadigindan emin olup bu listeyi ve protokol.md 3.5'i guncelleyin",
    )
  }

  @Test
  fun `bozuk kayit hata verir, gecersiz parmak izli cihaz ayiklanir`() {
    assertFailsWith<InvalidRecordsException> { PairingRecords.decode("{bozuk".encodeToByteArray()) }
    assertFailsWith<InvalidRecordsException> { PairingRecords.decode("""{"version":99}""".encodeToByteArray()) }
    val tampered = """{"devices":[{"name":"x","fingerprint":"ELLE","pairedAtMs":1},{"name":"y","fingerprint":"$fpA","pairedAtMs":1}]}"""
    val r = PairingRecords.decode(tampered.encodeToByteArray())
    assertFalse(r.isPaired("ELLE"))
    assertTrue(r.isPaired(fpA))
    assertNull(r.find("ELLE"))
  }
}
