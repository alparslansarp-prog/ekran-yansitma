package com.ekranyansitma.receiver.stream

/**
 * Alici uygulamasi arka plana gecince sunucuyu ve kesif yayinini [delayMs] sonra kapatir; sure dolmadan
 * one donulurse hicbir sey kapanmaz. Kapandiktan sonra one donulunce yeniden acar; gonderici kendiliginden
 * yeniden baglanir (FAZ 4 adim 7, docs/test-sonuclari/2026-12-12-faz4-adim7-yeniden-baglanma.md).
 *
 * Neden: uygulama arka plandayken TLS portu ve mDNS yayini gereksiz yere acik kalmasin; acik bir yansitma
 * da TV'de baska bir uygulamaya gecildiginde sesiyle surmesin.
 *
 * Tek is parcaciginda (ana is parcacigi) kullanilir; [scheduler] da eylemi ayni is parcaciginda calistirir.
 */
class BackgroundShutdown(
  private val delayMs: Long,
  private val scheduler: Scheduler,
  private val start: () -> Unit,
  private val stop: () -> Unit,
  /** Sure dolunca dogruysa kapatilmaz, sure yeniden baslar (ekran koruyucu acikken). */
  private val keepAlive: () -> Boolean = { false },
) {

  fun interface Scheduler {
    /** [action]'i [delayMs] sonra calistirir; donen islev bekleyen eylemi iptal eder. */
    fun schedule(delayMs: Long, action: () -> Unit): () -> Unit
  }

  /** Sunucu ve yayin acik mi. */
  var running = false
    private set
  private var pending: (() -> Unit)? = null

  /** Uygulama on planda (ON_START). */
  fun onForeground() {
    pending?.invoke()
    pending = null
    if (!running) {
      start()
      running = true
    }
  }

  /** Uygulama arka planda (ON_STOP). */
  fun onBackground() {
    if (!running || pending != null) return
    scheduleStop()
  }

  private fun scheduleStop() {
    pending = scheduler.schedule(delayMs) {
      pending = null
      if (!running) return@schedule
      if (keepAlive()) {
        scheduleStop()
      } else {
        stop()
        running = false
      }
    }
  }

  /** Ekran tamamen kapaniyor: bekleyen eylemi iptal et, aciksa kapat. */
  fun dispose() {
    pending?.invoke()
    pending = null
    if (running) {
      stop()
      running = false
    }
  }

  companion object {
    /**
     * Olculerek secildi (12 Aralik 2026): TV yeniden acilinca gonderici ~1,2–1,5 sn'de devam ediyor, yani
     * kapanmanin bedeli donuste 1–2 sn; arka planda ses calmaya devam ettiginden uzun beklemek zararli.
     * 60 sn, ayarlara kisa bir ugrama gibi isleri kapsar.
     */
    const val DELAY_MS = 60_000L
  }
}
