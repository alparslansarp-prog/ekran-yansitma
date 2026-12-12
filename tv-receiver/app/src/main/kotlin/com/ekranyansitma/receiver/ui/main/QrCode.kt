package com.ekranyansitma.receiver.ui.main

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * [text]'i QR olarak cizer (beyaz zemin, siyah moduller, cevresinde 4 modul bos alan). Her modul tek
 * piksel uretilir ve buyutulurken yumusatilmaz: TV'de keskin kalir, kamerayla rahat okunur.
 */
@Composable
fun QrCode(text: String, contentDescription: String, modifier: Modifier = Modifier) {
  val bitmap = remember(text) { qrBitmap(text) }
  Image(bitmap, contentDescription, modifier, filterQuality = FilterQuality.None)
}

/** Ekran fotografindan veya uzaktan okunabilsin diye orta duzey hata duzeltme (%15). */
internal fun qrBitmap(text: String): ImageBitmap {
  val hints = mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 4)
  // Boyut 0: ZXing modul basina tek piksel uretir (gereken en kucuk boyut + bos alan)
  val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
  val w = matrix.width
  val h = matrix.height
  val pixels = IntArray(w * h) { i -> if (matrix.get(i % w, i / w)) BLACK else WHITE }
  return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private const val BLACK = 0xFF000000.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
