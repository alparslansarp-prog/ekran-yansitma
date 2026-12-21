package com.ekranyansitma.receiver.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadingFontTest {
  @Test
  fun `rakam iceren baslik Space Grotesk ile yazilmaz`() {
    assertTrue(hasDigit("Galaxy A37 5G"))
    assertTrue(hasDigit("TV 1"))
    assertFalse(hasDigit("Oturma Odası"))
    assertFalse(hasDigit("Feyluno TV"))
    assertFalse(hasDigit(""))
  }
}
