package com.ekranyansitma.protocol.pairing

import java.security.SecureRandom

/**
 * Alicinin (TV) PIN durumu (docs/protokol.md bolum 3.3). PIN yalnizca bellekte tutulur, diske yazilmaz.
 *
 * - PIN ilk istendiginde uretilir ve [lifetimeMs] boyunca gecerlidir; suresi dolunca yenisi uretilir.
 * - Her PIN icin en fazla [maxAttempts] yanlis deneme; sonuncusundan sonra yeni PIN uretilir.
 * - Dogru denemeden sonra PIN silinir: bir sonraki eslesme yeni PIN ile yapilir.
 * - Artan bekleme (v1.0.10, lansman oncesi sart): deneme hakki her bittiginde PIN yolu [BACKOFF_MS] kadar kilitlenir
 *   (30 sn, 1 dk, sonra hep 5 dk). Boylece yenilenen PIN'lerle hizli tahmin yapilamaz. Dogru PIN'de veya
 *   [RESET_AFTER_MS] boyunca yanlis deneme olmazsa sayac sifirlanir. QR yolu bu kilitten etkilenmez.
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

    /** Deneme hakki bitti; yeni PIN uretildi ve PIN yolu [lockMs] boyunca kilitli. */
    data class Renewed(val lockMs: Long) : Failure
  }

  private var pin: String? = null
  private var createdAtMs = 0L
  private var failures = 0
  private var busy = false

  /** Arka arkaya kac kez deneme hakki bitti (bekleme suresini belirler). */
  private var exhausted = 0
  private var lastFailureMs = Long.MIN_VALUE
  private var lockedUntilMs = Long.MIN_VALUE

  /** PIN yolu kilitliyse kilidin bitis ani ([nowMs] saatiyle), degilse `null`. */
  @Synchronized
  fun lockedUntilMs(): Long? = lockedUntilMs.takeIf { nowMs() < it }

  /** Kilidin kalan suresi (ms); kilitli degilse 0. */
  @Synchronized
  fun lockedForMs(): Long = lockedUntilMs()?.let { it - nowMs() } ?: 0L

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

  /** Yanlis deneme: sayaci artirir; hak bittiyse yeni PIN uretir ve PIN yolunu kilitler. */
  @Synchronized
  fun onFailure(): Failure {
    val now = nowMs()
    if (lastFailureMs == Long.MIN_VALUE || now - lastFailureMs >= RESET_AFTER_MS) exhausted = 0
    lastFailureMs = now
    failures++
    if (failures >= maxAttempts) {
      renew()
      val lockMs = BACKOFF_MS[exhausted.coerceAtMost(BACKOFF_MS.lastIndex)]
      exhausted++
      lockedUntilMs = now + lockMs
      return Failure.Renewed(lockMs)
    }
    return Failure.WrongPin(maxAttempts - failures)
  }

  /** Dogru deneme: PIN silinir, bekleme sayaci sifirlanir. */
  @Synchronized
  fun onSuccess() {
    pin = null
    failures = 0
    exhausted = 0
    lockedUntilMs = Long.MIN_VALUE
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

    /** Deneme hakki 1., 2., 3. ve sonraki kez bittiginde PIN yolunun kilitli kalma suresi. */
    val BACKOFF_MS = longArrayOf(30_000L, 60_000L, 5 * 60_000L)

    /** Bu kadar sure yanlis deneme olmazsa bekleme sayaci sifirlanir. */
    const val RESET_AFTER_MS = 60 * 60 * 1000L
  }
}
