package com.ekranyansitma.sender.stream

import com.ekranyansitma.protocol.MediaFrame

/**
 * Kodlanan kareleri aliciya gonderen baglanti katmani.
 * Somut gerceklestirme derleme tipine gore `Transport` nesnesinden gelir
 * (debug: sifresiz TCP prototipi; release: henuz yok).
 */
interface StreamSender {
  fun start()

  /** Kodlayici is parcaciginda cagrilir; beklemeden doner. */
  fun send(frame: MediaFrame)

  fun close()

  sealed interface State {
    data object Connecting : State

    data object Connected : State

    data class Failed(val reason: String?) : State
  }

  /** Geri cagrilar ag is parcaciginda gelir. */
  interface Listener {
    fun onStateChanged(state: State)

    /** Yeni baglanti kuruldu veya kareler atildi; alici cozmeye devam edebilsin diye anahtar kare gerekli. */
    fun onKeyframeNeeded()
  }
}
