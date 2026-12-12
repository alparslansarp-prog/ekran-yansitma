package com.ekranyansitma.sender.stream

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import java.io.IOException
import java.net.Socket

/**
 * [LocalNetwork]'un Android uygulamasi: baglantilar yalnizca Wi-Fi (veya Ethernet) agindan acilir;
 * Wi-Fi kapaliyken mobil veri uzerinden yerel IP'ye bosuna deneme yapilmaz. Wi-Fi geri geldiginde
 * [ConnectivityManager.NetworkCallback.onAvailable] bekleyen yeniden denemeyi hemen uyandirir.
 *
 * Internet yetenegi istenmez: TV'nin bulundugu ag internete cikmiyor olabilir.
 */
class WifiNetwork(context: Context) : LocalNetwork {
  private val connectivity = context.getSystemService(ConnectivityManager::class.java)
  private val lock = Object()
  private val available = LinkedHashSet<Network>()
  private var changes = 0L

  private val callback = object : ConnectivityManager.NetworkCallback() {
    override fun onAvailable(network: Network) {
      Log.i(TAG, "Yerel ag kullanilabilir: $network")
      synchronized(lock) {
        available += network
        changes++
        lock.notifyAll()
      }
    }

    override fun onLost(network: Network) {
      Log.i(TAG, "Yerel ag kayboldu: $network")
      synchronized(lock) { available -= network }
    }
  }

  init {
    val request = NetworkRequest.Builder()
      .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
      .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
      .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
      .build()
    connectivity.registerNetworkCallback(request, callback)
  }

  override fun bind(socket: Socket) {
    val network = synchronized(lock) { available.lastOrNull() } ?: throw IOException("Wi-Fi bağlı değil")
    network.bindSocket(socket)
  }

  override fun awaitChange(timeoutMs: Long) {
    synchronized(lock) {
      val seen = changes
      val deadline = System.nanoTime() + timeoutMs * 1_000_000
      while (changes == seen) {
        val leftMs = (deadline - System.nanoTime()) / 1_000_000
        if (leftMs <= 0) return
        lock.wait(leftMs)
      }
    }
  }

  override fun close() {
    runCatching { connectivity.unregisterNetworkCallback(callback) }
  }

  private companion object {
    const val TAG = "WifiNetwork"
  }
}
