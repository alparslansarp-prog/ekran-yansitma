package com.ekranyansitma.sender.ui.qr

import com.ekranyansitma.protocol.pairing.QrPayload
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Kamera karesi yerine yapay Y duzlemi: TV'nin cizdigi QR (ayni ayarlar) kameradan okunur gibi cozulur. */
class QrDecoderTest {
  private val text = QrPayload(
    "3bfa1c2d-0000-4000-8000-0123456789ab",
    "192.168.16.130",
    47801,
    "ab".repeat(32),
    ByteArray(32) { (it * 7).toByte() },
    "Çalışma Odası",
  ).encode()

  /** 1280x720 kare, satir sonunda dolgu (rowStride > genislik), QR ortada gri zemin uzerinde. */
  private fun frame(content: String?, width: Int = 1280, height: Int = 720, rowStride: Int = 1344): ByteArray {
    val y = ByteArray(rowStride * height) { 0x70 }
    if (content == null) return y
    val hints = mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 4)
    val m = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 500, 500, hints)
    val left = (width - m.width) / 2
    val top = (height - m.height) / 2
    for (r in 0 until m.height) for (c in 0 until m.width) {
      y[(top + r) * rowStride + left + c] = if (m.get(c, r)) 0x10 else 0xE0.toByte()
    }
    return y
  }

  @Test
  fun `TV'nin QR'i dolgulu satirli karede okunur`() {
    assertEquals(text, QrDecoder().decode(frame(text), 1344, 1280, 720))
  }

  @Test
  fun `QR olmayan karede null, ayni cozucu sonra yine okur`() {
    val decoder = QrDecoder()
    assertNull(decoder.decode(frame(null), 1344, 1280, 720))
    assertEquals(text, decoder.decode(frame(text), 1344, 1280, 720))
  }

  @Test
  fun `dolgusuz kare de okunur`() {
    assertEquals(text, QrDecoder().decode(frame(text, rowStride = 1280), 1280, 1280, 720))
  }
}
