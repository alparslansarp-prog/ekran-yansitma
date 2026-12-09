package com.ekranyansitma.sender.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class EncoderConfigTest {

  @Test
  fun galaxyA37_dikey_ekran_1920_uzun_kenara_kucultulur() {
    // SM-A376B: 1080x2340
    val c = EncoderConfig.forDisplay(1080, 2340)
    assertEquals(1920, c.height)
    assertEquals(880, c.width) // 1080*1920/2340 = 886 -> 16'nin kati 880
  }

  @Test
  fun yatay_ekranda_genislik_uzun_kenardir() {
    val c = EncoderConfig.forDisplay(2340, 1080)
    assertEquals(1920, c.width)
    assertEquals(880, c.height)
  }

  @Test
  fun kucuk_ekran_buyutulmez_yalnizca_hizalanir() {
    val c = EncoderConfig.forDisplay(720, 1600, maxLongEdge = 1920)
    assertEquals(720, c.width)
    assertEquals(1600, c.height)
    val odd = EncoderConfig.forDisplay(721, 1601)
    assertEquals(720, odd.width)
    assertEquals(1600, odd.height)
  }

  @Test
  fun boyutlar_her_zaman_16nin_kati_ve_en_az_16() {
    for ((w, h) in listOf(1080 to 2340, 1440 to 3120, 1600 to 2560, 2800 to 1752, 1 to 5000)) {
      val c = EncoderConfig.forDisplay(w, h)
      assertEquals("genislik $w x $h", 0, c.width % 16)
      assertEquals("yukseklik $w x $h", 0, c.height % 16)
      assert(c.width >= 16 && c.height >= 16)
      assert(maxOf(c.width, c.height) <= EncoderConfig.DEFAULT_MAX_LONG_EDGE)
    }
  }

  @Test
  fun varsayilanlar() {
    val c = EncoderConfig.forDisplay(1080, 2340)
    assertEquals(EncoderConfig.DEFAULT_FPS, c.fps)
    assertEquals(EncoderConfig.DEFAULT_BITRATE, c.bitrate)
    assertEquals(EncoderConfig.DEFAULT_KEYFRAME_INTERVAL_SEC, c.keyframeIntervalSec)
  }

  @Test
  fun gecersiz_boyut_reddedilir() {
    assertThrows(IllegalArgumentException::class.java) { EncoderConfig.forDisplay(0, 100) }
    assertThrows(IllegalArgumentException::class.java) { EncoderConfig.forDisplay(100, 100, maxLongEdge = 8) }
  }
}
