package com.ekranyansitma.receiver.discovery

import android.content.Context
import androidx.core.content.edit
import com.ekranyansitma.protocol.Discovery
import java.util.UUID

/**
 * Alicinin kalici kimligi (docs/protokol.md bolum 2, TXT `id`): ilk acilista uretilen UUID.
 * Gonderici ayni TV'yi IP degisse de bununla tanir. Gizli degildir (agda acikca yayinlanir).
 *
 * GECICI (FAZ 4 adim 3 → adim 4): SharedPreferences'ta; adim 4'te DataStore'a (bolum 3.5) tasinacak,
 * mevcut deger korunarak.
 */
object ReceiverId {
  private const val PREFS = "discovery"
  private const val KEY = "receiver_id"

  @Synchronized
  fun getOrCreate(context: Context): String {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val stored = prefs.getString(KEY, null)
    val id = resolve(stored) { UUID.randomUUID().toString() }
    if (id != stored) prefs.edit { putString(KEY, id) }
    return id
  }

  /** Kayitli deger gecerliyse onu, degilse (yok/bozuk) yeni uretileni dondurur. */
  internal fun resolve(stored: String?, generate: () -> String): String =
    stored?.takeIf { Discovery.isValidId(it) } ?: generate().also {
      check(Discovery.isValidId(it)) { "Uretilen kimlik gecersiz: $it" }
    }
}
