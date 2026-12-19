package com.ekranyansitma.receiver.stream

import com.ekranyansitma.protocol.ClockSample
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.MediaFrame

/**
 * Gondericiden medya cercevelerini alan baglanti katmani.
 * Somut gerceklestirme derleme tipine gore `Transport` nesnesinden gelir
 * (release: yalnizca TLS 1.3; debug: TLS 1.3 + olcum icin sifresiz TCP).
 */
interface StreamReceiver {
  fun start()

  fun stop()

  /** Kontrol baglantisi varsa gondericiden anahtar kare ister; yoksa bir sey yapmaz. */
  fun requestKeyframe()

  /** TV ekran koruyucuya girdi veya cikti; bagli gondericiye bildirilir. Arayuz is parcacigindan cagrilabilir. */
  fun setScreensaver(active: Boolean) {}

  /** Geri cagrilar ag is parcaciklarinda gelir. */
  interface Listener {
    fun onConnected(peer: String)

    fun onFrame(frame: MediaFrame)

    /** @param reason Hata yoksa (karsi taraf duzgun kapattiysa) `null`. */
    fun onDisconnected(reason: String?)

    /**
     * Yeni kontrol baglantisi kuruldu; onceki saat olcumleri artik gecersiz.
     * [announce]: kullanici yansitmayi kendisi baslatti (`hello.takeover`); TV kisa bir "[ad] baglandi"
     * bildirimi gosterir. Otomatik yeniden baglanmada `false`.
     */
    fun onControlConnected(deviceName: String, announce: Boolean)

    /**
     * Kontrol kanalindaki her ping/pong'un sonucu (docs/protokol.md bolum 7).
     * [ClockSample.offsetUs] = gondericinin saati eksi alicinin saati.
     */
    fun onClockSample(sample: ClockSample)

    /** Gonderici oynatma modunu bildirdi (baglaninca ve kullanici degistirince). */
    fun onPlaybackModeChanged(mode: ControlMessage.PlaybackMode) {}
  }
}
