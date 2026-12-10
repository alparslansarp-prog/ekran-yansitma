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
    val receiver = assertNotNull(Discovery.parse("Salon TV", bytes(Discovery.txt(id))))
    assertEquals(Discovery.Receiver("Salon TV", id, Protocol.VERSION), receiver)
    assertTrue(receiver.compatible)
  }

  @Test
  fun `farkli surum listede kalir ama uyumsuz`() {
    val receiver = assertNotNull(Discovery.parse("TV", bytes(Discovery.txt(id, version = 2))))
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
    assertNull(Discovery.parse("  ", bytes(Discovery.txt(id))), "bos ad")
  }

  @Test
  fun `bilinmeyen TXT alanlari yok sayilir`() {
    val txt = bytes(Discovery.txt(id) + ("gelecek" to "x"))
    assertNotNull(Discovery.parse("TV", txt))
  }

  @Test
  fun `gecersiz kimlikle yayin yapilamaz`() {
    assertFailsWith<IllegalArgumentException> { Discovery.txt("salon") }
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
}
