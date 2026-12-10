package com.ekranyansitma.receiver.discovery

import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ReceiverIdTest {
  @Test
  fun `gecerli kayitli kimlik korunur`() {
    val stored = UUID.randomUUID().toString()
    assertEquals(stored, ReceiverId.resolve(stored) { error("uretilmemeli") })
  }

  @Test
  fun `kimlik yoksa veya bozuksa yenisi uretilir`() {
    val fresh = UUID.randomUUID().toString()
    assertEquals(fresh, ReceiverId.resolve(null) { fresh })
    assertEquals(fresh, ReceiverId.resolve("bozuk") { fresh })
    assertNotEquals("bozuk", ReceiverId.resolve("bozuk") { UUID.randomUUID().toString() })
  }

  @Test
  fun `gecersiz uretilen kimlik kabul edilmez`() {
    assertThrows(IllegalStateException::class.java) { ReceiverId.resolve(null) { "salon" } }
  }
}
