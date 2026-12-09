package com.ekranyansitma.protocol

import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer

/**
 * Medya cercevelerini yazar ve okur (docs/protokol.md bolum 6.1).
 *
 * Bicim (big-endian): [tip: u8][bayraklar: u8][ayrilmis: u16][pts: i64][uzunluk: u32][veri]
 */
object MediaFrameCodec {
  private const val FLAG_KEYFRAME = 0x01

  fun write(frame: MediaFrame, out: OutputStream) {
    // Baslik tek seferde yazilir: soket uzerinde alan basina ayri kucuk paket gitmesin
    val header = ByteBuffer.allocate(Protocol.MEDIA_HEADER_BYTES) // varsayilan big-endian
      .put(frame.type.code.toByte())
      .put((if (frame.keyframe) FLAG_KEYFRAME else 0).toByte())
      .putShort(0) // ayrilmis
      .putLong(frame.ptsUs)
      .putInt(frame.payload.size)
    out.write(header.array())
    out.write(frame.payload)
    out.flush()
  }

  /**
   * Bir sonraki cerceveyi okur.
   *
   * @return Karsi taraf baglantiyi cerceve sinirinda duzgunce kapattiysa `null`.
   * @throws ProtocolException Veri bozuk, sinir disi veya cerceve ortasinda kesildiyse.
   */
  fun read(input: InputStream): MediaFrame? {
    val data = DataInputStream(input)
    val typeCode = data.read()
    if (typeCode == -1) return null

    try {
      val flags = data.readUnsignedByte()
      data.readUnsignedShort() // ayrilmis: yok sayilir
      val ptsUs = data.readLong()
      // u32: Int'e sigmayan degerler negatif gorunur, Long'a cevirip kontrol et
      val length = data.readInt().toLong() and 0xFFFF_FFFFL
      if (length > Protocol.MAX_MEDIA_PAYLOAD_BYTES) {
        throw ProtocolException("Cerceve verisi sinirin uzerinde: $length bayt")
      }
      val type = MediaFrameType.fromCode(typeCode)
      val payload = ByteArray(length.toInt())
      data.readFully(payload)
      val keyframe = flags and FLAG_KEYFRAME != 0
      return try {
        MediaFrame(type, ptsUs, payload, keyframe)
      } catch (e: IllegalArgumentException) {
        throw ProtocolException("Gecersiz cerceve: ${e.message}", e)
      }
    } catch (e: EOFException) {
      throw ProtocolException("Baglanti cerceve ortasinda kesildi", e)
    }
  }
}
