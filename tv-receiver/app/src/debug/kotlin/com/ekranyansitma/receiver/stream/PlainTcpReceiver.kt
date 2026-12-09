package com.ekranyansitma.receiver.stream

import android.util.Log
import com.ekranyansitma.protocol.MediaFrameCodec
import com.ekranyansitma.protocol.ProtocolException
import java.io.BufferedInputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * SIFRESIZ, KIMLIK DOGRULAMASIZ TCP sunucusu. Yalnizca FAZ 3 prototipi icin, yalnizca debug derlemesinde.
 * Ayni anda tek gonderici kabul eder; medya cerceveleri docs/protokol.md bolum 6.1 bicimindedir.
 */
internal class PlainTcpReceiver(
  private val port: Int,
  private val listener: StreamReceiver.Listener,
) : StreamReceiver {

  @Volatile private var server: ServerSocket? = null
  @Volatile private var client: Socket? = null

  override fun start() {
    thread(name = "PlainTcpReceiver") { acceptLoop() }
  }

  override fun stop() {
    server?.close()
    client?.close()
  }

  private fun acceptLoop() {
    try {
      ServerSocket().use { ss ->
        ss.reuseAddress = true
        ss.bind(InetSocketAddress(port))
        server = ss
        Log.i(TAG, "Dinleniyor: port $port")
        while (!ss.isClosed) {
          val socket = try {
            ss.accept()
          } catch (e: IOException) {
            break // stop() sunucuyu kapatti
          }
          handle(socket)
        }
      }
    } catch (e: IOException) {
      Log.e(TAG, "Sunucu acilamadi", e)
    }
  }

  private fun handle(socket: Socket) {
    client = socket
    var reason: String? = null
    try {
      socket.tcpNoDelay = true
      listener.onConnected(socket.inetAddress.hostAddress ?: "?")
      val input = BufferedInputStream(socket.getInputStream(), READ_BUFFER_BYTES)
      while (true) {
        val frame = MediaFrameCodec.read(input) ?: break
        listener.onFrame(frame)
      }
    } catch (e: ProtocolException) {
      reason = "Protokol hatası: ${e.message}"
    } catch (e: IOException) {
      reason = "Bağlantı hatası: ${e.message}"
    } finally {
      socket.close()
      client = null
      listener.onDisconnected(reason)
    }
  }

  companion object {
    private const val TAG = "PlainTcpReceiver"
    private const val READ_BUFFER_BYTES = 256 * 1024
  }
}
