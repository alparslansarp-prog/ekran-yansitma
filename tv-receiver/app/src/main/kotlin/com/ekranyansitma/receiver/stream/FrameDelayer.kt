package com.ekranyansitma.receiver.stream

import com.ekranyansitma.protocol.MediaFrame
import kotlin.concurrent.thread

/**
 * Goruntu karelerini (sikistirilmis haliyle, kod cozucuden ONCE) zamani gelene kadar bekletir.
 * Film modunda goruntu sesin gecikmesine esitlenir (docs/protokol.md bolum 8, soru 3).
 * Kod cozucunun cikti tamponlarini tutmak yerine girdide beklemek kod cozucuyu tikamaz ve
 * bellek acisindan ucuzdur (60 fps'de 300 ms ~ 18 sikistirilmis kare).
 *
 * Kareler gelis sirasiyla [sink]'e verilir; sira hic bozulmaz (yapilandirma kareleri dahil).
 * [dueUs] karenin verilecegi ani (System.nanoTime, µs) dondurur; `null` veya gecmis bir an =
 * hemen ver. Kuyruk [maxFrames]'i asarsa (hedef cok buyudu veya saat bozuldu) bekleyen kareler
 * hemen verilir; gecikme sinirsiz buyumez.
 */
class FrameDelayer(
  private val dueUs: (MediaFrame) -> Long?,
  private val sink: (MediaFrame) -> Unit,
  private val maxFrames: Int = 120,
  private val nowUs: () -> Long = { System.nanoTime() / 1_000 },
) {
  private val queue = ArrayDeque<MediaFrame>()
  private val lock = Object()
  @Volatile private var running = true
  private val worker = thread(name = "FrameDelayer") { loop() }

  fun submit(frame: MediaFrame) {
    synchronized(lock) {
      queue.addLast(frame)
      lock.notifyAll()
    }
  }

  /** Bekleyen kareleri hemen birakir (mod degisti veya hedef dustu). */
  fun wake() {
    synchronized(lock) { lock.notifyAll() }
  }

  fun pending(): Int = synchronized(lock) { queue.size }

  fun clear() {
    synchronized(lock) { queue.clear() }
  }

  fun close() {
    running = false
    synchronized(lock) {
      queue.clear()
      lock.notifyAll()
    }
    worker.join(JOIN_TIMEOUT_MS)
  }

  private fun loop() {
    while (running) {
      val frame = synchronized(lock) {
        while (running && queue.isEmpty()) lock.wait()
        if (!running) return
        val head = queue.first()
        val due = dueUs(head)
        val waitUs = if (due == null || queue.size > maxFrames) 0L else due - nowUs()
        if (waitUs > 0) {
          // En fazla [MAX_WAIT_MS] uyunur: hedef degisirse yeniden hesaplanir
          lock.wait(minOf(waitUs / 1_000 + 1, MAX_WAIT_MS))
          null
        } else {
          queue.removeFirst()
        }
      } ?: continue
      sink(frame)
    }
  }

  private companion object {
    const val MAX_WAIT_MS = 20L
    const val JOIN_TIMEOUT_MS = 500L
  }
}
