package com.ekranyansitma.protocol.pairing

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QrPayloadTest {
  private val id = "3bfa1c2d-0000-4000-8000-0123456789ab"
  private val fp = "ab".repeat(32)
  private val key = ByteArray(32) { it.toByte() }

  private fun payload(name: String? = "Salon TV") = QrPayload(id, "192.168.16.130", 47801, fp, key, name)

  @Test
  fun `yazilan QR geri okunur`() {
    val text = payload().encode()
    assertTrue(text.startsWith("ekranyansit://pair?v=1&id=$id&h=192.168.16.130&p=47801&fp=$fp&k="))
    val back = assertNotNull(QrPayload.parse(text))
    assertEquals(id, back.id)
    assertEquals("192.168.16.130", back.host)
    assertEquals(47801, back.port)
    assertEquals(fp, back.fingerprint)
    assertContentEquals(key, back.key)
    assertEquals("Salon TV", back.name)
  }

  @Test
  fun `Turkce ve ozel karakterli ad bozulmadan tasinir, ad istege bagli`() {
    val name = "Çalışma Odası & Ü=TV?"
    assertEquals(name, QrPayload.parse(payload(name).encode())?.name)
    assertNull(QrPayload.parse(payload(null).encode())?.name)
  }

  @Test
  fun `bilinmeyen alan yok sayilir`() {
    assertNotNull(QrPayload.parse(payload().encode() + "&x=1"))
  }

  @Test
  fun `yabanci veya bozuk QR reddedilir`() {
    val good = payload().encode()
    val bad = listOf(
      "https://ornek.com",
      "",
      good.replace("v=1", "v=2"),
      good.replace("&p=47801", ""),
      good.replace("&p=47801", "&p=70000"),
      good.replace("h=192.168.16.130", "h=tv.local"),
      good.replace("h=192.168.16.130", "h=192.168.016.130"),
      good.replace("h=192.168.16.130", "h=256.1.1.1"),
      good.replace("fp=$fp", "fp=${fp.uppercase()}"),
      good.replace("fp=$fp", "fp=${fp.drop(2)}"),
      good.replace(Regex("k=[^&]+"), "k=AAAA"),
      good.replace(Regex("k=[^&]+"), "k=!!!"),
      good.replace("id=$id", "id=salon"),
      "$good&k=ikinci",
      good + "&n=" + "x".repeat(600),
    )
    for (text in bad) assertNull(QrPayload.parse(text), text)
  }

  @Test
  fun `toString anahtari gostermez`() {
    val text = payload().toString()
    assertFalse(text.contains(java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(key)))
  }
}
