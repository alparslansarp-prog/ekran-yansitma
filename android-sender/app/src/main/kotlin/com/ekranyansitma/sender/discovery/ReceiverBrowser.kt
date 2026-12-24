package com.ekranyansitma.sender.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import com.ekranyansitma.protocol.Discovery
import com.ekranyansitma.protocol.Protocol
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Yerel agdaki alicilari mDNS / DNS-SD ile bulur (docs/protokol.md bolum 2) ve adreslerini cozer.
 * Kesif guven KURMAZ: listedeki ad ve adres sahte olabilir; baglantida TLS parmak izi dogrulanir.
 *
 * Adres cozme: Android 14+ `registerServiceInfoCallback` (TV'nin adresi degisirse de bildirir; adim 7
 * yeniden baglanma icin), daha eskilerde `resolveService` (ayni anda tek istek; sirayla).
 */
class ReceiverBrowser(context: Context) {

  sealed interface State {
    data object Off : State
    data object Searching : State
    data class Failed(val errorCode: Int) : State
  }

  private val nsd = context.getSystemService(NsdManager::class.java)
  private val executor = Executors.newSingleThreadExecutor { Thread(it, "ReceiverBrowser") }

  private val _receivers = MutableStateFlow<List<FoundReceiver>>(emptyList())
  val receivers: StateFlow<List<FoundReceiver>> = _receivers.asStateFlow()
  private val _state = MutableStateFlow<State>(State.Off)
  val state: StateFlow<State> = _state.asStateFlow()

  private val lock = Any()
  private var discovery: NsdManager.DiscoveryListener? = null
  /** Android 14+: servis adi -> adres izleyicisi. */
  private val infoCallbacks = HashMap<String, Any>()
  /** Android 13 ve alti: cozulmeyi bekleyenler (ayni anda tek `resolveService`). */
  private val resolveQueue = ArrayDeque<NsdServiceInfo>()
  private var resolving = false

  fun start() {
    synchronized(lock) { startLocked() }
  }

  fun stop() {
    synchronized(lock) { stopLocked() }
  }

  private fun startLocked() {
    if (discovery != null) return
    val listener = object : NsdManager.DiscoveryListener {
      override fun onDiscoveryStarted(serviceType: String) {
        Log.i(TAG, "Arama basladi: $serviceType")
      }

      override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
        Log.w(TAG, "Arama baslatilamadi: hata $errorCode")
        _state.value = State.Failed(errorCode)
        synchronized(lock) { if (discovery === this) discovery = null }
      }

      override fun onServiceFound(info: NsdServiceInfo) {
        Log.i(TAG, "Bulundu: \"${info.serviceName}\"")
        watch(info)
      }

      override fun onServiceLost(info: NsdServiceInfo) {
        Log.i(TAG, "Kayboldu: \"${info.serviceName}\"")
        forget(info.serviceName)
      }

      override fun onDiscoveryStopped(serviceType: String) {
        Log.i(TAG, "Arama durdu")
      }

      override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
        Log.w(TAG, "Arama durdurulamadi: hata $errorCode")
      }
    }
    discovery = listener
    _state.value = State.Searching
    nsd.discoverServices(Protocol.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
  }

  private fun stopLocked() {
    val listener = discovery ?: return
    discovery = null
    runCatching { nsd.stopServiceDiscovery(listener) }.onFailure { Log.w(TAG, "Arama zaten durmus: ${it.message}") }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      infoCallbacks.values.forEach { unregisterInfoCallback(it) }
    }
    infoCallbacks.clear()
    resolveQueue.clear()
    _receivers.value = emptyList()
    _state.value = State.Off
  }

  private fun watch(info: NsdServiceInfo) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      watchWithCallback(info)
    } else {
      synchronized(lock) {
        if (discovery == null) return
        resolveQueue.addLast(info)
      }
      resolveNext()
    }
  }

  private fun forget(serviceName: String) {
    synchronized(lock) {
      val callback = infoCallbacks.remove(serviceName)
      if (callback != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) unregisterInfoCallback(callback)
      resolveQueue.removeAll { it.serviceName == serviceName }
    }
    _receivers.update { ReceiverList.remove(it, serviceName) }
  }

  /** Cozulmus servis bilgisini listeye yansitir; bozuk kayit veya IPv4'suz servis listelenmez. */
  private fun publish(info: NsdServiceInfo, hosts: List<java.net.InetAddress>) {
    synchronized(lock) { if (discovery == null) return }
    val receiver = Discovery.parse(info.serviceName, info.attributes)
    val host = ReceiverList.pickHost(hosts)
    if (receiver == null || host == null) {
      Log.w(TAG, "Atlandi: \"${info.serviceName}\" (kayit gecersiz=${receiver == null}, IPv4 yok=${host == null})")
      _receivers.update { ReceiverList.remove(it, info.serviceName) }
      return
    }
    Log.i(TAG, "Cozuldu: \"${receiver.name}\" $host:${info.port} surum=${receiver.version} ss=${receiver.screensaver}")
    _receivers.update { ReceiverList.upsert(it, FoundReceiver(info.serviceName, receiver, host, info.port)) }
  }

  @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
  private fun watchWithCallback(info: NsdServiceInfo) {
    val callback = object : NsdManager.ServiceInfoCallback {
      override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
        Log.w(TAG, "Adres izlenemiyor: \"${info.serviceName}\" hata $errorCode")
        synchronized(lock) { if (infoCallbacks[info.serviceName] === this) infoCallbacks.remove(info.serviceName) }
      }

      override fun onServiceUpdated(updated: NsdServiceInfo) = publish(updated, updated.hostAddresses)

      override fun onServiceLost() {
        _receivers.update { ReceiverList.remove(it, info.serviceName) }
      }

      override fun onServiceInfoCallbackUnregistered() = Unit
    }
    synchronized(lock) {
      if (discovery == null) return
      // Ayni ad yeniden bulunduysa eski izleyici birakilir
      infoCallbacks.remove(info.serviceName)?.let { unregisterInfoCallback(it) }
      infoCallbacks[info.serviceName] = callback
    }
    nsd.registerServiceInfoCallback(info, executor, callback)
  }

  @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
  private fun unregisterInfoCallback(callback: Any) {
    runCatching { nsd.unregisterServiceInfoCallback(callback as NsdManager.ServiceInfoCallback) }
  }

  @Suppress("DEPRECATION") // Yalnizca Android 13 ve altinda; 14+ registerServiceInfoCallback kullanir
  private fun resolveNext() {
    val next = synchronized(lock) {
      if (resolving || discovery == null) return
      resolveQueue.removeFirstOrNull()?.also { resolving = true } ?: return
    }
    nsd.resolveService(next, object : NsdManager.ResolveListener {
      override fun onServiceResolved(info: NsdServiceInfo) {
        publish(info, listOfNotNull(info.host))
        done()
      }

      override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
        Log.w(TAG, "Cozulemedi: \"${info.serviceName}\" hata $errorCode")
        done()
      }

      private fun done() {
        synchronized(lock) { resolving = false }
        resolveNext()
      }
    })
  }

  private companion object {
    const val TAG = "ReceiverBrowser"
  }
}
