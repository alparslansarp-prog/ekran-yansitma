package com.ekranyansitma.sender.pairing

import android.content.Intent
import com.ekranyansitma.protocol.pairing.QrPayload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Telefonun kendi kamerasiyla (veya baska bir uygulamadan) acilan eslesme baglantisi:
 * `ekranyansit://pair?...` (docs/protokol.md bolum 3.2, proje sahibinin 12 Aralik 2026 karari).
 *
 * Baglanti eslesmeyi KENDILIGINDEN baslatmaz: ekran once "[TV adi] ile eslesilsin mi?" diye sorar
 * ([MainScreen]). Baglanti tek kullanimlik anahtar icerir: metni hicbir yere loglanmaz, yalnizca bellekte
 * bekler ve islenince silinir. Lansmandan once dogrulanmis https baglantisina (Android App Link) tasinacak
 * (docs/yapilacaklar.md).
 */
object PairingLinks {
  private val _pending = MutableStateFlow<String?>(null)

  /** Onay bekleyen baglanti metni; yoksa `null`. */
  val pending: StateFlow<String?> = _pending.asStateFlow()

  /**
   * Activity'ye gelen [intent] bir eslesme baglantisiysa metnini bekletir ve intent'ten siler (ekran
   * donunce veya activity yeniden kurulunca ikinci kez islenmesin). Baska intent'lere dokunmaz.
   */
  fun offer(intent: Intent?) {
    if (intent?.action != Intent.ACTION_VIEW) return
    val data = intent.data ?: return
    if (data.scheme != QrPayload.SCHEME || data.host != HOST) return
    _pending.value = intent.dataString
    intent.data = null
  }

  /** Baglanti islendi (onaylandi veya reddedildi). */
  fun consume() {
    _pending.value = null
  }

  private const val HOST = "pair"
}
