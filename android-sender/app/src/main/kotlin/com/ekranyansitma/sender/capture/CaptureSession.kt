package com.ekranyansitma.sender.capture

import com.ekranyansitma.protocol.ControlMessage.PlaybackMode
import com.ekranyansitma.sender.stream.LinkStatus
import com.ekranyansitma.sender.stream.StreamSender
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Yakalama servisi ile arayuz arasinda paylasilan durum (tek surec icinde). */
object CaptureSession {
  private val _state = MutableStateFlow<CaptureState>(CaptureState.Idle)
  val state: StateFlow<CaptureState> = _state.asStateFlow()

  /** TV'ye baglanti durumu; yansitma yoksa `null`. */
  private val _link = MutableStateFlow<LinkStatus?>(null)
  val link: StateFlow<LinkStatus?> = _link.asStateFlow()

  val stats = CaptureStats()

  /** Kullanicinin sectigi oynatma modu; varsayilan Film (ses-goruntu senkron). */
  private val _playbackMode = MutableStateFlow(PlaybackMode.FILM)
  val playbackMode: StateFlow<PlaybackMode> = _playbackMode.asStateFlow()

  /** Calisan gonderici; mod degisikligi aninda iletilsin diye servis tarafindan atanir. */
  @Volatile internal var activeSender: StreamSender? = null

  fun setPlaybackMode(mode: PlaybackMode) {
    _playbackMode.value = mode
    activeSender?.setPlaybackMode(mode)
  }

  internal fun update(newState: CaptureState) {
    _state.value = newState
  }

  internal fun updateLink(newLink: LinkStatus?) {
    _link.value = newLink
  }
}

sealed interface CaptureState {
  data object Idle : CaptureState

  /** [receiver]: yansitilan TV'nin adi. */
  data class Running(val config: EncoderConfig, val codecName: String, val audio: AudioStatus, val receiver: String) : CaptureState

  /** Yansitma kullanici istemeden durdu; arayuz ve bildirim nedenini aciklar. */
  data class Stopped(val reason: StopReason, val receiver: String, val detail: String? = null) : CaptureState

  /**
   * Yansitmayi [by] adli cihaz devraldi; yakalama durduruldu (gizlilik: yerinden edilen cihazda ekran
   * kaydi surmez). Yalnizca kullanici "Yeniden baglan" ile yeniden baslatabilir.
   */
  data class Replaced(val by: String) : CaptureState
}

enum class AudioStatus { ON, NO_PERMISSION, ERROR }

/** Kullanicinin "Durdur"u disinda yansitmayi bitiren nedenler. */
enum class StopReason {
  /** Ekran kilitlendi: Android (15+) ekran paylasimini kendisi durdurur. */
  SCREEN_LOCKED,

  /** Durum cubugundaki "Paylasimi durdur" veya baska bir ekran paylasimi/kaydi. */
  SYSTEM,

  /** TV'de eslesme silinmis. */
  NOT_PAIRED,

  /** Ilk baglantida TV el sikismaya yanit vermedi (cogunlukla ekran koruyucuda donmus alici). */
  TV_NOT_RESPONDING,

  /** TV'deki uygulamanin surumu farkli. */
  VERSION,

  ERROR,
}
