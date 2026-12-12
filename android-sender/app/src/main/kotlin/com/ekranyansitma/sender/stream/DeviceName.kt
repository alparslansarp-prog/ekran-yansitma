package com.ekranyansitma.sender.stream

import android.content.Context
import android.os.Build
import android.provider.Settings

/**
 * Aliciya bildirilen cihaz adi (`hello.deviceName`): kullanicinin Ayarlar'da verdigi ad (orn. "Galaxy A37"),
 * yoksa model kodu. TV'deki "[ad] baglandi" bildiriminde ve devralma mesajinda gorunur.
 */
object DeviceName {
  private const val MAX_CHARS = 40

  fun get(context: Context): String {
    val name = Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
      ?.replace(Regex("\\s+"), " ")?.trim()?.take(MAX_CHARS)
    return if (name.isNullOrEmpty()) Build.MODEL else name
  }
}
