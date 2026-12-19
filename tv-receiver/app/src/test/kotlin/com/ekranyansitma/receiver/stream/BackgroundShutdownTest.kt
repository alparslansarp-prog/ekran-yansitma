package com.ekranyansitma.receiver.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundShutdownTest {

  /** Elle ilerletilen sahte zamanlayici. */
  private class FakeScheduler : BackgroundShutdown.Scheduler {
    var now = 0L
    private val tasks = mutableListOf<Pair<Long, () -> Unit>>()

    override fun schedule(delayMs: Long, action: () -> Unit): () -> Unit {
      val task = (now + delayMs) to action
      tasks += task
      return { tasks.remove(task) }
    }

    fun advance(ms: Long) {
      now += ms
      tasks.filter { it.first <= now }.forEach { tasks.remove(it); it.second() }
    }

    val pendingCount get() = tasks.size
  }

  private val scheduler = FakeScheduler()
  private var starts = 0
  private var stops = 0
  private val shutdown = BackgroundShutdown(60_000, scheduler, { starts++ }, { stops++ })

  @Test
  fun `on plana gelince bir kez acilir`() {
    shutdown.onForeground()
    shutdown.onForeground()
    assertEquals(1, starts)
    assertTrue(shutdown.running)
  }

  @Test
  fun `sure dolmadan one donulurse kapanmaz`() {
    shutdown.onForeground()
    shutdown.onBackground()
    scheduler.advance(59_999)
    shutdown.onForeground()
    scheduler.advance(10_000)
    assertEquals(0, stops)
    assertEquals(1, starts)
    assertEquals(0, scheduler.pendingCount)
  }

  @Test
  fun `arka planda sure dolunca kapanir, one donunce yeniden acilir`() {
    shutdown.onForeground()
    shutdown.onBackground()
    scheduler.advance(60_000)
    assertEquals(1, stops)
    assertFalse(shutdown.running)
    shutdown.onForeground()
    assertEquals(2, starts)
    assertTrue(shutdown.running)
  }

  @Test
  fun `art arda arka plan bildirimi tek zamanlayici kurar`() {
    shutdown.onForeground()
    shutdown.onBackground()
    shutdown.onBackground()
    assertEquals(1, scheduler.pendingCount)
    scheduler.advance(60_000)
    assertEquals(1, stops)
  }

  @Test
  fun `ekran koruyucu acikken kapanmaz, koruyucu yokken kapanir`() {
    var screensaver = true
    var kept = 0
    val s = BackgroundShutdown(60_000, scheduler, {}, { kept++ }, { screensaver })
    s.onForeground()
    s.onBackground()
    scheduler.advance(60_000)
    scheduler.advance(60_000)
    assertEquals(0, kept)
    assertEquals(1, scheduler.pendingCount)
    screensaver = false
    scheduler.advance(60_000)
    assertEquals(1, kept)
  }

  @Test
  fun `ekran kapaninca bekleyen iptal edilir ve kapatilir`() {
    shutdown.onForeground()
    shutdown.onBackground()
    shutdown.dispose()
    assertEquals(1, stops)
    assertEquals(0, scheduler.pendingCount)
    shutdown.dispose()
    assertEquals(1, stops)
  }
}
