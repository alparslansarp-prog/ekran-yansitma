package com.ekranyansitma.sender.stream

/**
 * RELEASE derlemesindeki baglanti yontemi: YALNIZCA TLS 1.3 (karsilikli sertifika, parmak izi dogrulamasi).
 * Sifresiz baglanti bilincli olarak yalnizca debug'da.
 */
object Transport {
  const val NAME = "TLS 1.3 (şifreli, parmak izi doğrulamalı)"
  const val AVAILABLE = true

  /** @param target "192.168.1.20#<parmak izi>"; kesif ve eslesme gelene dek (FAZ 4 adim 3–4) elle girilir. */
  fun createSender(target: String, listener: StreamSender.Listener): StreamSender? {
    val trimmed = target.trim()
    if (trimmed.isEmpty()) return null
    return SecureTarget.createSender(trimmed, listener)
  }
}
