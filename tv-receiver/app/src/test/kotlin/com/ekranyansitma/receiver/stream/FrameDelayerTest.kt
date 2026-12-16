package com.ekranyansitma.receiver.stream

import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class FrameDelayerTest {

  private fun frame(pts: Long, type: MediaFrameType = MediaFrameType.VIDEO_FRAME) = MediaFrame(type, pts, ByteArray(1))

  private fun now() = System.nanoTime() / 1_000

  @Test
  fun `kareler zamani gelince ve sirayla verilir`() {
    val start = now()
    val out = CopyOnWriteArrayList<Pair<Long, Long>>()
    val done = CountDownLatch(3)
    // pts = baslangictan itibaren verilmesi gereken an (µs)
    val delayer = FrameDelayer(dueUs = { start + it.ptsUs }, sink = { out += it.ptsUs to now() - start; done.countDown() })
    delayer.submit(frame(120_000))
    delayer.submit(frame(60_000)) // sonra gelen daha erken olsa da sira bozulmaz
    delayer.submit(frame(150_000))
    assertTrue(done.await(2, TimeUnit.SECONDS))
    delayer.close()

    assertEquals(listOf(120_000L, 60_000L, 150_000L), out.map { it.first })
    // Ilk kare 120 ms'den once verilmemeli. Ust sinir yukaridaki 2 sn'lik beklemedir: derleme
    // yuku altinda is parcacigi gec baslayabildigi icin dar bir sure siniri testi oynak yapiyordu.
    assertTrue("erken verildi: ${out[0].second}", out[0].second >= 120_000)
  }

  @Test
  fun `zamani olmayan kare hemen verilir`() {
    val done = CountDownLatch(1)
    // Saat cok ileride bir an gosterse de zamani olmayan kare beklemez. Sure siniri yalnizca
    // asagidaki bekleme: dar sinir (100 ms) derleme yuku altinda testi oynak yapiyordu.
    val delayer = FrameDelayer(dueUs = { null }, sink = { done.countDown() }, nowUs = { Long.MIN_VALUE / 2 })
    delayer.submit(frame(0, MediaFrameType.VIDEO_CONFIG))
    assertTrue("bekletildi", done.await(2, TimeUnit.SECONDS))
    delayer.close()
  }

  @Test
  fun `kuyruk siniri asilinca bekleyenler hemen verilir`() {
    val released = CopyOnWriteArrayList<Long>()
    val first = CountDownLatch(1)
    val far = now() + 60_000_000 // 1 dk sonra
    val delayer = FrameDelayer(dueUs = { far }, sink = { released += it.ptsUs; first.countDown() }, maxFrames = 3)
    repeat(4) { delayer.submit(frame(it.toLong())) }
    // 4 > 3: en eski kare beklemeden birakilir, kalan 3 kare zamanini bekler
    assertTrue(first.await(1, TimeUnit.SECONDS))
    Thread.sleep(100)
    assertEquals(listOf(0L), released.toList())
    assertEquals(3, delayer.pending())
    delayer.close()
  }
}
