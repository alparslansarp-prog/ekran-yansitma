package com.ekranyansitma.sender.stream

import android.util.Log
import com.ekranyansitma.protocol.tls.PinnedTrustManager
import com.ekranyansitma.protocol.tls.Tls
import com.ekranyansitma.sender.security.DeviceIdentity

/**
 * DEBUG derlemesindeki baglanti yontemi: FAZ 3 prototipi. Iki yol:
 * - "192.168.1.20"            -> SIFRESIZ TCP (port 47800)
 * - "192.168.1.20#<parmakizi>" -> TLS 1.3, alicinin 64 karakterlik parmak izi sabitlenir (port 47801)
 * Bu dosya yalnizca src/debug altindadir; release'te ayni adli bos surumu kullanilir.
 */
object Transport {
  const val NAME = "Debug prototipi: şifresiz TCP veya IP#parmakizi ile TLS 1.3"
  const val AVAILABLE = true

  /** Alicidaki debug Transport ile ayni olmali. */
  private const val PLAIN_PORT = 47800
  private const val TLS_PORT = 47801
  private const val TAG = "Transport"

  /** @param target "192.168.1.20", "192.168.1.20:47800" veya "192.168.1.20#<parmak izi>" */
  fun createSender(target: String, listener: StreamSender.Listener): StreamSender? {
    val trimmed = target.trim()
    if (trimmed.isEmpty()) return null
    val address = trimmed.substringBefore('#')
    val pin = trimmed.substringAfter('#', "").lowercase().takeIf { it.isNotEmpty() }
    val host = address.substringBefore(':')
    val explicitPort = address.substringAfter(':', "").toIntOrNull()
    if (pin == null) return DebugTcpSender(host, explicitPort ?: PLAIN_PORT, listener, tls = null)
    val identity = DeviceIdentity.getOrCreate()
    Log.i(TAG, "Bu cihazin parmak izi: ${identity.fingerprint}")
    val context = Tls.context(identity, PinnedTrustManager { it == pin })
    return DebugTcpSender(host, explicitPort ?: TLS_PORT, listener, context)
  }
}
