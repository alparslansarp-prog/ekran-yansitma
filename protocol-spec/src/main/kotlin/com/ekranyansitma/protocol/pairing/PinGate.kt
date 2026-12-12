package com.ekranyansitma.protocol.pairing

import java.security.SecureRandom

/**
 * Alicinin (TV) PIN durumu (docs/protokol.md bolum 3.3). PIN yalnizca bellekte tutulur, diske yazilmaz.
 *
 * - PIN ilk istendiginde uretilir ve [lifetimeMs] boyunca gecerlidir; suresi dolunca yenisi uretilir.
 * - Her PIN icin en fazla [maxAttempts] yanlis deneme; sonuncusundan sonra yeni PIN uretilir.
 * - Dogru denemeden sonra PIN silinir: bir sonraki eslesme yeni PIN ile yapilir.
 *
 * Birden fazla baglanti is parcacigindan cagrilabilir; tum islemler kilitlidir.
 */
class PinGate(
  private val nowMs: () -> Long = System::currentTimeMillis,
  private val random: SecureRandom = SecureRandom(),
  val maxAttempts: Int = MAX_ATTEMPTS,
  private val lifetimeMs: Long = LIFETIME_MS,
) {
  /** Yanlis denemenin sonucu. */
  sealed interface Failure {
    /** Ayni PIN ile [attemptsLeft] deneme daha yapilabilir. */
    data class WrongPin(val attemptsLeft: Int) : Failure

    /** Deneme hakki bitti; ekranda artik yeni bir PIN var. */
    data object Renewed : Failure
  }

  private var pin: String? = null
  private var createdAtMs = 0L
  private var failures = 0
  private var busy = false

  /**
   * Ayni anda tek eslesme denemesi: `false` ise baska bir cihaz su an eslesiyor. Basarili cagri
   * [release] ile kapatilmali. (Ayni anda birden fazla deneme, PIN basina 3 deneme sinirini delemez,
   * ama ekrandaki PIN'in kime ait oldugunu belirsizlestirir.)
   */
  @Synchronized
  fun tryAcquire(): Boolean {
    if (busy) return false
    busy = true
    return true
  }

  @Synchronized
  fun release() {
    busy = false
  }

  /** Gecerli PIN (gerekirse yenisini uretir). Ekranda gosterilir ve eslesme denemesinde kullanilir. */
  @Synchronized
  fun currentPin(): String {
    val existing = pin
    if (existing != null && nowMs() - createdAtMs < lifetimeMs) return existing
    return renew()
  }

  /** Gecerli PIN ile kalan deneme hakki (PIN yoksa veya suresi dolduysa tam hak). */
  @Synchronized
  fun attemptsLeft(): Int = if (pin != null && nowMs() - createdAtMs < lifetimeMs) maxAttempts - failures else maxAttempts

  /** Yanlis deneme: sayaci artirir; hak bittiyse yeni PIN uretir. */
  @Synchronized
  fun onFailure(): Failure {
    failures++
    if (failures >= maxAttempts) {
      renew()
      return Failure.Renewed
    }
    return Failure.WrongPin(maxAttempts - failures)
  }

  /** Dogru deneme: PIN silinir. */
  @Synchronized
  fun onSuccess() {
    pin = null
    failures = 0
  }

  private fun renew(): String {
    val fresh = PinPairing.generatePin(random)
    pin = fresh
    createdAtMs = nowMs()
    failures = 0
    return fresh
  }

  companion object {
    const val MAX_ATTEMPTS = 3
    const val LIFETIME_MS = 5 * 60 * 1000L
  }
}
