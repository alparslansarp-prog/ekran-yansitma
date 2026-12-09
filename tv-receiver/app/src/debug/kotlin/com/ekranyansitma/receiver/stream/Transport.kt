package com.ekranyansitma.receiver.stream

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import com.ekranyansitma.protocol.tls.PinnedTrustManager
import com.ekranyansitma.protocol.tls.Tls
import com.ekranyansitma.receiver.security.DeviceIdentity
import java.net.Inet4Address

/**
 * DEBUG derlemesindeki baglanti yontemi: FAZ 3 prototipi. Iki port birlikte dinlenir:
 * - 47800: SIFRESIZ TCP
 * - 47801: TLS 1.3 (gonderici bu cihazin parmak izini sabitler; eslesme henuz yok, her gonderici kabul)
 * Bu dosya yalnizca src/debug altindadir; release'te ayni adli bos surumu kullanilir.
 */
object Transport {
  const val NAME = "Debug prototipi: şifresiz TCP (47800) ve TLS 1.3 (47801)"

  /** Gondericideki debug Transport ile ayni olmali. */
  private const val PLAIN_PORT = 47800
  private const val TLS_PORT = 47801
  private const val TAG = "Transport"

  fun createReceiver(listener: StreamReceiver.Listener): StreamReceiver? {
    val identity = DeviceIdentity.getOrCreate()
    // Gondericiye girilecek tam deger; FAZ 4'te QR ile tasinacak
    Log.i(TAG, "Bu cihazin parmak izi: ${identity.fingerprint}")
    // Eslesme olmadigi icin prototipte her gonderici kabul edilir (parmak izi kayda yazilir)
    val tls = Tls.context(identity, PinnedTrustManager { true })
    return MultiReceiver(
      listOf(
        DebugTcpReceiver(PLAIN_PORT, listener, tls = null),
        DebugTcpReceiver(TLS_PORT, listener, tls),
      ),
    )
  }

  /** Gondericiye elle girilecek adres ve TLS icin parmak izinin kisa bicimi. */
  fun connectionHint(context: Context): String? {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val addresses = cm.getLinkProperties(cm.activeNetwork)?.linkAddresses ?: return null
    val ip = addresses.map { it.address }.firstOrNull { it is Inet4Address && !it.isLoopbackAddress } ?: return null
    val fp = Tls.shortFingerprint(DeviceIdentity.getOrCreate().fingerprint)
    return "${ip.hostAddress}  •  TLS parmak izi: $fp…"
  }

  private class MultiReceiver(private val parts: List<StreamReceiver>) : StreamReceiver {
    override fun start() = parts.forEach { it.start() }

    override fun stop() = parts.forEach { it.stop() }

    override fun requestKeyframe() = parts.forEach { it.requestKeyframe() }
  }
}
