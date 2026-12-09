package com.ekranyansitma.protocol

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class MediaFrameCodecTest {

  private fun encode(vararg frames: MediaFrame): ByteArray =
    ByteArrayOutputStream().also { out -> frames.forEach { MediaFrameCodec.write(it, out) } }.toByteArray()

  private fun header(type: Int, flags: Int, pts: Long, length: Long): ByteArray =
    ByteBuffer.allocate(16).put(type.toByte()).put(flags.toByte()).putShort(0)
      .putLong(pts).putInt(length.toInt()).array()

  @Test
  fun `cerceve yazilip okununca ayni kalir`() {
    val frame = MediaFrame(MediaFrameType.VIDEO_FRAME, 123_456_789L, byteArrayOf(0, 0, 0, 1, 0x65), keyframe = true)
    val input = ByteArrayInputStream(encode(frame))
    assertEquals(frame, MediaFrameCodec.read(input))
    assertNull(MediaFrameCodec.read(input), "akis sonunda null donmeli")
  }

  @Test
  fun `baslik bicimi belgeyle ayni`() {
    val bytes = encode(MediaFrame(MediaFrameType.VIDEO_FRAME, 0x0102030405060708L, byteArrayOf(9, 9), keyframe = true))
    val expected = byteArrayOf(
      2, // tip
      1, // bayrak: anahtar kare
      0, 0, // ayrilmis
      1, 2, 3, 4, 5, 6, 7, 8, // pts big-endian
      0, 0, 0, 2, // uzunluk
      9, 9, // veri
    )
    assertContentEquals(expected, bytes)
  }

  @Test
  fun `art arda tum tipler okunur`() {
    val frames = listOf(
      MediaFrame(MediaFrameType.VIDEO_CONFIG, 0, byteArrayOf(1, 2, 3)),
      MediaFrame(MediaFrameType.AUDIO_CONFIG, 0, byteArrayOf(0x12, 0x10)),
      MediaFrame(MediaFrameType.VIDEO_FRAME, 16_666, ByteArray(1000) { it.toByte() }, keyframe = true),
      MediaFrame(MediaFrameType.AUDIO_FRAME, 21_333, ByteArray(0)),
    )
    val input = ByteArrayInputStream(encode(*frames.toTypedArray()))
    frames.forEach { assertEquals(it, MediaFrameCodec.read(input)) }
    assertNull(MediaFrameCodec.read(input))
  }

  @Test
  fun `negatif pts korunur`() {
    val frame = MediaFrame(MediaFrameType.AUDIO_FRAME, -5L, byteArrayOf(1))
    assertEquals(frame, MediaFrameCodec.read(ByteArrayInputStream(encode(frame))))
  }

  @Test
  fun `ayrilmis alan dolu gelse de yok sayilir`() {
    val bytes = header(type = 4, flags = 0, pts = 7, length = 1) + byteArrayOf(42)
    bytes[2] = 0x7F
    bytes[3] = 0x01
    assertEquals(MediaFrame(MediaFrameType.AUDIO_FRAME, 7, byteArrayOf(42)), MediaFrameCodec.read(ByteArrayInputStream(bytes)))
  }

  @Test
  fun `bilinmeyen tip reddedilir`() {
    val bytes = header(type = 99, flags = 0, pts = 0, length = 0)
    assertFailsWith<ProtocolException> { MediaFrameCodec.read(ByteArrayInputStream(bytes)) }
  }

  @Test
  fun `8 MiB ustu uzunluk veri okunmadan reddedilir`() {
    val bytes = header(type = 2, flags = 0, pts = 0, length = Protocol.MAX_MEDIA_PAYLOAD_BYTES + 1L)
    assertFailsWith<ProtocolException> { MediaFrameCodec.read(ByteArrayInputStream(bytes)) }
  }

  @Test
  fun `u32 en buyuk uzunluk negatif sayilmaz reddedilir`() {
    val bytes = header(type = 2, flags = 0, pts = 0, length = 0xFFFF_FFFFL)
    assertFailsWith<ProtocolException> { MediaFrameCodec.read(ByteArrayInputStream(bytes)) }
  }

  @Test
  fun `ses karesinde anahtar kare bayragi reddedilir`() {
    val bytes = header(type = 4, flags = 1, pts = 0, length = 0)
    assertFailsWith<ProtocolException> { MediaFrameCodec.read(ByteArrayInputStream(bytes)) }
  }

  @Test
  fun `baslik ortasinda kesilen baglanti hata verir`() {
    val bytes = encode(MediaFrame(MediaFrameType.VIDEO_FRAME, 1, byteArrayOf(1, 2, 3))).copyOf(10)
    assertFailsWith<ProtocolException> { MediaFrameCodec.read(ByteArrayInputStream(bytes)) }
  }

  @Test
  fun `veri ortasinda kesilen baglanti hata verir`() {
    val full = encode(MediaFrame(MediaFrameType.VIDEO_FRAME, 1, byteArrayOf(1, 2, 3)))
    assertFailsWith<ProtocolException> { MediaFrameCodec.read(ByteArrayInputStream(full.copyOf(full.size - 1))) }
  }

  @Test
  fun `sinir disi cerceve olusturulamaz`() {
    assertFailsWith<IllegalArgumentException> {
      MediaFrame(MediaFrameType.VIDEO_FRAME, 0, ByteArray(Protocol.MAX_MEDIA_PAYLOAD_BYTES + 1))
    }
    assertFailsWith<IllegalArgumentException> {
      MediaFrame(MediaFrameType.AUDIO_FRAME, 0, ByteArray(1), keyframe = true)
    }
  }
}
