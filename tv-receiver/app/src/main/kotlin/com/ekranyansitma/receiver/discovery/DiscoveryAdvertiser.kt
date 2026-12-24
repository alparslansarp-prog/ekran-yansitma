package com.ekranyansitma.receiver.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import com.ekranyansitma.protocol.Discovery
import com.ekranyansitma.protocol.Protocol
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Aliciyi yerel agda mDNS / DNS-SD ile duyurur (docs/protokol.md bolum 2): servis tipi
 * [Protocol.SERVICE_TYPE], servis adi "<cihaz adi> (<id onegi>)", TXT `v`, `id`, `n` (gorunen ad).
 * Yalnizca TLS portu duyurulur; debug'daki sifresiz port bilerek yayinlanmaz.
 *
 * Android 14 (Grundig Google TV'de olculdu) ayni adli baska bir servis varsa (orn. TV kumandasinin
 * `_androidtvremote2._tcp` servisi cihaz adiyla yayinda) kaydi hic geri cagri vermeden askida birakir.
 * Bu yuzden servis adi kimlik onekiyle benzersizdir ve [REGISTRATION_TIMEOUT_MS] icinde yanit gelmezse
 * durum [State.TimedOut] olur (ekranda "agda gorunmuyor").
 *
 * Kesif guven KURMAZ: yayini goren herkes adi ve portu gorur; baglanti yine TLS + parmak iziyle dogrulanir.
 */
class DiscoveryAdvertiser(private val context: Context, private val port: Int) {

  sealed interface State {
    data object Off : State
    data object Registering : State
    /** [name]: telefonda gorunecek ad (TXT `n`); servis adi bundan farkli, kimlik onekli. */
    data class Advertised(val name: String) : State
    data class Failed(val errorCode: Int) : State
    /** Sistem kayda hic yanit vermedi. */
    data object TimedOut : State
  }

  private val nsd = context.getSystemService(NsdManager::class.java)
  private val _state = MutableStateFlow<State>(State.Off)
  val state: StateFlow<State> = _state.asStateFlow()

  private var listener: NsdManager.RegistrationListener? = null
  private val handler = Handler(Looper.getMainLooper())
  private val timeout = Runnable {
    if (_state.value == State.Registering) {
      Log.w(TAG, "Yayin ${REGISTRATION_TIMEOUT_MS / 1000} sn icinde onaylanmadi (sistem yanit vermedi)")
      _state.value = State.TimedOut
    }
  }

  private var screensaver = false
  /** Eski kayit sistemden silinince yeniden kaydedilsin (TXT degisti). */
  private var restartAfterUnregister = false

  /**
   * Ekran koruyucu durumu TXT `ss` ile duyurulur (protokol v1.1.1); degisince kayit silinip yeniden yapilir.
   * Bilgi bayat kalabilir: ekran koruyucudan baska bir ekrana cikilirsa alici sureci donmus kalir ve `ss=1` surer.
   */
  @Synchronized
  fun setScreensaver(active: Boolean) {
    if (screensaver == active) return
    screensaver = active
    if (listener == null) return
    Log.i(TAG, "Ekran koruyucu=$active: yayin yenileniyor")
    restartAfterUnregister = true
    stop()
  }

  @Synchronized
  fun start() {
    if (listener != null) return
    val id = ReceiverId.getOrCreate(context)
    val displayName = displayName(context)
    val info = NsdServiceInfo().apply {
      serviceName = Discovery.instanceName(displayName, id)
      serviceType = Protocol.SERVICE_TYPE
      port = this@DiscoveryAdvertiser.port
      Discovery.txt(id, displayName, screensaver = screensaver).forEach { (key, value) -> setAttribute(key, value) }
    }
    val l = object : NsdManager.RegistrationListener {
      override fun onServiceRegistered(registered: NsdServiceInfo) {
        handler.removeCallbacks(timeout)
        Log.i(TAG, "Yayinda: \"${registered.serviceName}\" ${Protocol.SERVICE_TYPE} port $port ss=$screensaver")
        _state.value = State.Advertised(displayName)
      }

      override fun onRegistrationFailed(failed: NsdServiceInfo, errorCode: Int) {
        handler.removeCallbacks(timeout)
        Log.w(TAG, "Yayin baslatilamadi: hata $errorCode")
        _state.value = State.Failed(errorCode)
        synchronized(this@DiscoveryAdvertiser) { if (listener === this) listener = null }
      }

      override fun onServiceUnregistered(unregistered: NsdServiceInfo) {
        Log.i(TAG, "Yayin durdu")
        val again = synchronized(this@DiscoveryAdvertiser) { restartAfterUnregister.also { restartAfterUnregister = false } }
        if (again) start()
      }

      override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {
        Log.w(TAG, "Yayin durdurulamadi: hata $errorCode")
      }
    }
    listener = l
    _state.value = State.Registering
    Log.i(TAG, "Yayin isteniyor: \"${info.serviceName}\" port $port")
    nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, l)
    handler.postDelayed(timeout, REGISTRATION_TIMEOUT_MS)
  }

  @Synchronized
  fun stop() {
    handler.removeCallbacks(timeout)
    val l = listener ?: return
    listener = null
    // Kayit basarisiz olduysa dinleyici sistemde yoktur; IllegalArgumentException zararsiz
    runCatching { nsd.unregisterService(l) }.onFailure { Log.w(TAG, "Yayin kaydi zaten yok: ${it.message}") }
    _state.value = State.Off
  }

  companion object {
    private const val TAG = "DiscoveryAdvertiser"

    /**
     * Yayinda (TXT `n`) ve QR'da (`n`) gorunen ad: kullanicinin Ayarlar'da verdigi cihaz adi
     * (orn. "Salon TV"), yoksa model adi.
     */
    fun displayName(context: Context): String =
      Discovery.serviceName(Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME), Build.MODEL)

    /** Probing normalde ~1 sn surer (TV logu); 10 sn yanitsizlik askida kalmis kayit demektir. */
    private const val REGISTRATION_TIMEOUT_MS = 10_000L
  }
}
