package com.ekranyansitma.sender.stream

import com.ekranyansitma.protocol.MediaFrame
import com.ekranyansitma.protocol.MediaFrameType
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Gonderim kuyrugu: ses her zaman bekleyen goruntunun ONUNE gecer.
 * - Ses serisi: `AUDIO_CONFIG`, `AUDIO_FRAME` (kendi icinde sirali)
 * - Goruntu serisi: `VIDEO_CONFIG`, `VIDEO_FRAME` (sirali; yeni SPS/PPS eski karelerin onune gecmez)
 * Goruntu serisi bosaltilirken bekleyen son `VIDEO_CONFIG` korunur: kaybolursa alici yeni ekran boyutunu
 * (orn. dondurme) hic ogrenmez ve sonraki kareleri eski yapilandirmayla cozmeye calisir.
 * Uretici: kodlayici is parcaciklari ([offer]); tuketici: tek medya gonderme is parcacigi ([poll]).
 */
class PriorityMediaQueue(
  private val videoCapacity: Int = 60,
  private val audioCapacity: Int = 50,
) {
  /** [offer] sonucu. */
  enum class Offer { ACCEPTED, VIDEO_OVERFLOW, AUDIO_OVERFLOW }

  private val lock = ReentrantLock()
  private val notEmpty = lock.newCondition()
  private val audio = ArrayDeque<MediaFrame>()
  private val video = ArrayDeque<MediaFrame>()

  /**
   * Goruntu serisi doluysa (ag yetismiyor) goruntu serisi bosaltilir ve [Offer.VIDEO_OVERFLOW] doner:
   * cagiran anahtar kare istemeli. Ses serisi doluysa en eski ses atilir ([Offer.AUDIO_OVERFLOW]).
   */
  fun offer(frame: MediaFrame): Offer = lock.withLock {
    val result = if (frame.isAudio) {
      if (audio.size >= audioCapacity) {
        audio.removeFirst()
        Offer.AUDIO_OVERFLOW
      } else {
        Offer.ACCEPTED
      }.also { audio.addLast(frame) }
    } else {
      if (video.size >= videoCapacity) {
        dropVideoFrames()
        // Yapilandirma tasmada da kaybolmaz; kare ise anahtar kareyle yeniden istenecek
        if (frame.type == MediaFrameType.VIDEO_CONFIG) {
          video.clear()
          video.addLast(frame)
        }
        Offer.VIDEO_OVERFLOW
      } else {
        video.addLast(frame)
        Offer.ACCEPTED
      }
    }
    notEmpty.signal()
    result
  }

  /** Once ses, yoksa goruntu; [timeoutMs] icinde hicbiri gelmezse `null`. */
  fun poll(timeoutMs: Long): MediaFrame? = lock.withLock {
    var remainingNs = TimeUnit.MILLISECONDS.toNanos(timeoutMs)
    while (audio.isEmpty() && video.isEmpty()) {
      if (remainingNs <= 0) return null
      remainingNs = notEmpty.awaitNanos(remainingNs)
    }
    audio.removeFirstOrNull() ?: video.removeFirst()
  }

  /** Bekleyen goruntuyu atar (bayat kare); ses korunur. Atilan kare sayisi doner. */
  fun clearVideo(): Int = lock.withLock { dropVideoFrames() }

  /** Goruntu karelerini atar, bekleyen son yapilandirmayi birakir. Atilan kare sayisi doner. */
  private fun dropVideoFrames(): Int {
    val config = video.lastOrNull { it.type == MediaFrameType.VIDEO_CONFIG }
    val dropped = video.count { it.type == MediaFrameType.VIDEO_FRAME }
    video.clear()
    config?.let(video::addLast)
    return dropped
  }

  fun clear() = lock.withLock {
    audio.clear()
    video.clear()
  }

  fun videoSize(): Int = lock.withLock { video.size }

  private val MediaFrame.isAudio: Boolean
    get() = type == MediaFrameType.AUDIO_FRAME || type == MediaFrameType.AUDIO_CONFIG
}
