package com.ekranyansitma.receiver.stream

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import java.net.InetAddress

/**
 * Ayrilan gondericiyle kalan dogrudan Wi-Fi baglantisini (TDLS) bozar.
 *
 * Neden: ayni modemdeki iki cihaz yogun trafikte modemi atlayip dogrudan konusabilir (TDLS; Wi-Fi yongasi
 * kendiliginden kurar). Gonderici Wi-Fi'den haber vermeden dusup geri gelince alici eski dogrudan
 * baglantiyi var sanmaya devam ediyor: iki cihaz modeme ulasiyor ama birbirine dakikalarca ulasamiyor
 * (docs/test-sonuclari/2026-12-12-faz4-adim7-yeniden-baglanma.md). Baglanti bitince acikca bozulursa
 * sonraki paketler yeniden modem uzerinden gider.
 */
class TdlsCleaner(context: Context) {
  private val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

  fun onPeerGone(address: String) {
    val w = wifi ?: return
    // Cagri engelleyici degil ama ad cozumleme yapmasin diye yalnizca IP adresi beklenir
    runCatching {
      val peer = InetAddress.getByName(address)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        w.setTdlsEnabled(peer, false, Runnable::run) { ok -> Log.i(TAG, "dogrudan baglanti bozma istegi: kabul=$ok") }
      } else {
        w.setTdlsEnabled(peer, false)
        Log.i(TAG, "dogrudan baglanti bozma istegi gonderildi")
      }
    }.onFailure { Log.w(TAG, "dogrudan baglanti bozulamadi", it) }
  }

  private companion object {
    const val TAG = "TdlsCleaner"
  }
}
