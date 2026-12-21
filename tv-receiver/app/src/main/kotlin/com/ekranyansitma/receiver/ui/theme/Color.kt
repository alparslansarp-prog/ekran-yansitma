package com.ekranyansitma.receiver.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Feyluno marka renkleri ("C · Turkuaz vurgu", proje sahibi, 21 Aralik 2026).
 *
 * Kural: turkuaz ustunde metin her zaman lacivert; lacivert ustunde beyaz ya da turkuaz; acik zeminde
 * turkuaz metin kullanilmaz (okunmaz).
 */
object Brand {
  val Turquoise = Color(0xFF29F8DE)
  val Navy = Color(0xFF020459)
  val White = Color(0xFFFFFFFF)

  /** Ikincil metin, acik zeminde. */
  val SecondaryOnLight = Color(0xFF474C7C)

  /** Ikincil metin, lacivert zeminde. */
  val SecondaryOnNavy = Color(0xFFC5CAF5)

  /** Segment (mod secici) zemini. */
  val Segment = Color(0xFFEEF1F7)

  /** Uyari ve hata zemini / metni (acik zeminde). */
  val WarningContainer = Color(0xFFFFE9E5)
  val Warning = Color(0xFF8C1D18)
}
