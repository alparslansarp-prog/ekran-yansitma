package com.ekranyansitma.protocol

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiscoveryTest {
  private val id = UUID.randomUUID().toString()

  private fun bytes(map: Map<String, String>): Map<String, ByteArray?> =
    map.mapValues { it.value.toByteArray(Charsets.UTF_8) }

  @Test
  fun `yayinlanan kayit geri okunur`() {
    val receiver = assertNotNull(Discovery.parse("Salon TV (${id.take(4)})", bytes(Discovery.txt(id, "Salon TV"))))
    assertEquals(Discovery.Receiver("Salon TV", id, Protocol.VERSION), receiver)
    assertTrue(receiver.compatible)
  }

  @Test
  fun `farkli surum listede kalir ama uyumsuz`() {
    val receiver = assertNotNull(Discovery.parse("TV", bytes(Discovery.txt(id, "Salon TV", version = 2))))
    assertEquals(2, receiver.version)
    assertFalse(receiver.compatible)
  }

  @Test
  fun `eksik veya bozuk alanli kayit reddedilir`() {
    assertNull(Discovery.parse("TV", bytes(mapOf("id" to id))), "surum yok")
    assertNull(Discovery.parse("TV", bytes(mapOf("v" to "1"))), "kimlik yok")
    assertNull(Discovery.parse("TV", bytes(mapOf("v" to "bir", "id" to id))), "surum sayi degil")
    assertNull(Discovery.parse("TV", bytes(mapOf("v" to "0", "id" to id))), "surum 0")
    assertNull(Discovery.parse("TV", bytes(mapOf("v" to "1", "id" to "abc"))), "kimlik UUID degil")
    assertNull(Discovery.parse("TV", bytes(mapOf("v" to "1", "id" to id.uppercase()))), "kanonik degil")
    assertNull(Discovery.parse("TV", mapOf("v" to "1".toByteArray(), "id" to null)), "degersiz anahtar")
    assertNull(Discovery.parse("  ", bytes(mapOf("v" to "1", "id" to id))), "bos ad, n yok")
    assertNull(Discovery.parse("  ", bytes(mapOf("v" to "1", "id" to id, "n" to " "))), "bos ad, n bos")
  }

  @Test
  fun `bilinmeyen TXT alanlari yok sayilir`() {
    val txt = bytes(Discovery.txt(id, "Salon TV") + ("gelecek" to "x"))
    assertNotNull(Discovery.parse("TV", txt))
  }

  @Test
  fun `gecersiz kimlik veya adla yayin yapilamaz`() {
    assertFailsWith<IllegalArgumentException> { Discovery.txt("salon", "Salon TV") }
    assertFailsWith<IllegalArgumentException> { Discovery.txt(id, " ") }
    assertFailsWith<IllegalArgumentException> { Discovery.txt(id, "Ş".repeat(40)) }
  }

  @Test
  fun `n yoksa servis adi gosterilir (v1_0_1 alicisi)`() {
    val receiver = assertNotNull(Discovery.parse("Eski TV", bytes(mapOf("v" to "1", "id" to id))))
    assertEquals("Eski TV", receiver.name)
    val blank = assertNotNull(Discovery.parse("Eski TV", bytes(mapOf("v" to "1", "id" to id, "n" to "  "))))
    assertEquals("Eski TV", blank.name)
  }

  @Test
  fun `servis adi kimlik onekiyle benzersiz ve 63 bayti asmaz`() {
    val fixed = "3bfa5de4-d67a-4ddc-8496-6b2421e1c0f8"
    assertEquals("Oturma Odası (3bfa)", Discovery.instanceName("Oturma Odası", fixed))
    val long = Discovery.instanceName("Ş".repeat(40), fixed)
    assertTrue(long.endsWith(" (3bfa)"))
    assertTrue(long.toByteArray(Charsets.UTF_8).size <= Discovery.MAX_NAME_BYTES)
  }

  @Test
  fun `servis adi temizlenir`() {
    assertEquals("Salon TV", Discovery.serviceName("  Salon\n\tTV  ", "Yedek"))
    assertEquals("Yedek", Discovery.serviceName("\u0000 \n", "Yedek"))
    assertEquals("Yedek", Discovery.serviceName(null, "Yedek"))
  }

  @Test
  fun `uzun ad 63 bayta kisalir ve cok baytli harf bolunmez`() {
    val name = Discovery.serviceName("Ş".repeat(40), "Yedek") // Ş = 2 bayt
    assertEquals(31, name.length)
    assertTrue(name.toByteArray(Charsets.UTF_8).size <= Discovery.MAX_NAME_BYTES)

    val emoji = Discovery.serviceName("📺".repeat(20), "Yedek") // 4 bayt, iki UTF-16 birimi
    assertEquals(15, emoji.codePointCount(0, emoji.length))
    assertTrue(emoji.toByteArray(Charsets.UTF_8).size <= Discovery.MAX_NAME_BYTES)
  }

  @Test
  fun `ekran koruyucu yalniz aciksa yayinlanir ve okunur`() {
    assertNull(Discovery.txt(id, "Salon TV")[Discovery.TXT_SCREENSAVER])
    assertEquals("1", Discovery.txt(id, "Salon TV", screensaver = true)[Discovery.TXT_SCREENSAVER])
    assertEquals(true, assertNotNull(Discovery.parse("TV", bytes(Discovery.txt(id, "Salon TV", screensaver = true)))).screensaver)
    assertEquals(false, assertNotNull(Discovery.parse("TV", bytes(Discovery.txt(id, "Salon TV")))).screensaver)
    // Eski alici alani yayinlamaz; taninmayan deger "bilinmiyor" sayilir
    assertEquals(false, assertNotNull(Discovery.parse("TV", bytes(Discovery.txt(id, "Salon TV") + ("ss" to "evet")))).screensaver)
  }
}
