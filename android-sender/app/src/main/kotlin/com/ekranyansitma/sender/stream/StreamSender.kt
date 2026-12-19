package com.ekranyansitma.sender.stream

import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.MediaFrame

/**
 * Kodlanan kareleri aliciya gonderen baglanti katmani.
 * Gerceklestirme [StreamClient]; baglanti turu derleme tipine gore `Transport` nesnesinden gelir
 * (release: yalnizca TLS 1.3; debug: ek olarak sifresiz TCP).
 */
interface StreamSender {
  /** Baglanmaya baslar; [session] aliciya `start` mesajiyla bildirilir (docs/protokol.md bolum 5.2). */
  fun start(session: ControlMessage.Start)

  /**
   * Goruntu boyutu oturum surerken degisti (ekran dondu). Alici yeni boyutu goruntu yapilandirmasindan
   * (SPS) ogrenir; [session] yalnizca sonraki yeniden baglanmalarin `start` mesaji icin saklanir.
   */
  fun updateSession(session: ControlMessage.Start)

  /** Kodlayici is parcaciginda cagrilir; beklemeden doner. */
  fun send(frame: MediaFrame)

  fun close()

  /** Aliciya oynatma modunu bildirir; baglanti yoksa saklanir, baglaninca gonderilir. Beklemeden doner. */
  fun setPlaybackMode(mode: ControlMessage.PlaybackMode)

  sealed interface State {
    data object Connecting : State

    data object Connected : State

    /**
     * Baglanti yok. [retrying] ise gonderici kendiliginden yeniden dener; degilse hata kalicidir (eslesme
     * silinmis, surum farkli) ve bir daha denenmez.
     */
    data class Failed(val problem: LinkProblem, val detail: String? = null, val retrying: Boolean = true) : State

    /**
     * Yansitmayi [by] adli cihaz devraldi (protokol bolum 4, v1.0.7). Kalici: yeniden denenmez; yalnizca
     * kullanici yeniden baslatabilir.
     */
    data class Replaced(val by: String) : State
  }

  /** Geri cagrilar ag is parcaciginda gelir. */
  interface Listener {
    fun onStateChanged(state: State)

    /** Yeni baglanti kuruldu veya kareler atildi; alici cozmeye devam edebilsin diye anahtar kare gerekli. */
    fun onKeyframeNeeded()

    /**
     * Ag durumuna gore goruntu bit hizi: kodlayicinin en yuksek bit hizinin carpani (0 < [scale] <= 1).
     * Beklemeden donmeli (ag is parcaciginda cagrilir).
     */
    fun onVideoBitrateScale(scale: Float) {}

    /** TV ekran koruyucuda mi (v1.1.0): goruntu, kumandada bir tusa basilinca gorunur. */
    fun onScreensaver(active: Boolean) {}
  }
}
