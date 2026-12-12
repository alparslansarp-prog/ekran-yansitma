package com.ekranyansitma.receiver.stream

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import com.ekranyansitma.protocol.tls.PinnedTrustManager
import com.ekranyansitma.protocol.tls.Tls
import com.ekranyansitma.receiver.pairing.PairingStore
import com.ekranyansitma.receiver.security.DeviceIdentity
import java.net.Inet4Address
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Release'teki (ve debug'daki TLS yolundaki) baglanti: TLS 1.3, istemci sertifikasi zorunlu (mTLS),
 * tek port. Docs/protokol.md bolum 3–4 ve 8 (soru 2).
 *
 * Yetki (FAZ 4 adim 4): TLS el sikismasi her istemci sertifikasini kabul eder; kontrol baglantisinda
 * gondericinin parmak izi [PairingStore]'daki eslesmis listede yoksa baglanti reddedilir. Eslesmis
 * gondericinin baglantisi gecmise yazilir. Eslesme adim 5'e kadar yalnizca debug derlemesindeki adb
 * komutuyla eklenir (DebugPairingReceiver; proje sahibinin 12 Aralik 2026 karari).
 */
object SecureReceiver {
  /** Sabit port; mDNS ile de duyurulur (DiscoveryAdvertiser). Gonderici portu kesiften alir. */
  const val PORT = 47801
  private const val TAG = "SecureReceiver"

  private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

  fun create(context: Context, listener: StreamReceiver.Listener): StreamReceiver {
    val identity = DeviceIdentity.getOrCreate()
    Log.i(TAG, "Bu cihazin parmak izi: ${identity.fingerprint}")
    val store = PairingStore.get(context)
    val tls = Tls.context(identity, PinnedTrustManager { true })
    return StreamServer(PORT, listener, StreamServer.tls(tls)) { fingerprint -> authorize(store, fingerprint) }
  }

  /** Ag is parcacigindan cagrilir (StreamServer kontrol baglantisi). */
  private fun authorize(store: PairingStore, fingerprint: String?): Boolean {
    val paired = store.isPairedBlocking(fingerprint)
    if (paired && fingerprint != null) {
      Log.i(TAG, "Eslesmis gonderici kabul edildi: ${Tls.shortFingerprint(fingerprint)}")
      scope.launch { runCatching { store.recordConnection(fingerprint) }.onFailure { Log.w(TAG, "Gecmis yazilamadi", it) } }
    } else {
      // Tam parmak izi: adim 5'e kadar debug'da adb ile eslestirmek icin gerekir (gizli degil)
      Log.w(TAG, "Eslesmemis gonderici reddedildi, parmak izi: $fingerprint")
    }
    return paired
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
