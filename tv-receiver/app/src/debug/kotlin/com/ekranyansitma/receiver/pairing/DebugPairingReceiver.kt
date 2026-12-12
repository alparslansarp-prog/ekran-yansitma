package com.ekranyansitma.receiver.pairing

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.ekranyansitma.protocol.pairing.PairingRecords
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * YALNIZCA DEBUG — adim 5'e (PIN eslesmesi) kadar gecici eslestirme yolu (proje sahibinin 12 Aralik 2026
 * karari). Release APK'da bulunmadigini `checkReleaseApk` dogrular (src/debug siniflari yasak listesinde).
 *
 * Kullanim (gondericinin parmak izi TV logunda: "Eslesmemis gonderici reddedildi, parmak izi: ..."):
 *   adb shell am broadcast -a com.ekranyansitma.receiver.debug.PAIR -n com.ekranyansitma.receiver/.pairing.DebugPairingReceiver --es fp <64 karakter> --es name "Telefon"
 *   adb shell am broadcast -a com.ekranyansitma.receiver.debug.UNPAIR -n ... --es fp <64 karakter>
 *   adb shell am broadcast -a com.ekranyansitma.receiver.debug.LIST -n ...
 * Sonuc logcat'te, etiket "DebugPairing". Kayit uygulama verisinde kalir; ayni anahtarla imzali release
 * APK uzerine kurulunca da korunur.
 */
class DebugPairingReceiver : BroadcastReceiver() {
  private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

  override fun onReceive(context: Context, intent: Intent) {
    val store = PairingStore.get(context)
    val fp = intent.getStringExtra("fp")?.trim()?.lowercase()
    val pending = goAsync()
    scope.launch {
      try {
        when (intent.action) {
          ACTION_PAIR -> {
            if (fp == null || !PairingRecords.isValidFingerprint(fp)) {
              Log.w(TAG, "PAIR: gecersiz parmak izi (64 karakter onaltilik olmali): $fp")
            } else {
              store.pair(intent.getStringExtra("name") ?: "Debug eslesmesi", fp)
              Log.i(TAG, "Eslesti: $fp")
            }
          }
          ACTION_UNPAIR -> if (fp != null) {
            store.unpair(fp)
            Log.i(TAG, "Eslesme silindi: $fp")
          }
          ACTION_LIST -> {
            val r = store.current()
            Log.i(TAG, "${r.devices.size} eslesmis cihaz, gecmis ${r.history.size} kayit")
            r.devices.forEach { Log.i(TAG, "  ${it.name}  ${it.fingerprint}  son=${it.lastConnectedMs}") }
          }
        }
      } catch (e: Exception) {
        Log.e(TAG, "Islem basarisiz: ${intent.action}", e)
      } finally {
        pending.finish()
      }
    }
  }

  private companion object {
    const val TAG = "DebugPairing"
    const val ACTION_PAIR = "com.ekranyansitma.receiver.debug.PAIR"
    const val ACTION_UNPAIR = "com.ekranyansitma.receiver.debug.UNPAIR"
    const val ACTION_LIST = "com.ekranyansitma.receiver.debug.LIST"
  }
}
