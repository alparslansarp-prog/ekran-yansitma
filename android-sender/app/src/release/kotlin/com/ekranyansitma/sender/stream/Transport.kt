package com.ekranyansitma.sender.stream

import android.content.Context

/**
 * RELEASE derlemesindeki baglanti yontemi: YALNIZCA TLS 1.3 (karsilikli sertifika, parmak izi dogrulamasi).
 * Sifresiz baglanti bilincli olarak yalnizca debug'da.
 */
object Transport {
  const val NAME = "TLS 1.3 (şifreli, parmak izi doğrulamalı)"
  /** Elle adres yazma ve istatistikler arayuzde yalnizca debug derlemesinde gorunur. */
  const val DEBUG_TOOLS = false

  /** @param target "192.168.1.20#<parmak izi>"; parmak izi eslesme kaydindan gelir. */
  fun createSender(context: Context, target: String, listener: StreamSender.Listener): StreamSender? {
    val trimmed = target.trim()
    if (trimmed.isEmpty()) return null
    return SecureTarget.createSender(context, trimmed, listener)
  }
}
