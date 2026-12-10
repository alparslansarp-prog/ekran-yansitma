package com.ekranyansitma.receiver.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.ekranyansitma.protocol.Discovery
import com.ekranyansitma.protocol.Protocol
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Aliciyi yerel agda mDNS / DNS-SD ile duyurur (docs/protokol.md bolum 2): servis tipi
 * [Protocol.SERVICE_TYPE], ad = cihaz adi, TXT `v` ve `id`. Yalnizca TLS portu duyurulur; debug'daki
 * sifresiz port bilerek yayinlanmaz.
 *
 * Kesif guven KURMAZ: yayini goren herkes adi ve portu gorur; baglanti yine TLS + parmak iziyle dogrulanir.
 */
class DiscoveryAdvertiser(private val context: Context, private val port: Int) {

  sealed interface State {
    data object Off : State
    data object Registering : State
    /** [name]: agda gercekte gorunen ad (Android cakismada degistirebilir, orn. "Salon TV (2)"). */
    data class Advertised(val name: String) : State
    data class Failed(val errorCode: Int) : State
  }

  private val nsd = context.getSystemService(NsdManager::class.java)
  private val _state = MutableStateFlow<State>(State.Off)
  val state: StateFlow<State> = _state.asStateFlow()

  private var listener: NsdManager.RegistrationListener? = null

  @Synchronized
  fun start() {
    if (listener != null) return
    val info = NsdServiceInfo().apply {
      serviceName = Discovery.serviceName(deviceName(), Build.MODEL)
      serviceType = Protocol.SERVICE_TYPE
      port = this@DiscoveryAdvertiser.port
      Discovery.txt(ReceiverId.getOrCreate(context)).forEach { (key, value) -> setAttribute(key, value) }
    }
    val l = object : NsdManager.RegistrationListener {
      override fun onServiceRegistered(registered: NsdServiceInfo) {
        Log.i(TAG, "Yayinda: \"${registered.serviceName}\" ${Protocol.SERVICE_TYPE} port $port")
        _state.value = State.Advertised(registered.serviceName)
      }

      override fun onRegistrationFailed(failed: NsdServiceInfo, errorCode: Int) {
        Log.w(TAG, "Yayin baslatilamadi: hata $errorCode")
        _state.value = State.Failed(errorCode)
        synchronized(this@DiscoveryAdvertiser) { if (listener === this) listener = null }
      }

      override fun onServiceUnregistered(unregistered: NsdServiceInfo) {
        Log.i(TAG, "Yayin durdu")
      }

      override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {
        Log.w(TAG, "Yayin durdurulamadi: hata $errorCode")
      }
    }
    listener = l
    _state.value = State.Registering
    Log.i(TAG, "Yayin isteniyor: \"${info.serviceName}\" port $port")
    nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, l)
  }

  @Synchronized
  fun stop() {
    val l = listener ?: return
    listener = null
    // Kayit basarisiz olduysa dinleyici sistemde yoktur; IllegalArgumentException zararsiz
    runCatching { nsd.unregisterService(l) }.onFailure { Log.w(TAG, "Yayin kaydi zaten yok: ${it.message}") }
    _state.value = State.Off
  }

  /** Kullanicinin Ayarlar'da verdigi cihaz adi (orn. "Salon TV"); yoksa `null`. */
  private fun deviceName(): String? = Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)

  private companion object {
    const val TAG = "DiscoveryAdvertiser"
  }
}
