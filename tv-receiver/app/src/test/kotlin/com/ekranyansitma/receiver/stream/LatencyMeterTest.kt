package com.ekranyansitma.receiver.stream

import com.ekranyansitma.protocol.ClockSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LatencyMeterTest {

  // Gondericinin saati alicidan 5 sn ileride
  private val offset = 5_000_000L

  @Test
  fun `saat farki bilinmeden olcum yapilmaz`() {
    val m = LatencyMeter()
    m.onFrameArrived(ptsUs = 1_000, arrivalUs = 2_000)
    m.onFrameDisplayed(ptsUs = 1_000, displayUs = 3_000)
    assertNull(m.takeIntervalReport())
  }

  @Test
  fun `gecikme gonderici saatinden alici saatine cevrilerek hesaplanir`() {
    val m = LatencyMeter()
    m.onClockSample(ClockSample(offsetUs = offset, roundTripUs = 4_000))
    // Yakalama alici saatinde 100_000 µs; ag 30 ms, cozme 15 ms, ekrana cikis 8 ms
    val pts = 100_000 + offset
    m.onFrameArrived(pts, arrivalUs = 130_000)
    m.onFrameHandedOff(pts, handoffUs = 145_000)
    m.onFrameDisplayed(pts, displayUs = 153_000)

    val r = m.takeIntervalReport()!!
    assertEquals(53_000, r.total.medianUs)
    assertEquals(45_000, r.handoff!!.medianUs)
    assertEquals(30_000, r.network!!.medianUs)
    assertEquals(15_000, r.decode!!.medianUs)
    assertEquals(2_000, r.clockErrorBoundUs)
    assertEquals(0, r.estimatedDisplays)
  }

  @Test
  fun `ara anlari bilinmeyen kare yalnizca toplama girer`() {
    val m = LatencyMeter()
    m.onClockSample(ClockSample(offsetUs = 0, roundTripUs = 1_000))
    m.onFrameDisplayed(ptsUs = 0, displayUs = 50_000)
    val r = m.takeIntervalReport()!!
    assertEquals(1, r.total.count)
    assertNull(r.handoff)
    assertNull(r.network)
    assertNull(r.decode)
  }

  @Test
  fun `tahmini gosterimler sayilir`() {
    val m = LatencyMeter()
    m.onClockSample(ClockSample(offsetUs = 0, roundTripUs = 1_000))
    m.onFrameDisplayed(ptsUs = 0, displayUs = 10_000, estimated = true)
    m.onFrameDisplayed(ptsUs = 1, displayUs = 10_001, estimated = false)
    assertEquals(1, m.takeIntervalReport()!!.estimatedDisplays)
  }

  @Test
  fun `aralik raporu sifirlanir, oturum raporu birikir`() {
    val m = LatencyMeter()
    m.onClockSample(ClockSample(offsetUs = 0, roundTripUs = 1_000))
    m.onFrameDisplayed(ptsUs = 0, displayUs = 10_000)
    assertEquals(1, m.takeIntervalReport()!!.total.count)
    m.onFrameDisplayed(ptsUs = 100, displayUs = 20_100)
    assertEquals(1, m.takeIntervalReport()!!.total.count)
    assertEquals(2, m.sessionReport()!!.total.count)
  }

  @Test
  fun `saatsiz atlanan kareler sayilir`() {
    val m = LatencyMeter()
    m.onFrameDisplayed(ptsUs = 0, displayUs = 10_000)
    m.onClockSample(ClockSample(offsetUs = 0, roundTripUs = 1_000))
    m.onFrameDisplayed(ptsUs = 100, displayUs = 10_100)
    assertEquals(1, m.takeIntervalReport()!!.skippedFrames)
  }

  @Test
  fun `yeni medya oturumu olcumleri siler ama saat kalir`() {
    val m = LatencyMeter()
    m.onClockSample(ClockSample(offsetUs = 0, roundTripUs = 1_000))
    m.onFrameDisplayed(ptsUs = 0, displayUs = 10_000)
    m.resetMeasurements()
    assertNull(m.sessionReport())
    m.onFrameDisplayed(ptsUs = 1, displayUs = 10_000)
    assertEquals(1, m.takeIntervalReport()!!.total.count) // saat hala biliniyor
  }

  @Test
  fun `yeni kontrol baglantisi saati siler`() {
    val m = LatencyMeter()
    m.onClockSample(ClockSample(offsetUs = 0, roundTripUs = 1_000))
    m.resetClock()
    m.onFrameDisplayed(ptsUs = 1, displayUs = 10_000)
    assertNull(m.takeIntervalReport())
  }

  @Test
  fun `gec atlanan kareler toplama girmez ama sayilir`() {
    val m = LatencyMeter()
    m.onClockSample(ClockSample(offsetUs = 0, roundTripUs = 1_000))
    m.onFrameArrived(ptsUs = 0, arrivalUs = 900_000)
    m.onFrameSkippedLate(ptsUs = 0)
    m.onFrameDisplayed(ptsUs = 1, displayUs = 50_001)
    val r = m.takeIntervalReport()!!
    assertEquals(1, r.total.count)
    assertEquals(1, r.lateSkipped)
    assertNull(r.network) // atlanan karenin alinma kaydi silindi
  }

  @Test
  fun `saat farki disariya verilir`() {
    val m = LatencyMeter()
    assertNull(m.clockOffsetUs())
    m.onClockSample(ClockSample(offsetUs = 42, roundTripUs = 1_000))
    assertEquals(42L, m.clockOffsetUs())
  }
}
