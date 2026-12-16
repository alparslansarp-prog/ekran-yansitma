package com.ekranyansitma.sender.pairing

import android.util.Log
import com.ekranyansitma.protocol.ControlCodec
import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.Protocol
import com.ekranyansitma.protocol.ProtocolException
import com.ekranyansitma.protocol.pairing.QrExchange
import com.ekranyansitma.protocol.pairing.QrPayload
import com.ekranyansitma.protocol.tls.Identity
import com.ekranyansitma.protocol.tls.PinnedTrustManager
import com.ekranyansitma.protocol.tls.Tls
import com.ekranyansitma.sender.stream.StreamClient
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLSocket

/**
 * QR eslesmesinin ag tarafi (docs/protokol.md bolum 3.2).
 *
 * TLS'te YALNIZCA QR'daki parmak izine sahip sertifika kabul edilir: QR TV ekranindan okundugu icin
 * dogru TV'ye baglandigimiz buradan anlasilir ve tek kullanimlik anahtardan turetilen kanit yalnizca
 * ona gider. TV de kaniti dogrulayinca bu telefonu kaydeder.
 */
class QrPairingClient(
  private val identityProvider: () -> Identity,
  private val deviceName: String,
) : QrPairingController.Client {

  /** Arka plan is parcaciginda cagrilir (Keystore erisimi, ag). */
  override fun pair(payload: QrPayload): QrPairingController.Result {
    val identity = identityProvider()
    val mismatch = AtomicBoolean(false)
    val plain = StreamClient.tcpSocket(payload.host, payload.port)
    val socket = try {
      val trust = PinnedTrustManager { fp -> (fp == payload.fingerprint).also { if (!it) mismatch.set(true) } }
      val context = Tls.context(identity, trust)
      Tls.configure(context.socketFactory.createSocket(plain, payload.host, payload.port, true) as SSLSocket).apply {
        soTimeout = REPLY_TIMEOUT_MS
        startHandshake()
      }
    } catch (e: IOException) {
      runCatching { plain.close() }
      if (mismatch.get()) throw WrongReceiverException()
      throw e
    }
    socket.use {
      val input = BufferedInputStream(it.getInputStream())
      val out = BufferedOutputStream(it.getOutputStream())
      // Eslesmek icin geldigimizi soyleriz (v1.0.9): TV bu telefonu taniyor olsa bile QR'i denetler ve tuketir
      ControlCodec.write(ControlMessage.Hello(Protocol.VERSION, ControlMessage.Role.CONTROL, deviceName, pairing = true), out)
      when (val reply = ControlCodec.read(input)) {
        is ControlMessage.HelloAck -> {
          if (reply.v != Protocol.VERSION) throw ProtocolException("Alıcı farklı bir protokol sürümü kullanıyor (${reply.v})")
          // Eslesme baglantisinda TV oturum acmaz (v1.0.8); acarsa QR denetlenmeden "eslesti" denmez
          if (reply.paired) throw ProtocolException("Alıcı eşleşme bağlantısında oturum açtı")
        }
        is ControlMessage.Error -> throw ProtocolException("Alıcı hatası: ${reply.message}")
        null -> throw IOException("Alıcı bağlantıyı kapattı")
        else -> throw ProtocolException("hello_ack beklenirken: $reply")
      }
      val started = System.nanoTime()
      val outcome = QrExchange.runSender(input, out, payload, identity.fingerprint)
      Log.i(TAG, "QR eslesmesi sonucu: $outcome (${(System.nanoTime() - started) / 1_000_000} ms), alici ${Tls.shortFingerprint(payload.fingerprint)}")
      return when (outcome) {
        QrExchange.SenderOutcome.Paired -> QrPairingController.Result.Paired
        is QrExchange.SenderOutcome.Rejected -> QrPairingController.Result.Rejected(outcome.reason)
      }
    }
  }

  private companion object {
    const val TAG = "QrPairing"
    const val REPLY_TIMEOUT_MS = 10_000
  }
}

/** TLS'teki sertifika QR'daki parmak iziyle uyusmadi: adreste baska bir cihaz var (veya araya giren biri). */
class WrongReceiverException : IOException("Alıcının sertifikası QR'daki parmak iziyle uyuşmuyor")
