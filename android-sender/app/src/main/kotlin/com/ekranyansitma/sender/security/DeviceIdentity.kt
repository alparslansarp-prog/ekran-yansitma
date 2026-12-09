package com.ekranyansitma.sender.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.ekranyansitma.protocol.tls.Identity
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.Calendar
import java.util.UUID
import javax.security.auth.x500.X500Principal

/**
 * Bu cihazin kalici TLS kimligi (docs/protokol.md bolum 3.1): Android Keystore'da ECDSA P-256 anahtar
 * ve Keystore'un urettigi kendinden imzali sertifika. Ozel anahtar cihazdan cikmaz; TLS imzalari
 * Keystore icinde atilir. Parmak izi = sertifikanin SHA-256 ozeti.
 *
 * Not: gonderici ve alicida ayni dosyanin iki kopyasi var (iki ayri Gradle projesi);
 * degisiklik ikisine birden yapilmali.
 */
object DeviceIdentity {
  private const val ALIAS = "ekranyansitma-device-identity"
  private const val KEYSTORE = "AndroidKeyStore"

  @Synchronized
  fun getOrCreate(): Identity {
    val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
    if (!ks.containsAlias(ALIAS)) generate()
    val key = ks.getKey(ALIAS, null) as PrivateKey
    val cert = ks.getCertificate(ALIAS) as X509Certificate
    return Identity(key, cert)
  }

  private fun generate() {
    val start = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val end = Calendar.getInstance().apply { add(Calendar.YEAR, 30) }
    val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
      .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
      // TLS 1.3 ecdsa_secp256r1_sha256; NONE, TLS kutuphanesi ozeti kendisi alirsa diye
      .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_NONE)
      // Sertifikadaki ad yalnizca bilgi amacli: guven parmak izine dayanir
      .setCertificateSubject(X500Principal("CN=EkranYansitma-Gonderici"))
      .setCertificateSerialNumber(BigInteger(1, UUID.randomUUID().toString().replace("-", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()))
      .setCertificateNotBefore(start.time)
      .setCertificateNotAfter(end.time)
      .build()
    KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, KEYSTORE).apply {
      initialize(spec)
      generateKeyPair()
    }
  }
}
