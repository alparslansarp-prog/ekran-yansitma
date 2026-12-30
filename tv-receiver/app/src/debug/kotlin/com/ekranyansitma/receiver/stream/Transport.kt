package com.ekranyansitma.receiver.stream

import android.content.Context

/**
 * DEBUG derlemesindeki baglanti: release ile ayni TLS sunucusu ([SecureReceiver], port 47801) ve
 * yaninda olcum icin SIFRESIZ TCP (port 47800). Sifresiz yol yalnizca bu dosyada ve
 * [DebugTcpServerSockets]'te vardir; release APK'da bulunmadigini `checkReleaseApk` dogrular.
 */
object Transport {
  const val NAME = "Debug: şifresiz TCP (47800) ve TLS 1.3 (47801)"

  /** Gondericideki debug Transport ile ayni olmali. */
  private const val PLAIN_PORT = 47800

  /** Ekranda teknik bilgi (IP, parmak izi; yansitirken kare hizi ve gecikme) yalniz debug'da. */
  const val SHOW_TECH_INFO = true

  fun createReceiver(context: Context, listener: StreamReceiver.Listener): StreamReceiver? = MultiReceiver(
    listOf(
      StreamServer(PLAIN_PORT, listener, DebugTcpServerSockets) { _, _ -> true },
      SecureReceiver.create(context, listener),
    ),
  )

  fun connectionHint(context: Context): String? = SecureReceiver.connectionHint(context)

  private class MultiReceiver(private val parts: List<StreamReceiver>) : StreamReceiver {
    override fun start() = parts.forEach { it.start() }

    override fun stop() = parts.forEach { it.stop() }

    override fun requestKeyframe() = parts.forEach { it.requestKeyframe() }

    override fun setScreensaver(active: Boolean) = parts.forEach { it.setScreensaver(active) }
  }
}
