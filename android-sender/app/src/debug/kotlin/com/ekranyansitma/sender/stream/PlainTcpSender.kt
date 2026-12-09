package com.ekranyansitma.sender.stream

import android.util.Log
import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameCodec
import com.ekranyansitma.protocol.MediaFrameType
import java.io.BufferedOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * SIFRESIZ, KIMLIK DOGRULAMASIZ TCP istemcisi. Yalnizca FAZ 3 prototipi icin, yalnizca debug derlemesinde.
 *
 * Baglanti koparsa [RETRY_DELAY_MS] sonra yeniden dener. Ag yetisemezse bayat kareler atilir ve
 * anahtar kare istenir: gecikmenin birikmesindense kisa bir donma tercih edilir.
 */
internal class PlainTcpSender(
  private val host: String,
  private val port: Int,
  private val listener: StreamSender.Listener,
) : StreamSender {

  private val queue = ArrayBlockingQueue<MediaFrame>(QUEUE_CAPACITY)
  private val worker = thread(start = false, name = "PlainTcpSender") { connectLoop() }

  /** Kodlayicinin son SPS/PPS'i; her yeni baglantinin basinda gonderilir. */
  @Volatile private var lastConfig: MediaFrame? = null
  @Volatile private var connected = false
  @Volatile private var awaitingKeyframe = true
  @Volatile private var closed = false
  @Volatile private var socket: Socket? = null

  override fun start() = worker.start()

  override fun send(frame: MediaFrame) {
    when (frame.type) {
      MediaFrameType.VIDEO_CONFIG -> {
        lastConfig = frame
        if (connected) enqueue(frame)
      }
      MediaFrameType.VIDEO_FRAME -> {
        if (!connected) return
        if (awaitingKeyframe) {
          if (!frame.keyframe) return
          awaitingKeyframe = false
        }
        enqueue(frame)
      }
      else -> Unit // ses sonraki adimlarda
    }
  }

  override fun close() {
    closed = true
    socket?.close()
    worker.interrupt()
  }

  private fun enqueue(frame: MediaFrame) {
    if (!queue.offer(frame)) {
      Log.w(TAG, "Gonderim kuyrugu dolu: ${queue.size} kare atildi, anahtar kare isteniyor")
      queue.clear()
      awaitingKeyframe = true
      listener.onKeyframeNeeded()
    }
  }

  private fun connectLoop() {
    while (!closed) {
      try {
        listener.onStateChanged(StreamSender.State.Connecting)
        Socket().use { s ->
          socket = s
          s.tcpNoDelay = true
          s.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
          val out = BufferedOutputStream(s.getOutputStream(), WRITE_BUFFER_BYTES)
          queue.clear()
          lastConfig?.let { MediaFrameCodec.write(it, out) }
          awaitingKeyframe = true
          connected = true
          Log.i(TAG, "Baglandi: $host:$port")
          listener.onStateChanged(StreamSender.State.Connected)
          listener.onKeyframeNeeded()
          while (!closed) {
            val frame = queue.poll(POLL_TIMEOUT_MS, TimeUnit.MILLISECONDS) ?: continue
            MediaFrameCodec.write(frame, out)
          }
        }
      } catch (e: IOException) {
        if (!closed) {
          Log.w(TAG, "Baglanti hatasi: ${e.message}")
          listener.onStateChanged(StreamSender.State.Failed(e.message))
        }
      } catch (e: InterruptedException) {
        break
      } finally {
        connected = false
        socket = null
      }
      if (!closed) {
        try {
          Thread.sleep(RETRY_DELAY_MS)
        } catch (e: InterruptedException) {
          break
        }
      }
    }
  }

  companion object {
    private const val TAG = "PlainTcpSender"
    /** 60 fps'te ~0,5 sn; daha fazlasi biriktiyse ag yetismiyor demektir. */
    private const val QUEUE_CAPACITY = 30
    private const val CONNECT_TIMEOUT_MS = 3_000
    private const val POLL_TIMEOUT_MS = 200L
    private const val RETRY_DELAY_MS = 2_000L
    private const val WRITE_BUFFER_BYTES = 64 * 1024
  }
}
