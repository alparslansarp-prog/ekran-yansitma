package com.ekranyansitma.receiver.stream

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.pairing.PinExchange
import com.ekranyansitma.protocol.pairing.PinGate
import com.ekranyansitma.protocol.tls.PinnedTrustManager
import com.ekranyansitma.protocol.tls.Tls
import com.ekranyansitma.receiver.pairing.PairingStore
import com.ekranyansitma.receiver.security.DeviceIdentity
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Release'teki (ve debug'daki TLS yolundaki) baglanti: TLS 1.3, istemci sertifikasi zorunlu (mTLS),
 * tek port. Docs/protokol.md bolum 3–4 ve 8 (soru 2).
 *
 * Yetki: TLS el sikismasi her istemci sertifikasini kabul eder; kontrol baglantisinda gondericinin
 * parmak izi [PairingStore]'daki eslesmis listede yoksa oturum acilmaz. Eslesmemis gonderici PIN ile
 * eslesebilir (FAZ 4 adim 5, bolum 3.3): PIN ekranda gosterilir ([pinPrompt]), yalnizca bellekte tutulur.
 * Debug derlemesinde adb ile eslestirme (DebugPairingReceiver) test icin durur.
 */
object SecureReceiver {
  /** Sabit port; mDNS ile de duyurulur (DiscoveryAdvertiser). Gonderici portu kesiften alir. */
  const val PORT = 47801
  private const val TAG = "SecureReceiver"
  private const val MAX_SHOWN_NAME_CHARS = 40

  private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

  /** PIN ve deneme sayaci; uygulama sureci boyunca bellekte. */
  private val pinGate = PinGate()

  /** Ekranda gosterilecek PIN istegi: bir gonderici su an PIN bekliyor. */
  data class PinPrompt(val pin: String, val deviceName: String, val attemptsLeft: Int)

  private val _pinPrompt = MutableStateFlow<PinPrompt?>(null)
  val pinPrompt: StateFlow<PinPrompt?> = _pinPrompt.asStateFlow()

  fun create(context: Context, listener: StreamReceiver.Listener): StreamReceiver {
    val identity = DeviceIdentity.getOrCreate()
    Log.i(TAG, "Bu cihazin parmak izi: ${identity.fingerprint}")
    val store = PairingStore.get(context)
    val tls = Tls.context(identity, PinnedTrustManager { true })
    return StreamServer(
      PORT,
      listener,
      StreamServer.tls(tls),
      pairing = { input, out, fingerprint, name -> pairWithPin(store, identity.fingerprint, input, out, fingerprint, name) },
    ) { fingerprint -> authorize(store, fingerprint) }
  }

  /** Ag is parcacigindan cagrilir (StreamServer kontrol baglantisi). */
  private fun authorize(store: PairingStore, fingerprint: String?): Boolean {
    val paired = store.isPairedBlocking(fingerprint)
    if (paired && fingerprint != null) {
      Log.i(TAG, "Eslesmis gonderici kabul edildi: ${Tls.shortFingerprint(fingerprint)}")
      scope.launch { runCatching { store.recordConnection(fingerprint) }.onFailure { Log.w(TAG, "Gecmis yazilamadi", it) } }
    } else {
      // Tam parmak izi gizli degil; debug'da adb ile eslestirmek icin de kullanilir
      Log.w(TAG, "Eslesmemis gonderici, parmak izi: $fingerprint")
    }
    return paired
  }

  /** Ag is parcacigindan cagrilir. PIN loglanmaz. */
  private fun pairWithPin(
    store: PairingStore,
    ownFingerprint: String,
    input: InputStream,
    out: OutputStream,
    senderFingerprint: String,
    deviceName: String,
  ): Boolean {
    if (!pinGate.tryAcquire()) {
      Log.w(TAG, "PIN eslesmesi reddedildi: baska bir cihaz eslesiyor")
      ControlCodec.write(ControlMessage.PairResult(ok = false, reason = ControlMessage.PairReason.BUSY), out)
      return false
    }
    try {
      _pinPrompt.value = PinPrompt(pinGate.currentPin(), shownName(deviceName), pinGate.attemptsLeft())
      return PinExchange.serveReceiver(input, out, pinGate, senderFingerprint, ownFingerprint) {
        runBlocking { store.pair(deviceName, senderFingerprint) }
        Log.i(TAG, "PIN ile eslesti: $deviceName ${Tls.shortFingerprint(senderFingerprint)}")
      }.also { ok -> if (!ok) Log.w(TAG, "PIN eslesmesi basarisiz, kalan deneme: ${pinGate.attemptsLeft()}") }
    } finally {
      _pinPrompt.value = null
      pinGate.release()
    }
  }

  /** Agdan gelen adi ekranda guvenle gostermek icin: kontrol karakterleri atilir, kisaltilir. */
  private fun shownName(name: String): String =
    name.filterNot { it.isISOControl() }.trim().take(MAX_SHOWN_NAME_CHARS).ifEmpty { "?" }

  /** Gondericiye elle girilecek adres ve parmak izinin kisa bicimi. */
  fun connectionHint(context: Context): String? {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val addresses = cm.getLinkProperties(cm.activeNetwork)?.linkAddresses ?: return null
    val ip = addresses.map { it.address }.firstOrNull { it is Inet4Address && !it.isLoopbackAddress } ?: return null
    val fp = Tls.shortFingerprint(DeviceIdentity.getOrCreate().fingerprint)
    return "${ip.hostAddress}  •  TLS parmak izi: $fp…"
  }
}
