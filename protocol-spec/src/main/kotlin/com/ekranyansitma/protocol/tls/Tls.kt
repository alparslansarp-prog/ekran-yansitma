package com.ekranyansitma.protocol.tls

import java.net.Socket
import java.security.MessageDigest
import java.security.Principal
import java.security.PrivateKey
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager

/**
 * TLS 1.3 + kendinden imzali sertifika + parmak izi dogrulamasi (docs/protokol.md bolum 3 ve 8, soru 2).
 *
 * Guven bir sertifika otoritesine (CA) degil, eslesmede kaydedilen parmak izine dayanir:
 * karsi tarafin sertifikasi kabul edilen parmak izlerinden biri degilse el sikisma basarisiz olur.
 * Bu yuzden sertifika zinciri, gecerlilik tarihi ve ana makine adi bilerek kontrol EDILMEZ:
 * sabitlenen parmak izi zaten tam olarak o sertifikayi tanimlar.
 */
object Tls {
  const val PROTOCOL = "TLSv1.3"

  /** Sertifikanin parmak izi: DER kodlamasinin SHA-256 ozeti, kucuk harf onaltilik (64 karakter). */
  fun fingerprint(cert: X509Certificate): String =
    MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString("") { "%02x".format(it) }

  /** Ekranda gosterilecek kisa bicim, orn. "3f2a 9c01 77de 4b10" (ilk 64 bit). Guven icin kullanilmaz. */
  fun shortFingerprint(fingerprint: String): String = fingerprint.take(16).chunked(4).joinToString(" ")

  /**
   * [identity]: bu cihazin anahtari ve sertifikasi. [trust]: karsi tarafi parmak iziyle dogrular.
   * Android'de anahtar Android Keystore'dadir; ozel anahtar disari cikmadan imzada kullanilir.
   */
  fun context(identity: Identity, trust: PinnedTrustManager): SSLContext =
    SSLContext.getInstance("TLS").apply {
      init(arrayOf(SingleKeyManager(identity)), arrayOf(trust), null)
    }

  /** Alici tarafi: yalnizca TLS 1.3 ve istemci sertifikasi zorunlu (karsilikli kimlik dogrulama). */
  fun configure(server: SSLServerSocket): SSLServerSocket = server.apply {
    enabledProtocols = arrayOf(PROTOCOL)
    needClientAuth = true
  }

  /** Gonderici tarafi: yalnizca TLS 1.3. */
  fun configure(client: SSLSocket): SSLSocket = client.apply {
    enabledProtocols = arrayOf(PROTOCOL)
  }

  /** El sikismadan sonra karsi tarafin parmak izi. */
  fun peerFingerprint(socket: SSLSocket): String =
    fingerprint(socket.session.peerCertificates.first() as X509Certificate)
}

/** Bu cihazin TLS kimligi. */
class Identity(val privateKey: PrivateKey, val certificate: X509Certificate) {
  val fingerprint: String = Tls.fingerprint(certificate)
}

/**
 * Karsi tarafin sertifikasini yalnizca parmak iziyle dogrular.
 * [isTrusted] kabul edilen parmak izleri icin `true` donmeli (eslesmis cihazlar listesi veya QR'daki deger).
 */
class PinnedTrustManager(private val isTrusted: (fingerprint: String) -> Boolean) : X509TrustManager {
  override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = check(chain)

  override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = check(chain)

  override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()

  private fun check(chain: Array<out X509Certificate>?) {
    val leaf = chain?.firstOrNull() ?: throw CertificateException("Karsi taraf sertifika gondermedi")
    val fp = Tls.fingerprint(leaf)
    if (!isTrusted(fp)) throw CertificateException("Taninmayan cihaz, parmak izi: ${Tls.shortFingerprint(fp)}")
  }
}

/** Her zaman ayni kimligi sunar; anahtar deposunda takma ad secimiyle ugrasmaz. */
private class SingleKeyManager(private val identity: Identity) : X509ExtendedKeyManager() {
  private val chain = arrayOf(identity.certificate)

  override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?) = ALIAS

  override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?) = ALIAS

  override fun chooseEngineClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, engine: SSLEngine?) = ALIAS

  override fun chooseEngineServerAlias(keyType: String?, issuers: Array<out Principal>?, engine: SSLEngine?) = ALIAS

  override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?) = arrayOf(ALIAS)

  override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?) = arrayOf(ALIAS)

  override fun getCertificateChain(alias: String?): Array<X509Certificate>? = if (alias == ALIAS) chain else null

  override fun getPrivateKey(alias: String?): PrivateKey? = if (alias == ALIAS) identity.privateKey else null

  private companion object {
    const val ALIAS = "id"
  }
}
