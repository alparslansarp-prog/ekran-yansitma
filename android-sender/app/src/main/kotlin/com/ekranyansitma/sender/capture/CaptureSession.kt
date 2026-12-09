package com.ekranyansitma.sender.capture

import com.ekranyansitma.sender.stream.StreamSender
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Yakalama servisi ile arayuz arasinda paylasilan durum (tek surec icinde). */
object CaptureSession {
  private val _state = MutableStateFlow<CaptureState>(CaptureState.Idle)
  val state: StateFlow<CaptureState> = _state.asStateFlow()

  /** Aliciya baglanti durumu; gonderim yoksa `null`. */
  private val _link = MutableStateFlow<StreamSender.State?>(null)
  val link: StateFlow<StreamSender.State?> = _link.asStateFlow()

  val stats = CaptureStats()

  internal fun update(newState: CaptureState) {
    _state.value = newState
  }

  internal fun updateLink(newLink: StreamSender.State?) {
    _link.value = newLink
  }
}

sealed interface CaptureState {
  data object Idle : CaptureState

  /** [audio]: ses durumu, arayuzde gosterilir (orn. "Ses: Opus …" veya neden kapali oldugu). */
  data class Running(val config: EncoderConfig, val codecName: String, val audio: String) : CaptureState

  data class Failed(val message: String) : CaptureState
}
