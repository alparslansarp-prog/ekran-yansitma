package com.ekranyansitma.sender.stream

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.core.content.edit

/**
 * Aliciya bildirilen cihaz adi (`hello.deviceName`): kullanicinin uygulama ayarlarinda yazdigi ad; yoksa
 * telefonun Ayarlar'daki adi (kisi adi icerebilir), o da yoksa model kodu. TV'deki "[ad] baglandi"
 * bildiriminde ve devralma mesajinda baska cihazlarda gorunur.
 */
object DeviceName {
  const val MAX_CHARS = 40
  private const val PREFS_NAME = "sender"
  private const val PREF_NAME = "display_name"

  fun get(context: Context): String = clean(prefs(context).getString(PREF_NAME, null)) ?: default(context)

  /** Kullanici ad yazmadiysa kullanilan ad. */
  fun default(context: Context): String =
    clean(Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)) ?: Build.MODEL

  /** Bos ad, varsayilana doner. */
  fun set(context: Context, name: String) {
    val cleaned = clean(name)
    prefs(context).edit { if (cleaned == null) remove(PREF_NAME) else putString(PREF_NAME, cleaned) }
  }

  /** Satir sonu ve denetim karakterleri bosluga cevrilir, ad kisaltilir; bossa `null`. */
  internal fun clean(name: String?): String? =
    name?.replace(Regex("[\\s\\p{Cntrl}]+"), " ")?.trim()?.take(MAX_CHARS)
      // Kesim bir emojinin ortasina denk gelirse yarim karakter birakilmaz
      ?.let { if (it.isNotEmpty() && it.last().isHighSurrogate()) it.dropLast(1) else it }
      ?.trim()?.ifEmpty { null }

  private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
