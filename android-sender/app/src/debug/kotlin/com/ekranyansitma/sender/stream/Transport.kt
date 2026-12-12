package com.ekranyansitma.sender.stream

import android.content.Context
import android.util.Log

/**
 * DEBUG derlemesindeki baglanti yontemi. Iki yol:
 * - "192.168.1.20"            -> SIFRESIZ TCP (port 47800), yalnizca debug
 * - "192.168.1.20#<parmakizi>" -> TLS 1.3, release ile ayni yol ([SecureTarget])
 * Bu dosya yalnizca src/debug altindadir; release'te yalnizca TLS yolu olan surumu kullanilir.
 */
object Transport {
  const val NAME = "Debug: şifresiz TCP veya IP#parmakizi ile TLS 1.3"
  /** Elle adres yazma ve istatistikler arayuzde yalnizca debug derlemesinde gorunur. */
  const val DEBUG_TOOLS = true

  /** Alicidaki debug Transport ile ayni olmali. */
  private const val PLAIN_PORT = 47800
  private const val TAG = "Transport"

  /** @param target "192.168.1.20", "192.168.1.20:47800" veya "192.168.1.20#<parmak izi>" */
  fun createSender(context: Context, target: String, listener: StreamSender.Listener): StreamSender? {
    val trimmed = target.trim()
    if (trimmed.isEmpty()) return null
    if ('#' in trimmed) return SecureTarget.createSender(context, trimmed, listener)
    val host = trimmed.substringBefore(':')
    val port = trimmed.substringAfter(':', "").toIntOrNull() ?: PLAIN_PORT
    Log.w(TAG, "SIFRESIZ baglanti (yalnizca debug): $host:$port")
    return StreamClient(host, port, DeviceName.get(context), DebugTcpConnector, listener, WifiNetwork(context))
  }
}
