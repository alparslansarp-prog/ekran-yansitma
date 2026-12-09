package com.ekranyansitma.protocol

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer

/**
 * Kontrol mesajlarini yazar ve okur (docs/protokol.md bolum 5.1).
 *
 * Bicim: [uzunluk: u32, big-endian][JSON govdesi: UTF-8]
 */
object ControlCodec {
  private val json = Json {
    classDiscriminator = "t"
    // Ileriki surumlerde eklenen alanlar eski istemcileri bozmasin
    ignoreUnknownKeys = true
    explicitNulls = false
  }

  fun encode(message: ControlMessage): ByteArray =
    json.encodeToString(ControlMessage.serializer(), message).encodeToByteArray()

  fun decode(body: ByteArray): ControlMessage =
    try {
      json.decodeFromString(ControlMessage.serializer(), body.decodeToString(throwOnInvalidSequence = true))
    } catch (e: SerializationException) {
      throw ProtocolException("Gecersiz kontrol mesaji: ${e.message}", e)
    } catch (e: IllegalArgumentException) {
      throw ProtocolException("Gecersiz kontrol mesaji: ${e.message}", e)
    } catch (e: CharacterCodingException) {
      throw ProtocolException("Kontrol mesaji gecerli UTF-8 degil", e)
    }

  fun write(message: ControlMessage, out: OutputStream) {
    val body = encode(message)
    require(body.size <= Protocol.MAX_CONTROL_BYTES) { "Kontrol mesaji cok buyuk: ${body.size} bayt" }
    out.write(ByteBuffer.allocate(4).putInt(body.size).array())
    out.write(body)
    out.flush()
  }

  /**
   * Bir sonraki mesaji okur.
   *
   * @return Karsi taraf baglantiyi mesaj sinirinda duzgunce kapattiysa `null`.
   * @throws ProtocolException Veri bozuk, sinir disi veya mesaj ortasinda kesildiyse.
   */
  fun read(input: InputStream): ControlMessage? {
    val data = DataInputStream(input)
    val first = data.read()
    if (first == -1) return null
    try {
      val rest = ByteArray(3)
      data.readFully(rest)
      val length = (first.toLong() shl 24) or
        ((rest[0].toLong() and 0xFF) shl 16) or
        ((rest[1].toLong() and 0xFF) shl 8) or
        (rest[2].toLong() and 0xFF)
      if (length > Protocol.MAX_CONTROL_BYTES) {
        throw ProtocolException("Kontrol mesaji sinirin uzerinde: $length bayt")
      }
      val body = ByteArray(length.toInt())
      data.readFully(body)
      return decode(body)
    } catch (e: EOFException) {
      throw ProtocolException("Baglanti mesaj ortasinda kesildi", e)
    }
  }
}
