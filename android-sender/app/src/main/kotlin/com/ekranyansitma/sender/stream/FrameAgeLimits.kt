package com.ekranyansitma.sender.stream

import com.ekranyansitma.protocol.ControlMessage.PlaybackMode
import com.ekranyansitma.protocol.MediaFrameType

/**
 * Yakalanmis ama henuz gonderilememis bir karenin ne zaman "bayat" sayilip atilacagi.
 * Yas = su an - karenin yakalama ani (pts); kare kuyruktan cikarken olculur.
 *
 * Goruntu: [VIDEO_US]'den eski kare gostermeye degmez; atilir ve anahtar kare istenir (gecikme birikmesin).
 *
 * Ses moda gore ayridir (docs/test-sonuclari/2026-12-25-ses-atma-siniri.md). Ses kuyruga zaten ~117 ms
 * yasinda gelir (yakalama tamponu + kodlayici); buyuk bir goruntu karesinin yazilmasi 55–127 ms surdugunde
 * arkasinda bekleyen ses 150 ms'yi asiyor ve atiliyordu: TV'de kisa kesinti.
 * - Film: alici sesi zaten ~265 ms sonra calar ve gec gelen sesi, olagan varis gecikmesinin en cok 300 ms
 *   ustune kadar tamponla karsilar (alicida `PlayoutScheduler.MAX_STALL_RESERVE_US`). Bundan yasli ses
 *   alicida da kirpilirdi; [AUDIO_FILM_US] bu tavanin hemen altidir.
 * - Oyun / sunum: oncelik dusuk gecikme; gec ses alicinin ses hedefini (gecikmesini) buyuttugu icin sinir dar.
 */
object FrameAgeLimits {
  const val VIDEO_US = 150_000L
  const val AUDIO_FILM_US = 400_000L
  const val AUDIO_LOW_LATENCY_US = 150_000L

  fun audioUs(mode: PlaybackMode): Long = when (mode) {
    PlaybackMode.FILM -> AUDIO_FILM_US
    PlaybackMode.LOW_LATENCY -> AUDIO_LOW_LATENCY_US
  }

  /** Yapilandirma kareleri (SPS/PPS, Opus basligi) hicbir zaman bayat sayilmaz. */
  fun isStale(type: MediaFrameType, ageUs: Long, mode: PlaybackMode): Boolean = when (type) {
    MediaFrameType.VIDEO_FRAME -> ageUs > VIDEO_US
    MediaFrameType.AUDIO_FRAME -> ageUs > audioUs(mode)
    else -> false
  }
}
