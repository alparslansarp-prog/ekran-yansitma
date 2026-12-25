package com.ekranyansitma.sender.stream

import com.ekranyansitma.protocol.ControlMessage.PlaybackMode
import com.ekranyansitma.protocol.MediaFrameType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameAgeLimitsTest {
  /** Olculen degerler (25 Aralik 2026, A37 ve tablet -> Beko): ses kuyruga ~117 ms yasinda gelir. */
  private val audioQueueAgeUs = 117_000L
  /** Tam bit hizinda bir anahtar karenin yazilmasi en cok bu kadar surdu. */
  private val longestKeyframeWriteUs = 127_000L
  /** Alicinin gec sese tanidigi en buyuk pay (PlayoutScheduler.MAX_STALL_RESERVE_US) + olagan varis gecikmesi. */
  private val receiverCeilingUs = 122_000L + 300_000L

  @Test
  fun `Film'de anahtar karenin arkasinda bekleyen ses atilmaz`() {
    val age = audioQueueAgeUs + longestKeyframeWriteUs
    assertFalse(FrameAgeLimits.isStale(MediaFrameType.AUDIO_FRAME, age, PlaybackMode.FILM))
    // Art arda iki buyuk kare de sesi attirmamali
    assertFalse(FrameAgeLimits.isStale(MediaFrameType.AUDIO_FRAME, age + longestKeyframeWriteUs, PlaybackMode.FILM))
  }

  @Test
  fun `Film siniri alicinin calabilecegi en gec sesi asmaz`() {
    assertTrue(FrameAgeLimits.AUDIO_FILM_US <= receiverCeilingUs)
    assertTrue(FrameAgeLimits.isStale(MediaFrameType.AUDIO_FRAME, receiverCeilingUs + 1, PlaybackMode.FILM))
  }

  @Test
  fun `Oyun sunum siniri Film'den genis degildir ve olagan ses yasini atmaz`() {
    assertTrue(FrameAgeLimits.audioUs(PlaybackMode.LOW_LATENCY) <= FrameAgeLimits.audioUs(PlaybackMode.FILM))
    assertFalse(FrameAgeLimits.isStale(MediaFrameType.AUDIO_FRAME, audioQueueAgeUs, PlaybackMode.LOW_LATENCY))
    assertTrue(
      FrameAgeLimits.isStale(MediaFrameType.AUDIO_FRAME, FrameAgeLimits.AUDIO_FILM_US + 1, PlaybackMode.LOW_LATENCY),
    )
  }

  @Test
  fun `goruntu siniri moda bagli degildir`() {
    for (mode in PlaybackMode.entries) {
      assertFalse(FrameAgeLimits.isStale(MediaFrameType.VIDEO_FRAME, 150_000L, mode))
      assertTrue(FrameAgeLimits.isStale(MediaFrameType.VIDEO_FRAME, 150_001L, mode))
    }
  }

  @Test
  fun `yapilandirma kareleri hic bayat sayilmaz`() {
    for (mode in PlaybackMode.entries) {
      assertFalse(FrameAgeLimits.isStale(MediaFrameType.VIDEO_CONFIG, 10_000_000L, mode))
      assertFalse(FrameAgeLimits.isStale(MediaFrameType.AUDIO_CONFIG, 10_000_000L, mode))
    }
  }
}
