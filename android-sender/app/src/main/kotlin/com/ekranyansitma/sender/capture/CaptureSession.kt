package com.ekranyansitma.sender.capture

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Yakalama servisi ile arayuz arasinda paylasilan durum (tek surec icinde). */
object CaptureSession {
  private val _state = MutableStateFlow<CaptureState>(CaptureState.Idle)
  val state: StateFlow<CaptureState> = _state.asStateFlow()

  val stats = CaptureStats()

  internal fun update(newState: CaptureState) {
    _state.value = newState
  }
}

sealed interface CaptureState {
  data object Idle : CaptureState

  data class Running(val config: EncoderConfig, val codecName: String) : CaptureState

  data class Failed(val message: String) : CaptureState
}
