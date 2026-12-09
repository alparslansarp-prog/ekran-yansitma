package com.ekranyansitma.receiver.stream

import android.content.Context
import android.net.ConnectivityManager
import java.net.Inet4Address

/**
 * DEBUG derlemesindeki baglanti yontemi: SIFRESIZ TCP prototipi.
 * Bu dosya yalnizca src/debug altindadir; release'te ayni adli bos surumu kullanilir.
 */
object Transport {
  const val NAME = "Şifresiz TCP prototipi (yalnızca debug)"

  /** Gondericideki debug Transport ile ayni olmali. */
  private const val PORT = 47800

  fun createReceiver(listener: StreamReceiver.Listener): StreamReceiver? = PlainTcpReceiver(PORT, listener)

  /** Gondericiye elle girilecek adres, orn. "192.168.1.20:47800". */
  fun connectionHint(context: Context): String? {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val addresses = cm.getLinkProperties(cm.activeNetwork)?.linkAddresses ?: return null
    val ip = addresses.map { it.address }.firstOrNull { it is Inet4Address && !it.isLoopbackAddress } ?: return null
    return "${ip.hostAddress}:$PORT"
  }
}
