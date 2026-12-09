package com.ekranyansitma.sender.stream

/**
 * RELEASE derlemesindeki baglanti yontemi: henuz YOK.
 * Sifresiz TCP prototipi bilincli olarak yalnizca debug'da; guvenli (TLS) baglanti FAZ 4'te eklenecek.
 */
object Transport {
  const val NAME = "Yok (güvenli bağlantı henüz yazılmadı)"
  const val AVAILABLE = false

  fun createSender(target: String, listener: StreamSender.Listener): StreamSender? = null
}
