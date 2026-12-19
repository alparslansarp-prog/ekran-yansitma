package com.ekranyansitma.receiver.stream

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log

/**
 * TV'nin ekran koruyucusunu izler.
 *
 * Bostayken ekran koruyucu engellenmez (TV kalite maddesi TV-BY). Ekran koruyucu acilinca uygulama arka plana
 * duser ([android.app.Activity.onStop]); bu sirada sunucu ve yayin acik kalmali ki telefon TV'yi bulabilsin.
 *
 * Uygulama ekrani kendisi uyandiramaz: Android 14'ten beri bunun icin gereken TURN_SCREEN_ON izni uygulamalara
 * kendiliginden verilmiyor (19 Aralik 2026, Grundig Google TV'de denendi). Ekran koruyucudayken baglanan
 * gondericinin goruntusu, kumandada bir tusa basilinca gorunur; durum [onChange] ile gondericiye bildirilir.
 */
class Screensaver(context: Context, private val onChange: (Boolean) -> Unit = {}) {
  private val appContext = context.applicationContext

  /** Ekran koruyucu su an acik mi (yalniz [start] ile [stop] arasinda izlenir). */
  var active = false
    private set

  private val receiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
      active = intent.action == Intent.ACTION_DREAMING_STARTED
      Log.i(TAG, if (active) "Ekran koruyucu acildi" else "Ekran koruyucu kapandi")
      onChange(active)
    }
  }

  fun start() {
    val filter = IntentFilter().apply {
      addAction(Intent.ACTION_DREAMING_STARTED)
      addAction(Intent.ACTION_DREAMING_STOPPED)
    }
    // Sistem yayinlari: disa aktarma bayragi gerekmez
    appContext.registerReceiver(receiver, filter)
  }

  fun stop() {
    appContext.unregisterReceiver(receiver)
    active = false
  }

  private companion object {
    const val TAG = "Screensaver"
  }
}
