package com.ekranyansitma.receiver.stream

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DecoderRetryTest {

  @Test
  fun `hata yokken deneme istenmez`() {
    assertFalse(DecoderRetry(2_000).shouldRetry(10_000))
  }

  @Test
  fun `hatadan sonra sure dolmadan denenmez, dolunca bir kez denenir`() {
    val retry = DecoderRetry(2_000)
    retry.onFailed(10_000)
    assertFalse(retry.shouldRetry(11_999))
    assertTrue(retry.shouldRetry(12_000))
    assertFalse(retry.shouldRetry(20_000))
  }

  @Test
  fun `deneme de basarisiz olursa sure yeniden baslar`() {
    val retry = DecoderRetry(2_000)
    retry.onFailed(10_000)
    assertTrue(retry.shouldRetry(12_000))
    retry.onFailed(12_001)
    assertFalse(retry.shouldRetry(13_000))
    assertTrue(retry.shouldRetry(14_001))
  }

  @Test
  fun `baglanti bitince bekleyen deneme silinir`() {
    val retry = DecoderRetry(2_000)
    retry.onFailed(10_000)
    retry.reset()
    assertFalse(retry.shouldRetry(99_000))
  }
}
