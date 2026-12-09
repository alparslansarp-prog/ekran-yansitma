package com.ekranyansitma.protocol

/**
 * Ping/pong ile iki cihaz saati arasindaki fark ve gidis-donus suresi (docs/protokol.md bolum 7).
 *
 * Zamanlar mikrosaniye:
 * - t0: ping'i gonderen tarafin gonderme ani (kendi saati)
 * - t1: yanitlayanin ping'i alma ani (yanitlayanin saati)
 * - t2: yanitlayanin pong'u gonderme ani (yanitlayanin saati)
 * - t3: ping'i gonderen tarafin pong'u alma ani (kendi saati)
 */
data class ClockSample(
  /** Yanitlayanin saati eksi gonderenin saati. */
  val offsetUs: Long,
  /** Agda gecen toplam sure (yanitlayanin isleme suresi haric). */
  val roundTripUs: Long,
)

object ClockSync {
  fun sample(t0: Long, t1: Long, t2: Long, t3: Long): ClockSample {
    require(t3 >= t0) { "t3 ($t3) t0'dan ($t0) once olamaz" }
    require(t2 >= t1) { "t2 ($t2) t1'den ($t1) once olamaz" }
    val offset = ((t1 - t0) + (t2 - t3)) / 2
    val roundTrip = (t3 - t0) - (t2 - t1)
    return ClockSample(offset, roundTrip)
  }

  fun sample(pong: ControlMessage.Pong, t3: Long): ClockSample = sample(pong.t0, pong.t1, pong.t2, t3)

  /**
   * Birden cok ornekten en guvenilir olani secer: en kisa gidis-donuslu ornek,
   * yolda en az beklemis ve bu yuzden saat farki tahmini en az bozulmus olandir.
   */
  fun best(samples: Collection<ClockSample>): ClockSample? = samples.minByOrNull { it.roundTripUs }
}
