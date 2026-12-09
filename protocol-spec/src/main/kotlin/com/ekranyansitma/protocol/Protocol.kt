package com.ekranyansitma.protocol

/** Protokol surumu ve sinirlari (docs/protokol.md bolum 1, 5.1, 6.1). */
object Protocol {
  const val VERSION = 1

  /** mDNS servis tipi (bolum 2). */
  const val SERVICE_TYPE = "_ekranyansit._tcp"

  /** Kontrol mesaji govdesi en fazla 64 KiB. */
  const val MAX_CONTROL_BYTES = 64 * 1024

  /** Tek medya cercevesinin verisi en fazla 8 MiB. */
  const val MAX_MEDIA_PAYLOAD_BYTES = 8 * 1024 * 1024

  /** Medya cercevesi basligi: tip(1) + bayrak(1) + ayrilmis(2) + pts(8) + uzunluk(4). */
  const val MEDIA_HEADER_BYTES = 16
}

/** Karsi taraf protokole uymayan veri gonderdi; baglanti kapatilmali. */
class ProtocolException(message: String, cause: Throwable? = null) : Exception(message, cause)
