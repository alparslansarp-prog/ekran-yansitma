package com.ekranyansitma.sender.stream

import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PriorityMediaQueueTest {
  private fun frame(type: MediaFrameType, pts: Long) = MediaFrame(type, pts, ByteArray(1), keyframe = false)

  @Test
  fun `ses bekleyen goruntunun onune gecer, kendi icinde sirali`() {
    val q = PriorityMediaQueue()
    q.offer(frame(MediaFrameType.VIDEO_FRAME, 1))
    q.offer(frame(MediaFrameType.VIDEO_FRAME, 2))
    q.offer(frame(MediaFrameType.AUDIO_FRAME, 3))
    q.offer(frame(MediaFrameType.AUDIO_FRAME, 4))
    assertEquals(listOf(3L, 4L, 1L, 2L), List(4) { q.poll(0)!!.ptsUs })
    assertNull(q.poll(0))
  }

  @Test
  fun `goruntu yapilandirmasi eski karelerin onune gecmez`() {
    val q = PriorityMediaQueue()
    q.offer(frame(MediaFrameType.VIDEO_FRAME, 1))
    q.offer(frame(MediaFrameType.VIDEO_CONFIG, 2))
    q.offer(frame(MediaFrameType.VIDEO_FRAME, 3))
    assertEquals(listOf(1L, 2L, 3L), List(3) { q.poll(0)!!.ptsUs })
  }

  @Test
  fun `bayat goruntu atilinca ses korunur`() {
    val q = PriorityMediaQueue()
    q.offer(frame(MediaFrameType.VIDEO_FRAME, 1))
    q.offer(frame(MediaFrameType.AUDIO_FRAME, 2))
    q.offer(frame(MediaFrameType.VIDEO_FRAME, 3))
    assertEquals(2, q.clearVideo())
    assertEquals(2L, q.poll(0)!!.ptsUs)
    assertNull(q.poll(0))
  }

  @Test
  fun `goruntu dolunca goruntu bosaltilir, ses dolunca en eski ses atilir`() {
    val q = PriorityMediaQueue(videoCapacity = 2, audioCapacity = 2)
    assertEquals(PriorityMediaQueue.Offer.ACCEPTED, q.offer(frame(MediaFrameType.VIDEO_FRAME, 1)))
    q.offer(frame(MediaFrameType.VIDEO_FRAME, 2))
    assertEquals(PriorityMediaQueue.Offer.VIDEO_OVERFLOW, q.offer(frame(MediaFrameType.VIDEO_FRAME, 3)))
    assertEquals(0, q.videoSize())
    q.offer(frame(MediaFrameType.AUDIO_FRAME, 10))
    q.offer(frame(MediaFrameType.AUDIO_FRAME, 11))
    assertEquals(PriorityMediaQueue.Offer.AUDIO_OVERFLOW, q.offer(frame(MediaFrameType.AUDIO_FRAME, 12)))
    assertEquals(listOf(11L, 12L), List(2) { q.poll(0)!!.ptsUs })
  }

  @Test
  fun `bayat kareler atilinca bekleyen son yapilandirma korunur`() {
    val q = PriorityMediaQueue()
    q.offer(frame(MediaFrameType.VIDEO_FRAME, 1))
    q.offer(frame(MediaFrameType.VIDEO_CONFIG, 2)) // ekran dondu
    q.offer(frame(MediaFrameType.VIDEO_FRAME, 3))
    q.offer(frame(MediaFrameType.VIDEO_CONFIG, 4)) // geri dondu
    q.offer(frame(MediaFrameType.VIDEO_FRAME, 5))
    assertEquals(3, q.clearVideo())
    assertEquals(4L, q.poll(0)!!.ptsUs)
    assertNull(q.poll(0))
  }

  @Test
  fun `goruntu tasarken gelen veya bekleyen yapilandirma kaybolmaz`() {
    val q = PriorityMediaQueue(videoCapacity = 2)
    q.offer(frame(MediaFrameType.VIDEO_FRAME, 1))
    q.offer(frame(MediaFrameType.VIDEO_FRAME, 2))
    assertEquals(PriorityMediaQueue.Offer.VIDEO_OVERFLOW, q.offer(frame(MediaFrameType.VIDEO_CONFIG, 3)))
    q.offer(frame(MediaFrameType.VIDEO_FRAME, 4))
    assertEquals(PriorityMediaQueue.Offer.VIDEO_OVERFLOW, q.offer(frame(MediaFrameType.VIDEO_FRAME, 5)))
    assertEquals(3L, q.poll(0)!!.ptsUs)
    assertNull(q.poll(0))
  }

  @Test
  fun `bos kuyrukta bekler, gelen kareyle uyanir`() {
    val q = PriorityMediaQueue()
    val producer = Thread { Thread.sleep(50); q.offer(frame(MediaFrameType.AUDIO_FRAME, 7)) }.apply { start() }
    assertEquals(7L, q.poll(2_000)!!.ptsUs)
    producer.join()
    assertNull(q.poll(20))
  }
}
