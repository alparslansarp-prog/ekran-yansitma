package com.ekranyansitma.receiver.stream

import com.ekranyansitma.protocol.ClockSample
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Gecikme raporu: ses ve goruntu olcumleri AYNI zaman araligindan karsilastirilmali.
 *
 * 19 Aralik 2026: rapor yalniz yeni kare gosterilince yaziliyordu. Ekran duraganken dakikalarca rapor cikmiyor,
 * sonraki rapor eski goruntu olcumlerini uzun araligin ses olcumleriyle karsilastirip olmayan bir "ses 200 ms
 * onde" farki gosteriyordu.
 */
class ReceiverReportTest {

  private var nowUs = 1_000_000_000L
  private val controller = ReceiverController { nowUs }

  /** Arayuze yansiyan her raporda gorulen en buyuk |ses - goruntu| (ms). */
  private var worstGapMs = 0.0

  @After
  fun tearDown() = controller.release()

  /** [seconds] boyunca her 100 ms'de: ping, [delayMs] gecikmeli ses ve (hareket varsa) goruntu karesi. */
  private fun play(seconds: Int, delayMs: Long, moving: Boolean) {
    repeat(seconds * 10) {
      nowUs += 100_000
      controller.onClockSample(ClockSample(offsetUs = 0, roundTripUs = 1_000))
      controller.onAudioScheduled(ptsUs = nowUs, playUs = nowUs + delayMs * 1_000)
      if (moving) controller.onFrameDisplayed(nowUs - delayMs * 1_000, nowUs * 1_000, estimated = false)
      val state = controller.state.value
      val video = state.latencyMedianMs
      val audio = state.audioLatencyMedianMs
      if (video != null && audio != null) worstGapMs = maxOf(worstGapMs, abs(audio - video))
    }
  }

  @Test
  fun `duragan ekrandan sonra eski goruntu olcumu yeni sesle karsilastirilmaz`() {
    controller.onConnected("tv-test")
    play(seconds = 8, delayMs = 430, moving = true)
    // Sonra goruntu durur, ses surer; bu arada Film hedefi duser
    play(seconds = 3, delayMs = 430, moving = true)
    // Hedef bir anda inmez (saniyede en cok 25 ms): goruntu durduktan sonra ses bir sure ayni gecikmede kalir
    play(seconds = 8, delayMs = 430, moving = false)
    play(seconds = 600, delayMs = 230, moving = false)
    play(seconds = 12, delayMs = 230, moving = true)

    assertTrue("ses - goruntu farki $worstGapMs ms", worstGapMs < 50)
  }
}
