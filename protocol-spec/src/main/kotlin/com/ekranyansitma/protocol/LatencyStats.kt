package com.ekranyansitma.protocol

/**
 * Gecikme olcumlerinin dagilimi (docs/protokol.md bolum 7: medyan ve p95 raporlanir).
 * Degerler mikrosaniye. Is parcacigi guvenlidir.
 */
class LatencyStats {
  private val values = ArrayList<Long>()

  @Synchronized
  fun add(valueUs: Long) {
    values.add(valueUs)
  }

  @Synchronized
  fun reset() = values.clear()

  /** Hic olcum yoksa `null`. */
  @Synchronized
  fun summary(): Summary? {
    if (values.isEmpty()) return null
    val sorted = values.sorted()
    return Summary(
      count = sorted.size,
      minUs = sorted.first(),
      medianUs = percentile(sorted, 50),
      p95Us = percentile(sorted, 95),
      maxUs = sorted.last(),
    )
  }

  data class Summary(
    val count: Int,
    val minUs: Long,
    val medianUs: Long,
    val p95Us: Long,
    val maxUs: Long,
  ) {
    /** Kayit ve arayuz icin milisaniye ozeti, orn. "n=300 medyan=48.3 p95=61.0 min=35.1 maks=90.4 ms". */
    fun format(): String =
      "n=$count medyan=${ms(medianUs)} p95=${ms(p95Us)} min=${ms(minUs)} maks=${ms(maxUs)} ms"
  }

  companion object {
    /** En yakin sira yontemi: sirali listede ceil(p/100 * n). eleman. */
    fun percentile(sorted: List<Long>, p: Int): Long {
      require(sorted.isNotEmpty()) { "liste bos" }
      require(p in 1..100) { "p 1..100 arasinda olmali" }
      val rank = (p * sorted.size + 99) / 100
      return sorted[rank - 1]
    }

    fun ms(us: Long): String = "%.1f".format(java.util.Locale.ROOT, us / 1000.0)
  }
}
