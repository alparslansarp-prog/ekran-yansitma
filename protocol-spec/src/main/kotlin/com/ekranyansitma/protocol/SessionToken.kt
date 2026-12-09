package com.ekranyansitma.protocol

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Oturum belirteci (docs/protokol.md bolum 4, 5.2): alici `start_ack` ile verir, gonderici medya
 * baglantisinin `hello`'sunda geri yollar. Boylece medya baglantisi, ayni gondericinin acik kontrol
 * oturumuna baglanir.
 *
 * Belirtec tek basina kimlik dogrulamasi DEGILDIR: alici ayrica medya baglantisinin TLS parmak izinin
 * kontrol baglantisindakiyle ayni oldugunu denetler.
 */
object SessionToken {
  /** 128 bit rastgele; base64url, dolgusuz (22 karakter). */
  const val BYTES = 16

  private val random = SecureRandom()

  fun generate(): String {
    val bytes = ByteArray(BYTES).also { random.nextBytes(it) }
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
  }

  /** Sabit zamanli karsilastirma (zamanlama yoluyla tahmin edilmesin). `null` hicbir seyle eslesmez. */
  fun matches(expected: String?, actual: String?): Boolean {
    if (expected == null || actual == null) return false
    return MessageDigest.isEqual(expected.toByteArray(Charsets.UTF_8), actual.toByteArray(Charsets.UTF_8))
  }
}
