package com.ekranyansitma.receiver.stream

import android.content.Context

/**
 * RELEASE derlemesindeki baglanti yontemi: henuz YOK.
 * Sifresiz TCP prototipi bilincli olarak yalnizca debug'da; guvenli (TLS) baglanti FAZ 4'te eklenecek.
 */
object Transport {
  const val NAME = "Yok (güvenli bağlantı henüz yazılmadı)"

  fun createReceiver(listener: StreamReceiver.Listener): StreamReceiver? = null

  fun connectionHint(context: Context): String? = null
}
