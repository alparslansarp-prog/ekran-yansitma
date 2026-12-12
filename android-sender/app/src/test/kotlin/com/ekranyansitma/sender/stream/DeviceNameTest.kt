package com.ekranyansitma.sender.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceNameTest {

  @Test
  fun `ad temizlenir, bos ad varsayilana birakilir`() {
    assertEquals("Salondaki telefon", DeviceName.clean("  Salondaki\n\t telefon\u0007 "))
    assertNull(DeviceName.clean(null))
    assertNull(DeviceName.clean(" \n "))
  }

  @Test
  fun `uzun ad kisaltilir, emoji ortadan bolunmez`() {
    assertEquals(40, DeviceName.clean("a".repeat(60))!!.length)
    assertEquals("a".repeat(39), DeviceName.clean("a".repeat(39) + "\uD83D\uDCF1"))
  }
}
