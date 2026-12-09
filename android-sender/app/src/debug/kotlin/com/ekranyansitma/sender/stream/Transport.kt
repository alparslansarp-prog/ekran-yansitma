package com.ekranyansitma.sender.stream

/**
 * DEBUG derlemesindeki baglanti yontemi: SIFRESIZ TCP prototipi.
 * Bu dosya yalnizca src/debug altindadir; release'te ayni adli bos surumu kullanilir.
 */
object Transport {
  const val NAME = "Şifresiz TCP prototipi (yalnızca debug)"
  const val AVAILABLE = true

  /** Alicidaki debug Transport ile ayni olmali. */
  private const val DEFAULT_PORT = 47800

  /** @param target "192.168.1.20" veya "192.168.1.20:47800" */
  fun createSender(target: String, listener: StreamSender.Listener): StreamSender? {
    val trimmed = target.trim()
    if (trimmed.isEmpty()) return null
    val host = trimmed.substringBefore(':')
    val port = trimmed.substringAfter(':', "").toIntOrNull() ?: DEFAULT_PORT
    return PlainTcpSender(host, port, listener)
  }
}
