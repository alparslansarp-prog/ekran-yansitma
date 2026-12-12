package com.ekranyansitma.receiver.stream

import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Kod cozucuye giren ses parcalarinin gercek yakalama zamanlarini (pts) sirayla tutar.
 *
 * Android'in Opus kod cozucusu (c2.android.opus.decoder) cikis pts'sini girdiden almaz; ilk
 * girdinin pts'si + cozulen ornek sayisi olarak uretir (12 Aralik 2026 olcumu). Gonderici ag
 * sikisinca parca attiginda bu sayac her parca icin 20 ms geride kalir: alici sesi gec kalmis
 * sanar, hedef gecikme oturum boyunca buyur. Her girdiye bir cikti dustugu icin gercek pts
 * siradan geri alinir.
 *
 * [add] ag is parcacigindan, [take] ses cikti is parcacigindan cagrilir.
 */
internal class InputPtsQueue {
  private val pending = ConcurrentLinkedQueue<Long>()

  /** Son [take]'te kod cozucunun bildirdigi pts'nin gercekten sapmasi (µs); teshis icin. */
  @Volatile var codecDriftUs = 0L
    private set

  /** Parca kod cozucuye verilmeden ONCE cagrilir; aksi halde cikti siraya yazilmadan gelebilir. */
  fun add(ptsUs: Long) {
    pending.add(ptsUs)
  }

  /** Siradaki ciktinin gercek pts'si; kayit yoksa kod cozucunun bildirdigi [codecPtsUs]. */
  fun take(codecPtsUs: Long): Long {
    val real = pending.poll() ?: return codecPtsUs
    codecDriftUs = codecPtsUs - real
    return real
  }

  fun clear() {
    pending.clear()
    codecDriftUs = 0
  }
}
