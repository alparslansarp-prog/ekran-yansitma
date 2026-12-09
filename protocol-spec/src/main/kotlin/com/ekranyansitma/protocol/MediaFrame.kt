package com.ekranyansitma.protocol

/** Medya cercevesi tipleri (docs/protokol.md bolum 6.1). */
enum class MediaFrameType(val code: Int) {
  /** H.264 SPS + PPS (Annex-B). */
  VIDEO_CONFIG(1),

  /** H.264 erisim birimi (Annex-B). */
  VIDEO_FRAME(2),

  /** AAC AudioSpecificConfig. */
  AUDIO_CONFIG(3),

  /** Ham AAC karesi (ADTS basligi yok). */
  AUDIO_FRAME(4);

  companion object {
    fun fromCode(code: Int): MediaFrameType =
      entries.firstOrNull { it.code == code } ?: throw ProtocolException("Bilinmeyen medya cercevesi tipi: $code")
  }
}

/**
 * Medya kanalindaki tek cerceve.
 *
 * @param ptsUs Gondericinin monotonik saatinde yakalama ani (mikrosaniye).
 * @param keyframe Yalnizca [MediaFrameType.VIDEO_FRAME] icin anlamli.
 */
class MediaFrame(
  val type: MediaFrameType,
  val ptsUs: Long,
  val payload: ByteArray,
  val keyframe: Boolean = false,
) {
  init {
    require(!keyframe || type == MediaFrameType.VIDEO_FRAME) { "Anahtar kare bayragi yalnizca VIDEO_FRAME icin" }
    require(payload.size <= Protocol.MAX_MEDIA_PAYLOAD_BYTES) { "Cerceve verisi cok buyuk: ${payload.size} bayt" }
  }

  // ByteArray icerige gore karsilastirilsin diye equals/hashCode elle yazildi
  override fun equals(other: Any?): Boolean =
    other is MediaFrame &&
      type == other.type &&
      ptsUs == other.ptsUs &&
      keyframe == other.keyframe &&
      payload.contentEquals(other.payload)

  override fun hashCode(): Int {
    var result = type.hashCode()
    result = 31 * result + ptsUs.hashCode()
    result = 31 * result + keyframe.hashCode()
    result = 31 * result + payload.contentHashCode()
    return result
  }

  override fun toString(): String = "MediaFrame(type=$type, ptsUs=$ptsUs, keyframe=$keyframe, payload=${payload.size} bayt)"
}
