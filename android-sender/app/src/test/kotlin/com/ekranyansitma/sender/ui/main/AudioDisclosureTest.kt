package com.ekranyansitma.sender.ui.main

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioDisclosureTest {
  @Test
  fun `izin ilk kez istenirken aciklama gosterilir`() {
    assertTrue(needsAudioDisclosure(granted = false, askedBefore = false, showRationale = false))
  }

  @Test
  fun `bir kez reddedilmisse yeniden gosterilir`() {
    assertTrue(needsAudioDisclosure(granted = false, askedBefore = true, showRationale = true))
  }

  @Test
  fun `izin varsa veya kalici reddedilmisse gosterilmez`() {
    assertFalse(needsAudioDisclosure(granted = true, askedBefore = false, showRationale = false))
    assertFalse(needsAudioDisclosure(granted = false, askedBefore = true, showRationale = false))
  }
}
