package com.ekranyansitma.sender.capture

import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameType
import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureStatsTest {

  private fun video(ptsUs: Long, size: Int, keyframe: Boolean = false) =
    MediaFrame(MediaFrameType.VIDEO_FRAME, ptsUs, ByteArray(size), keyframe)

  @Test
  fun bos_istatistik_sifirdir() {
    val s = CaptureStats().snapshot()
    assertEquals(0, s.frames)
    assertEquals(0.0, s.averageFps, 0.0)
    assertEquals(0.0, s.averageBitrate, 0.0)
  }

  @Test
  fun saniyede_60_kare_ve_bit_hizi_dogru_hesaplanir() {
    val stats = CaptureStats()
    stats.record(MediaFrame(MediaFrameType.VIDEO_CONFIG, 0, ByteArray(30)))
    // 61 kare, 1 saniyeye yayilmis (60 aralik), her biri 10 000 bayt
    for (i in 0..60) stats.record(video(ptsUs = 1_000_000L + i * 1_000_000L / 60, size = 10_000, keyframe = i == 0))
    val s = stats.snapshot()
    assertEquals(61, s.frames)
    assertEquals(1, s.keyframes)
    assertEquals(1, s.configs)
    assertEquals(1_000_000, s.durationUs)
    assertEquals(60.0, s.averageFps, 0.01)
    // 61 * 10 000 bayt * 8 bit / 1 sn; yapilandirma verisi sayilmaz
    assertEquals(4_880_000.0, s.averageBitrate, 1.0)
  }

  @Test
  fun ses_cerceveleri_goruntu_istatistigine_karismaz() {
    val stats = CaptureStats()
    stats.record(MediaFrame(MediaFrameType.AUDIO_FRAME, 5, ByteArray(100)))
    assertEquals(0, stats.snapshot().frames)
    assertEquals(0, stats.snapshot().frameBytes)
  }

  @Test
  fun reset_her_seyi_sifirlar() {
    val stats = CaptureStats()
    stats.record(video(0, 10, keyframe = true))
    stats.record(video(1_000, 10))
    stats.reset()
    assertEquals(CaptureStats.Snapshot(0, 0, 0, 0, 0), stats.snapshot())
  }
}
