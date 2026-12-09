package com.ekranyansitma.receiver.stream

import com.ekranyansitma.protocol.MediaFrame

/**
 * Gondericiden medya cercevelerini alan baglanti katmani.
 * Somut gerceklestirme derleme tipine gore `Transport` nesnesinden gelir
 * (debug: sifresiz TCP prototipi; release: henuz yok).
 */
interface StreamReceiver {
  fun start()

  fun stop()

  /** Geri cagrilar ag is parcaciginda gelir. */
  interface Listener {
    fun onConnected(peer: String)

    fun onFrame(frame: MediaFrame)

    /** @param reason Hata yoksa (karsi taraf duzgun kapattiysa) `null`. */
    fun onDisconnected(reason: String?)
  }
}
