package com.ekranyansitma.sender.pairing

import android.util.Log
import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.Protocol
import com.ekranyansitma.protocol.ProtocolException
import com.ekranyansitma.protocol.pairing.PinExchange
import com.ekranyansitma.protocol.tls.Identity
import com.ekranyansitma.protocol.tls.PinnedTrustManager
import com.ekranyansitma.protocol.tls.Tls
import com.ekranyansitma.sender.stream.StreamClient
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.net.Socket
import javax.net.ssl.SSLSocket

/**
 * PIN eslesmesinin ag tarafi (docs/protokol.md bolum 3.3).
 *
 * Eslesme baglantisinda TV'nin sertifikasi henuz bilinmez, bu yuzden YALNIZCA bu baglantida her
 * sertifika kabul edilir. Guven J-PAKE onayindan gelir: onaya iki tarafin TLS'te gordugu parmak izleri
 * katilir; araya giren bir uc PIN'i bilmeden onayi tutturamaz (her denemede tek tahmin). Eslesmeden
 * sonra yansitma baglantilari kayitli parmak iziyle sabitlenir (SecureTarget).
 */
class PinPairingClient(
  private val identityProvider: () -> Identity,
  private val deviceName: String,
) : PinPairingController.Opener {

  /** Arka plan is parcaciginda (Keystore erisimi) cagrilir. */
  override fun open(host: String, port: Int): PinPairingController.Opened {
    val identity = identityProvider()
    val socket = connect(identity, host, port)
    try {
      socket.soTimeout = REPLY_TIMEOUT_MS
      val receiverFingerprint = Tls.peerFingerprint(socket)
      val input = BufferedInputStream(socket.getInputStream())
      val out = BufferedOutputStream(socket.getOutputStream())
      val reply = hello(input, out)
      if (reply.paired) {
        socket.close()
        return PinPairingController.Opened.AlreadyPaired
      }
      ControlCodec.write(ControlMessage.PairRequest(ControlMessage.PairMethod.PIN), out)
      Log.i(TAG, "PIN istendi: $host:$port, alici ${Tls.shortFingerprint(receiverFingerprint)}")
      return PinPairingController.Opened.WaitingForPin(
        Session(socket, input, out, identity.fingerprint, receiverFingerprint),
        screensaver = reply.screensaver,
      )
    } catch (e: Exception) {
      runCatching { socket.close() }
      throw e
    }
  }

  /** Yalnizca `hello` / `hello_ack`: eslesme baslatmadan TV'nin durumunu okur. */
  override fun screensaverActive(host: String, port: Int): Boolean =
    connect(identityProvider(), host, port).use { socket ->
      hello(BufferedInputStream(socket.getInputStream()), BufferedOutputStream(socket.getOutputStream())).screensaver
    }

  private fun hello(input: BufferedInputStream, out: BufferedOutputStream): ControlMessage.HelloAck {
    ControlCodec.write(ControlMessage.Hello(Protocol.VERSION, ControlMessage.Role.CONTROL, deviceName, pairing = true), out)
    return when (val reply = ControlCodec.read(input)) {
      is ControlMessage.HelloAck -> {
        if (reply.v != Protocol.VERSION) throw ProtocolException("Alıcı farklı bir protokol sürümü kullanıyor (${reply.v})")
        reply
      }
      is ControlMessage.Error -> throw ProtocolException("Alıcı hatası: ${reply.message}")
      null -> throw IOException("Alıcı bağlantıyı kapattı")
      else -> throw ProtocolException("hello_ack beklenirken: $reply")
    }
  }

  /** TV PIN'i gosterirken acik bekleyen baglanti; tek deneme icindir. */
  private class Session(
    private val socket: Socket,
    private val input: BufferedInputStream,
    private val out: BufferedOutputStream,
    private val ownFingerprint: String,
    override val receiverFingerprint: String,
  ) : PinPairingController.PinSession {

    override fun submit(pin: String): PinExchange.SenderOutcome {
      // Kullanici PIN'i yazarken TV mesgul cevabi gondermis olabilir; o zaman ilk okuma onu verir
      socket.soTimeout = REPLY_TIMEOUT_MS
      val started = System.nanoTime()
      return PinExchange.runSender(input, out, pin, ownFingerprint, receiverFingerprint).also {
        Log.i(TAG, "PIN eslesmesi sonucu: $it (${(System.nanoTime() - started) / 1_000_000} ms)")
      }
    }

    override fun close() {
      runCatching { socket.close() }
    }
  }

  private fun connect(identity: Identity, host: String, port: Int): SSLSocket {
    val plain = StreamClient.tcpSocket(host, port)
    try {
      val context = Tls.context(identity, PinnedTrustManager { true })
      val secure = Tls.configure(context.socketFactory.createSocket(plain, host, port, true) as SSLSocket)
      secure.soTimeout = REPLY_TIMEOUT_MS
      secure.startHandshake()
      return secure
    } catch (e: Exception) {
      runCatching { plain.close() }
      throw e
    }
  }

  private companion object {
    const val TAG = "PinPairing"
    /** Karsidan yanit beklerken (J-PAKE turlari TV'de 3072 bitlik islemler icerir). */
    const val REPLY_TIMEOUT_MS = 15_000
  }
}
