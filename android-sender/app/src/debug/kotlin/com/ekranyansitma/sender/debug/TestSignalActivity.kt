package com.ekranyansitma.sender.debug

import android.app.Activity
import android.graphics.Color
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTimestamp
import android.media.AudioTrack
import android.os.Bundle
import android.util.Log
import android.view.Choreographer
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

/**
 * YALNIZCA DEBUG: ses/goruntu senkronu ve gecikme testleri icin test sinyali.
 * Her saniyenin basinda 100 ms boyunca 1 kHz bip calar ve ekran beyaz yanar.
 *
 * Flas, sesin HOPARLORDEN CIKTIGI ana gore yakilir (AudioTrack zaman damgasindan): telefonda bip ile
 * flas ayni anda gorunur/duyulur. Alicida ikisi arasindaki fark ses/goruntu kaymasidir; kamera ile
 * "ekrandan ekrana" olcumde de kullanilir.
 *
 * Baslatma: adb shell am start -n com.ekranyansitma.sender/.debug.TestSignalActivity
 */
class TestSignalActivity : Activity(), Choreographer.FrameCallback {
  private lateinit var view: TextView
  private var track: AudioTrack? = null
  @Volatile private var running = false
  private val ts = AudioTimestamp()
  private var seconds = 0L

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    view = TextView(this).apply {
      gravity = Gravity.CENTER
      textSize = 64f
      setTextColor(Color.GRAY)
      setBackgroundColor(Color.BLACK)
    }
    setContentView(view)
  }

  override fun onResume() {
    super.onResume()
    val t = AudioTrack.Builder()
      .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
      .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
      .setTransferMode(AudioTrack.MODE_STREAM)
      .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
      .build()
    track = t
    running = true
    t.play()
    thread(name = "TestSignalAudio") { generate(t) }
    Choreographer.getInstance().postFrameCallback(this)
  }

  override fun onPause() {
    running = false
    Choreographer.getInstance().removeFrameCallback(this)
    track?.let { runCatching { it.stop() }; it.release() }
    track = null
    super.onPause()
  }

  /** Surekli PCM yazar; her saniyenin ilk 100 ms'si bip, gerisi sessizlik. */
  private fun generate(t: AudioTrack) {
    val chunkFrames = RATE / 100 // 10 ms
    val buf = ShortArray(chunkFrames * 2)
    var frame = 0L
    while (running) {
      for (i in 0 until chunkFrames) {
        val f = frame + i
        val v = if (f % RATE < BEEP_FRAMES) (AMPLITUDE * sin(2 * PI * TONE_HZ * f / RATE)).toInt().toShort() else 0
        buf[2 * i] = v
        buf[2 * i + 1] = v
      }
      if (t.write(buf, 0, buf.size, AudioTrack.WRITE_BLOCKING) < 0) break
      frame += chunkFrames
    }
  }

  override fun doFrame(frameTimeNanos: Long) {
    if (!running) return
    val t = track
    if (t != null && t.getTimestamp(ts)) {
      // Su anda hoparlorden cikan ornek
      val playing = ts.framePosition + (frameTimeNanos - ts.nanoTime) * RATE / 1_000_000_000L
      val on = playing >= 0 && playing % RATE < BEEP_FRAMES
      view.setBackgroundColor(if (on) Color.WHITE else Color.BLACK)
      val s = playing / RATE
      if (s != seconds) {
        seconds = s
        view.text = s.toString()
        // Bu saniyenin bipinin hoparlorden cikis ani (System.nanoTime, µs): alicidaki "SES BASI"
        // kaydiyla eslestirilerek uctan uca ses gecikmesi olculur (pts'ye guvenmeden).
        val beepUs = (ts.nanoTime + (s * RATE - ts.framePosition) * 1_000_000_000L / RATE) / 1_000
        Log.i(TAG, "BIP $s hoparlor=$beepUs")
      }
    }
    Choreographer.getInstance().postFrameCallback(this)
  }

  private companion object {
    const val TAG = "TestSignal"
    const val RATE = 48_000
    const val TONE_HZ = 1_000
    const val BEEP_FRAMES = RATE / 10
    const val AMPLITUDE = 12_000
  }
}
