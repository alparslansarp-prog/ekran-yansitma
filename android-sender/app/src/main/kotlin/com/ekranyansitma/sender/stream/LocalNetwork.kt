package com.ekranyansitma.sender.stream

import java.io.IOException
import java.net.Socket

/**
 * Gondericinin aliciya hangi agdan baglanacagi. TV ayni yerel agda olmak zorunda oldugundan baglanti
 * mobil veriye kaymamali; yerel ag geri geldiginde de beklemeden yeniden denenmeli (FAZ 4 adim 7).
 */
interface LocalNetwork {
  /** Soketi `connect`'ten once yerel aga baglar; yerel ag yoksa [IOException]. */
  @Throws(IOException::class)
  fun bind(socket: Socket)

  /** En fazla [timeoutMs] bekler; yerel ag (yeniden) kullanilabilir olursa hemen doner. */
  @Throws(InterruptedException::class)
  fun awaitChange(timeoutMs: Long)

  fun close()

  /** Sistemin varsayilan agini kullanir ve sabit bekler (birim testleri, debug). */
  object Default : LocalNetwork {
    override fun bind(socket: Socket) = Unit

    override fun awaitChange(timeoutMs: Long) = Thread.sleep(timeoutMs)

    override fun close() = Unit
  }
}
