package com.ekranyansitma.receiver.stream

import com.ekranyansitma.protocol.ClockSample
import com.ekranyansitma.protocol.ClockWindow
import com.ekranyansitma.protocol.LatencyStats

/**
 * Uctan uca gecikme olcumu (docs/protokol.md bolum 7). Android'e bagimli degil; tum zamanlar µs.
 *
 * - Gondericinin pts'si: karenin gondericide yakalandigi an, gondericinin saatinde.
 * - Saat farki (offset) = gonderici saati − alici saati, ping/pong ile tahmin edilir.
 * - Yakalama ani alici saatinde = pts − offset.
 *
 * Bir karenin alicidaki anlari: alindi → ekrana teslim edildi (kod cozucu) → gosterildi.
 * Tutulan olcumler:
 * - toplam: gosterim − yakalama  (ana sonuc)
 * - teslim: ekrana teslim − yakalama  (alt sinir; ekran bunun uzerine en az bir yenileme ekler)
 * - ag: alinma − yakalama  (gondericide kodlama + kuyruk + ag)
 * - cozme: ekrana teslim − alinma  (alicida kod cozme)
 *
 * Gosterim ani cihazin bildirdigi zamandir; bazi kod cozuculer (olculen: c2.mtk.avc.decoder)
 * gecersiz zaman bildirir. O zaman bildirimin geldigi an kullanilir ve [Report.estimatedDisplays]
 * bunu sayar. Galaxy Tab S10+'ta bu an "ekrana teslim" ile neredeyse ayni cikti; yani tahmini
 * gosterimli sonuclar bir ALT SINIRDIR: panel kareyi en az bir yenileme (60 Hz'de ~17 ms) sonra gosterir.
 *
 * Saat farki tahmininin hatasi en fazla secilen ornegin gidis-donusunun yarisidir; raporda verilir.
 */
class LatencyMeter(private val clock: ClockWindow = ClockWindow()) {

  data class Report(
    val total: LatencyStats.Summary,
    val handoff: LatencyStats.Summary?,
    val network: LatencyStats.Summary?,
    val decode: LatencyStats.Summary?,
    /** Hesapta kullanilan saat ornegi. */
    val clock: ClockSample,
    /** Gosterim ani cihazdan gelmeyip tahmin edilen kare sayisi. */
    val estimatedDisplays: Int,
    /** Saat farki henuz bilinmedigi icin hesaba katilamayan gosterilmis kare sayisi. */
    val skippedFrames: Int,
    /** Cok gec geldigi icin cizilmeden atlanan kare sayisi; bunlar [total]'a girmez. */
    val lateSkipped: Int = 0,
  ) {
    /** Saat farki tahmininin en kotu durumdaki hatasi. */
    val clockErrorBoundUs: Long
      get() = clock.roundTripUs / 2

    fun format(): String = buildString {
      append("toplam ").append(total.format())
      append(" | teslim ").append(handoff?.format() ?: "-")
      append(" | ag ").append(network?.format() ?: "-")
      append(" | cozme ").append(decode?.format() ?: "-")
      append(" | saat: rtt=").append(LatencyStats.ms(clock.roundTripUs))
      append(" ms hata<=").append(LatencyStats.ms(clockErrorBoundUs)).append(" ms")
      if (estimatedDisplays > 0) append(" | tahmini gosterim=").append(estimatedDisplays).append('/').append(total.count)
      if (skippedFrames > 0) append(" | saatsiz atlanan=").append(skippedFrames)
      if (lateSkipped > 0) append(" | GEC ATLANAN=").append(lateSkipped)
    }
  }

  private class Window {
    val total = LatencyStats()
    val handoff = LatencyStats()
    val network = LatencyStats()
    val decode = LatencyStats()
    var estimated = 0
    var skipped = 0
    var lateSkipped = 0

    fun reset() {
      lateSkipped = 0
      total.reset()
      handoff.reset()
      network.reset()
      decode.reset()
      estimated = 0
      skipped = 0
    }
  }

  private val interval = Window()
  private val session = Window()

  /** pts -> an. Atilan karelerin kayitlari sinirsiz birikmesin diye sinirli. */
  private val arrivals = boundedMap()
  private val handoffs = boundedMap()

  fun onClockSample(sample: ClockSample) = clock.add(sample)

  /** Gonderici saati − alici saati; henuz bilinmiyorsa `null`. */
  fun clockOffsetUs(): Long? = clock.best()?.offsetUs

  /** Hesapta kullanilan saat ornegi (fark ve guvenilirligi icin RTT); henuz yoksa `null`. */
  fun clockSample(): ClockSample? = clock.best()

  /** Kare cok gec geldigi icin cizilmedi. Toplam gecikmeye girmez ama raporda sayilir. */
  @Synchronized
  fun onFrameSkippedLate(ptsUs: Long) {
    arrivals.remove(ptsUs)
    handoffs.remove(ptsUs)
    interval.lateSkipped++
    session.lateSkipped++
  }

  @Synchronized
  fun onFrameArrived(ptsUs: Long, arrivalUs: Long) {
    arrivals[ptsUs] = arrivalUs
  }

  @Synchronized
  fun onFrameHandedOff(ptsUs: Long, handoffUs: Long) {
    handoffs[ptsUs] = handoffUs
  }

  /** @param estimated gosterim ani cihazdan gelmedi, bildirimin geldigi an kullanildi */
  @Synchronized
  fun onFrameDisplayed(ptsUs: Long, displayUs: Long, estimated: Boolean = false) {
    val arrivalUs = arrivals.remove(ptsUs)
    val handoffUs = handoffs.remove(ptsUs)
    val offset = clock.best()?.offsetUs
    if (offset == null) {
      interval.skipped++
      session.skipped++
      return
    }
    val captureUs = ptsUs - offset
    for (w in listOf(interval, session)) {
      w.total.add(displayUs - captureUs)
      if (estimated) w.estimated++
      if (handoffUs != null) w.handoff.add(handoffUs - captureUs)
      if (arrivalUs != null) w.network.add(arrivalUs - captureUs)
      if (arrivalUs != null && handoffUs != null) w.decode.add(handoffUs - arrivalUs)
    }
  }

  /** Son cagridan beri olculenlerin raporu; araligi sifirlar. Olcum yoksa `null`. */
  @Synchronized
  fun takeIntervalReport(): Report? = report(interval).also { interval.reset() }

  /** Oturumun basindan beri olculenlerin raporu. */
  @Synchronized
  fun sessionReport(): Report? = report(session)

  /** Yeni medya oturumu: olcumler silinir, saat ornekleri kalir (kontrol baglantisi ayri yasar). */
  @Synchronized
  fun resetMeasurements() {
    interval.reset()
    session.reset()
    arrivals.clear()
    handoffs.clear()
  }

  /** Yeni kontrol baglantisi (belki baska bir gonderici): eski saat ornekleri gecersiz. */
  fun resetClock() = clock.clear()

  private fun report(w: Window): Report? {
    val total = w.total.summary() ?: return null
    val c = clock.best() ?: return null
    return Report(total, w.handoff.summary(), w.network.summary(), w.decode.summary(), c, w.estimated, w.skipped, w.lateSkipped)
  }

  companion object {
    private const val MAX_PENDING = 600

    private fun boundedMap() = object : LinkedHashMap<Long, Long>() {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Long>?) = size > MAX_PENDING
    }
  }
}
