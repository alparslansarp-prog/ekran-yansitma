package com.ekranyansitma.sender.stream

/**
 * Medya gonderiminin 5 sn'lik ozeti (teshis icin; `adb logcat -s SendStats`).
 * Sesin nerede bekledigini ayirmak icin: kuyruktan cikarken yas (yakalama -> yazmaya baslama) ve
 * soket yazmasinin bloke kaldigi sure (TCP gonderme tamponu dolu = ag/alici bosaltamiyor).
 * Is parcacigi guvenli DEGIL: yalnizca medya gonderme is parcacigindan cagrilir.
 */
class SendStats {
  private var videoFrames = 0
  private var videoBytes = 0L
  private var keyframes = 0
  private var keyframeBytesMax = 0
  private var audioFrames = 0
  private var audioAgeMaxUs = 0L
  private var audioAgeSumUs = 0L
  private var videoAgeMaxUs = 0L
  private var writeBlockMaxUs = 0L
  private var writeBlockTotalUs = 0L
  private var staleDrops = 0
  private var staleDroppedFrames = 0
  private var audioDropped = 0

  /** @param ageUs yazmaya baslarken karenin yasi; @param writeUs yazma cagrisinin suresi */
  fun onVideo(bytes: Int, keyframe: Boolean, ageUs: Long, writeUs: Long) {
    videoFrames++
    videoBytes += bytes
    if (keyframe) {
      keyframes++
      keyframeBytesMax = maxOf(keyframeBytesMax, bytes)
    }
    videoAgeMaxUs = maxOf(videoAgeMaxUs, ageUs)
    onWrite(writeUs)
  }

  fun onAudio(ageUs: Long, writeUs: Long) {
    audioFrames++
    audioAgeMaxUs = maxOf(audioAgeMaxUs, ageUs)
    audioAgeSumUs += ageUs
    onWrite(writeUs)
  }

  fun onStaleVideoDrop(frames: Int) {
    staleDrops++
    staleDroppedFrames += frames
  }

  fun onAudioDropped() {
    audioDropped++
  }

  private fun onWrite(writeUs: Long) {
    writeBlockMaxUs = maxOf(writeBlockMaxUs, writeUs)
    writeBlockTotalUs += writeUs
  }

  /** Ozet satiri ve sayaclari sifirlar. [intervalUs] gecen sure (bit hizi icin). */
  fun takeReport(intervalUs: Long): String {
    val seconds = intervalUs / 1e6
    val line = "goruntu ${videoFrames} kare ${"%.2f".format(videoBytes * 8 / seconds / 1e6)} Mbit/sn " +
      "anahtar=$keyframes (en buyuk ${keyframeBytesMax / 1024} KB) yas maks=${videoAgeMaxUs / 1000} ms | " +
      "ses $audioFrames yas ort=${if (audioFrames > 0) audioAgeSumUs / audioFrames / 1000 else 0} " +
      "maks=${audioAgeMaxUs / 1000} ms atilan=$audioDropped | " +
      "yazma blok maks=${writeBlockMaxUs / 1000} ms toplam=${writeBlockTotalUs / 1000} ms | " +
      "bayat atma=$staleDrops ($staleDroppedFrames kare)"
    reset()
    return line
  }

  private fun reset() {
    videoFrames = 0; videoBytes = 0; keyframes = 0; keyframeBytesMax = 0
    audioFrames = 0; audioAgeMaxUs = 0; audioAgeSumUs = 0; videoAgeMaxUs = 0
    writeBlockMaxUs = 0; writeBlockTotalUs = 0; staleDrops = 0; staleDroppedFrames = 0; audioDropped = 0
  }
}
