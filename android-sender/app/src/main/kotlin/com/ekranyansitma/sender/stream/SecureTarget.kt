package com.ekranyansitma.sender.stream

import android.content.Context
import android.os.Build
import android.util.Log
import com.ekranyansitma.protocol.tls.PinnedTrustManager
import com.ekranyansitma.protocol.tls.Tls
import com.ekranyansitma.sender.security.DeviceIdentity

/**
 * Hedef "IP:port#<parmak izi>": TV kesif listesinden secilir; parmak izi PIN eslesmesinde (TLS'te gorulup
 * J-PAKE onayiyla dogrulanarak) kaydedilir ve oradan gelir.
 * Parmak izi sabitlenir: TLS'te baska sertifika gosteren alici reddedilir.
 */
internal object SecureTarget {
  private const val TAG = "SecureTarget"
  private val FINGERPRINT = Regex("[0-9a-f]{64}")

  /** @param target "192.168.1.20#<64 karakter parmak izi>" (isteğe bağlı ":port") */
  fun createSender(context: Context, target: String, listener: StreamSender.Listener): StreamSender {
    val address = target.substringBefore('#').trim()
    val pin = target.substringAfter('#', "").trim().lowercase()
    require(address.isNotEmpty()) { "Alıcı adresi boş" }
    require(FINGERPRINT.matches(pin)) { "Alıcının parmak izi gerekli: IP#<64 karakter>" }
    val host = address.substringBefore(':')
    val port = address.substringAfter(':', "").toIntOrNull() ?: StreamClient.TLS_PORT
    val identity = DeviceIdentity.getOrCreate()
    Log.i(TAG, "Bu cihazin parmak izi: ${identity.fingerprint}")
    val tls = Tls.context(identity, PinnedTrustManager { it == pin })
    return StreamClient(host, port, Build.MODEL, StreamClient.TlsConnector(tls), listener, WifiNetwork(context))
  }
}
