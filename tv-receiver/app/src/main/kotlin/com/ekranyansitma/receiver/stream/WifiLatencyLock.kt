package com.ekranyansitma.receiver.stream

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log

/**
 * Alici acikken Wi-Fi'yi dusuk gecikme modunda tutar (WIFI_MODE_FULL_LOW_LATENCY).
 *
 * Neden: Wi-Fi guc tasarrufunda modem TV'ye gelen paketleri TV uyanana kadar bekletir
 * (beacon araligi ~102 ms); olcumde telefon -> TV ping p95 ~100 ms ve 200-400 ms
 * takilmalar goruldu. Bu mod guc tasarrufunu kapatir. Android yalnizca uygulama on
 * plandayken ve ekran acikken uygular; arka planda kendiliginden etkisizdir.
 */
class WifiLatencyLock(context: Context) {
  private val lock: WifiManager.WifiLock? =
    (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager)
      ?.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, TAG)
      ?.apply { setReferenceCounted(false) }

  fun acquire() {
    val l = lock ?: run {
      Log.w(TAG, "WifiManager yok, kilit alinmadi")
      return
    }
    runCatching { l.acquire() }
      .onSuccess { Log.i(TAG, "dusuk gecikme kilidi alindi (held=${l.isHeld})") }
      .onFailure { Log.w(TAG, "kilit alinamadi", it) }
  }

  fun release() {
    val l = lock ?: return
    if (l.isHeld) runCatching { l.release() }
    Log.i(TAG, "dusuk gecikme kilidi birakildi")
  }

  private companion object {
    const val TAG = "WifiLatencyLock"
  }
}
