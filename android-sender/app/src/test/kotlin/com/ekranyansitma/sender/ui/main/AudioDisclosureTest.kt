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

class ShareHintTest {
  @org.junit.Test
  fun `yonlendirme Android 14 ve sonrasinda, ilk basarili baslatmaya kadar gosterilir`() {
    org.junit.Assert.assertTrue(needsShareHint(sdkInt = 34, doneBefore = false))
    org.junit.Assert.assertTrue(needsShareHint(sdkInt = 37, doneBefore = false))
    org.junit.Assert.assertFalse(needsShareHint(sdkInt = 34, doneBefore = true))
    org.junit.Assert.assertFalse(needsShareHint(sdkInt = 33, doneBefore = false))
  }
}
