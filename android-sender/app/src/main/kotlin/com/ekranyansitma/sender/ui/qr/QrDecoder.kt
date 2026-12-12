package com.ekranyansitma.sender.ui.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/**
 * Kamera karesinin parlaklik (Y) duzleminde QR arar (ZXing). Android'e bagli degil, JVM'de test edilir.
 * Tek is parcaciginda kullanilmali (ZXing okuyucusu is parcacigi guvenli degil).
 */
class QrDecoder {
  private val reader = QRCodeReader()
  private val hints = mapOf(
    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
    DecodeHintType.CHARACTER_SET to "UTF-8",
  )

  /**
   * @param luminance Y duzlemi; satirlar arasi [rowStride] bayt (genislikten buyuk olabilir).
   * @return QR metni, karede okunabilir QR yoksa `null`.
   */
  fun decode(luminance: ByteArray, rowStride: Int, width: Int, height: Int): String? {
    val source = PlanarYUVLuminanceSource(luminance, rowStride, height, 0, 0, width, height, false)
    return try {
      reader.decode(BinaryBitmap(HybridBinarizer(source)), hints).text
    } catch (e: ReaderException) {
      null
    } finally {
      reader.reset()
    }
  }
}
