package com.ekranyansitma.receiver.stream

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.pairing.PinExchange
import com.ekranyansitma.protocol.pairing.PinGate
import com.ekranyansitma.protocol.pairing.QrExchange
import com.ekranyansitma.protocol.pairing.QrGate
import com.ekranyansitma.protocol.pairing.QrPayload
import com.ekranyansitma.protocol.tls.PinnedTrustManager
import com.ekranyansitma.protocol.tls.Tls
import com.ekranyansitma.receiver.discovery.DiscoveryAdvertiser
import com.ekranyansitma.receiver.discovery.ReceiverId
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
 * PIN (FAZ 4 adim 5, bolum 3.3) veya QR (adim 6, bolum 3.2) ile eslesebilir: PIN istek gelince ekranda
 * gosterilir ([pinPrompt]); QR bekleme ekraninda hep durur ([qrText]). Ikisi de yalnizca bellekte tutulur.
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

  /** QR'in tek kullanimlik anahtari; uygulama sureci boyunca bellekte. */
  private val qrGate = QrGate()

  /** Ekranda gosterilecek PIN istegi: bir gonderici su an PIN bekliyor. */
  data class PinPrompt(val pin: String, val deviceName: String, val attemptsLeft: Int)

  private val _pinPrompt = MutableStateFlow<PinPrompt?>(null)
  val pinPrompt: StateFlow<PinPrompt?> = _pinPrompt.asStateFlow()

  /** Cok fazla yanlis PIN: PIN yolunun kilidinin bitis ani (`System.currentTimeMillis`), kilitli degilse `null` (v1.0.10). */
  private val _pinLockedUntil = MutableStateFlow<Long?>(null)
  val pinLockedUntil: StateFlow<Long?> = _pinLockedUntil.asStateFlow()

  fun create(context: Context, listener: StreamReceiver.Listener): StreamReceiver {
    val identity = DeviceIdentity.getOrCreate()
    Log.i(TAG, "Bu cihazin parmak izi: ${identity.fingerprint}")
    val store = PairingStore.get(context)
    val tls = Tls.context(identity, PinnedTrustManager { true })
    return StreamServer(
      PORT,
      listener,
      StreamServer.tls(tls),
      pairing = { request, input, out, fingerprint, name ->
        when (request.method) {
          ControlMessage.PairMethod.PIN -> pairWithPin(store, identity.fingerprint, input, out, fingerprint, name)
          ControlMessage.PairMethod.QR -> pairWithQr(store, identity.fingerprint, request, out, fingerprint, name)
        }
      },
    ) { fingerprint, name -> authorize(store, fingerprint, name) }
  }

  /**
   * Ag is parcacigindan cagrilir (StreamServer kontrol baglantisi). [fingerprint] TLS istemci
   * sertifikasindan gelir; [deviceName] yalnizca eslesmis parmak izi icin kayda yazilir (ad degismis olabilir).
   */
  private fun authorize(store: PairingStore, fingerprint: String?, deviceName: String): Boolean {
    val paired = store.isPairedBlocking(fingerprint)
    if (paired && fingerprint != null) {
      Log.i(TAG, "Eslesmis gonderici kabul edildi: ${Tls.shortFingerprint(fingerprint)}")
      scope.launch { runCatching { store.recordConnection(fingerprint, deviceName) }.onFailure { Log.w(TAG, "Gecmis yazilamadi", it) } }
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
    // Artan bekleme (v1.0.10): kilitliyken PIN gosterilmez, deneme yapilamaz
    if (PinExchange.refuseIfLocked(pinGate, out)) {
      Log.w(TAG, "PIN eslesmesi reddedildi: cok fazla yanlis deneme, ${pinGate.lockedForMs() / 1000} sn daha kilitli")
      _pinLockedUntil.value = pinGate.lockedUntilMs()
      return false
    }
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
      _pinLockedUntil.value = pinGate.lockedUntilMs()
      pinGate.release()
    }
  }

  /** Ag is parcacigindan cagrilir. QR anahtari ve kanit loglanmaz. */
  private fun pairWithQr(
    store: PairingStore,
    ownFingerprint: String,
    request: ControlMessage.PairRequest,
    out: OutputStream,
    senderFingerprint: String,
    deviceName: String,
  ): Boolean =
    QrExchange.serveReceiver(request, out, qrGate, senderFingerprint, ownFingerprint) {
      runBlocking { store.pair(deviceName, senderFingerprint) }
      Log.i(TAG, "QR ile eslesti: $deviceName ${Tls.shortFingerprint(senderFingerprint)}")
    }.also { ok -> if (!ok) Log.w(TAG, "QR eslesmesi reddedildi (suresi dolmus, kullanilmis veya baska QR)") }

  /**
   * Bekleme ekranindaki QR'in metni (bolum 3.2): gecerli anahtar, bu cihazin IPv4 adresi, portu ve parmak
   * izi. Anahtar kullanilinca veya 5 dk dolunca metin degisir; arayuz bunu periyodik cagirarak gorur.
   * Ag adresi yoksa `null`. Metin anahtari icerir: loglanmaz.
   */
  fun qrText(context: Context): String? {
    val ip = localIpv4(context) ?: return null
    return QrPayload(
      id = ReceiverId.getOrCreate(context),
      host = ip,
      port = PORT,
      fingerprint = DeviceIdentity.getOrCreate().fingerprint,
      key = qrGate.current().key(),
      name = DiscoveryAdvertiser.displayName(context),
    ).encode()
  }

  /** Agdan gelen adi ekranda guvenle gostermek icin: kontrol karakterleri atilir, kisaltilir. */
  private fun shownName(name: String): String =
    name.filterNot { it.isISOControl() }.trim().take(MAX_SHOWN_NAME_CHARS).ifEmpty { "?" }

  /** Gondericiye elle girilecek adres ve parmak izinin kisa bicimi. */
  fun connectionHint(context: Context): String? {
    val ip = localIpv4(context) ?: return null
    val fp = Tls.shortFingerprint(DeviceIdentity.getOrCreate().fingerprint)
    return "$ip  •  TLS parmak izi: $fp…"
  }

  /** Etkin agdaki IPv4 adresi (orn. "192.168.16.130"); yoksa `null`. */
  private fun localIpv4(context: Context): String? {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val addresses = cm.getLinkProperties(cm.activeNetwork)?.linkAddresses ?: return null
    return addresses.map { it.address }.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }?.hostAddress
  }
}
