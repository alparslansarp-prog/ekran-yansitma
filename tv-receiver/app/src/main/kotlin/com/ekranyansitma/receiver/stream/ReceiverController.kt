package com.ekranyansitma.receiver.stream

import android.util.Log
import android.view.Surface
import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

/**
 * Baglantidan gelen kareleri, ekran yuzeyi hazir oldugunda kod cozucuye iletir.
 * Yuzey sonradan hazir olursa son yapilandirma (SPS/PPS) saklandigi icin yeniden baslatilabilir.
 */
class ReceiverController : StreamReceiver.Listener, VideoDecoder.Listener {

  data class State(
    val peer: String? = null,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val lastError: String? = null,
  )

  private val lock = Any()
  private var surface: Surface? = null
  private var decoder: VideoDecoder? = null
  private var lastConfig: MediaFrame? = null
  private val rendered = AtomicLong()

  private val _state = MutableStateFlow(State())
  val state: StateFlow<State> = _state.asStateFlow()

  val renderedFrames: Long
    get() = rendered.get()

  fun attachSurface(newSurface: Surface) {
    synchronized(lock) {
      surface = newSurface
      lastConfig?.let { startDecoder(it) }
    }
  }

  fun detachSurface() {
    synchronized(lock) {
      decoder?.release()
      decoder = null
      surface = null
    }
  }

  fun release() = detachSurface()

  override fun onConnected(peer: String) {
    Log.i(TAG, "Gonderici baglandi: $peer")
    _state.update { State(peer = peer) }
  }

  override fun onFrame(frame: MediaFrame) {
    synchronized(lock) {
      if (frame.type == MediaFrameType.VIDEO_CONFIG) {
        lastConfig = frame
        startDecoder(frame)
      } else {
        decoder?.submit(frame)
      }
    }
  }

  override fun onDisconnected(reason: String?) {
    Log.i(TAG, "Gonderici ayrildi: ${reason ?: "normal kapanis"}")
    synchronized(lock) {
      decoder?.release()
      decoder = null
      lastConfig = null
    }
    _state.update { State(lastError = reason) }
  }

  override fun onVideoSizeChanged(width: Int, height: Int) {
    _state.update { it.copy(videoWidth = width, videoHeight = height) }
  }

  override fun onFrameRendered() {
    rendered.incrementAndGet()
  }

  private fun startDecoder(config: MediaFrame) {
    val s = surface ?: return
    val d = decoder ?: VideoDecoder(s, this).also { decoder = it }
    d.submit(config)
  }

  companion object {
    private const val TAG = "ReceiverController"
  }
}
