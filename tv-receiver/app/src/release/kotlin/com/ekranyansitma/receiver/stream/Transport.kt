package com.ekranyansitma.receiver.stream

import android.content.Context

/** RELEASE derlemesindeki baglanti: yalnizca TLS 1.3 ([SecureReceiver]). Sifresiz yol yoktur. */
object Transport {
  /** Release'te goruntunun ustune bilgi satiri cizilmez. */
  const val SHOW_STREAM_STATS = false

  const val NAME = "TLS 1.3 (şifreli, parmak izi doğrulamalı)"

  fun createReceiver(context: Context, listener: StreamReceiver.Listener): StreamReceiver? =
    SecureReceiver.create(context, listener)

  fun connectionHint(context: Context): String? = SecureReceiver.connectionHint(context)
}
