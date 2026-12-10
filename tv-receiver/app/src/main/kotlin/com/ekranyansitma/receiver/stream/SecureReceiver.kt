package com.ekranyansitma.receiver.stream

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import com.ekranyansitma.protocol.tls.PinnedTrustManager
import com.ekranyansitma.protocol.tls.Tls
import com.ekranyansitma.receiver.security.DeviceIdentity
import java.net.Inet4Address

/**
 * Release'teki (ve debug'daki TLS yolundaki) baglanti: TLS 1.3, istemci sertifikasi zorunlu (mTLS),
 * tek port. Docs/protokol.md bolum 3–4 ve 8 (soru 2).
 *
 * GECICI (FAZ 4 adim 2 → adim 4): eslesmis cihaz listesi henuz yok; sertifikasi olan her gonderici
 * kabul edilir ve parmak izi kayda yazilir. Adim 4'te [isAuthorized] eslesmis listeye baglanacak ve
 * eslesmemis gonderici reddedilecek (FAZ 4 kapi kriteri "Yetki").
 */
object SecureReceiver {
  /** Sabit port; mDNS ile de duyurulur (DiscoveryAdvertiser). Gonderici portu kesiften alir. */
  const val PORT = 47801
  private const val TAG = "SecureReceiver"

  fun create(listener: StreamReceiver.Listener): StreamReceiver {
    val identity = DeviceIdentity.getOrCreate()
    Log.i(TAG, "Bu cihazin parmak izi: ${identity.fingerprint}")
    val context = Tls.context(identity, PinnedTrustManager { true })
    return StreamServer(PORT, listener, StreamServer.tls(context)) { fingerprint ->
      Log.i(TAG, "Gonderici kabul edildi (eslesme listesi adim 4'te): $fingerprint")
      true
    }
  }

  /** Gondericiye elle girilecek adres ve parmak izinin kisa bicimi (QR/mDNS gelene kadar). */
  fun connectionHint(context: Context): String? {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val addresses = cm.getLinkProperties(cm.activeNetwork)?.linkAddresses ?: return null
    val ip = addresses.map { it.address }.firstOrNull { it is Inet4Address && !it.isLoopbackAddress } ?: return null
    val fp = Tls.shortFingerprint(DeviceIdentity.getOrCreate().fingerprint)
    return "${ip.hostAddress}  •  TLS parmak izi: $fp…"
  }
}
