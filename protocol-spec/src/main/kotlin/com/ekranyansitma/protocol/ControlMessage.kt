package com.ekranyansitma.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Kontrol kanali mesajlari (docs/protokol.md bolum 5.2).
 * JSON'da tip `"t"` alaninda tasinir, ornek: `{"t":"ping","id":1,"t0":123}`.
 */
@Serializable
sealed interface ControlMessage {

  @Serializable
  enum class Role {
    @SerialName("control") CONTROL,
    @SerialName("media") MEDIA,
  }

  @Serializable
  enum class PairMethod {
    @SerialName("qr") QR,
    @SerialName("pin") PIN,
  }

  /** G→A, her baglantinin ilk mesaji. Medya baglantisinda [session] zorunlu. */
  @Serializable
  @SerialName("hello")
  data class Hello(
    val v: Int,
    val role: Role,
    val deviceName: String,
    val session: String? = null,
  ) : ControlMessage

  @Serializable
  @SerialName("hello_ack")
  data class HelloAck(val v: Int, val paired: Boolean) : ControlMessage

  /** G→A. QR yolunda [proof] = HMAC-SHA256(k, gonderici parmak izi). */
  @Serializable
  @SerialName("pair_request")
  data class PairRequest(val method: PairMethod, val proof: String) : ControlMessage

  /**
   * PIN eslesmesinin J-PAKE turu (iki yon). [round] 1 veya 2; [data] PinPairing ciktisi, base64.
   * Ayrinti: docs/protokol.md bolum 3.3.
   */
  @Serializable
  @SerialName("pake")
  data class Pake(val round: Int, val data: String) : ControlMessage

  /** PIN eslesmesinin anahtar onayi (iki yon, once gonderici). [tag] base64, 32 bayt. */
  @Serializable
  @SerialName("pake_confirm")
  data class PakeConfirm(val tag: String) : ControlMessage

  @Serializable
  @SerialName("pair_result")
  data class PairResult(val ok: Boolean, val reason: String? = null) : ControlMessage

  /** G→A, oturum baslat. [bitrate] bit/sn. */
  @Serializable
  @SerialName("start")
  data class Start(
    val width: Int,
    val height: Int,
    val fps: Int,
    val bitrate: Int,
    val audio: Boolean,
  ) : ControlMessage

  @Serializable
  @SerialName("start_ack")
  data class StartAck(val session: String) : ControlMessage

  @Serializable
  @SerialName("stop")
  data class Stop(val reason: String? = null) : ControlMessage

  /** A→G, alici kod cozmeyi kaybetti, anahtar kare istiyor. */
  @Serializable
  @SerialName("keyframe")
  data object KeyframeRequest : ControlMessage

  /** [t0]: gonderenin gonderme ani (µs). */
  @Serializable
  @SerialName("ping")
  data class Ping(val id: Long, val t0: Long) : ControlMessage

  /** [t0] ping'den aynen doner; [t1] alma ani, [t2] yanit gonderme ani (yanitlayanin saatinde, µs). */
  @Serializable
  @SerialName("pong")
  data class Pong(val id: Long, val t0: Long, val t1: Long, val t2: Long) : ControlMessage

  /** Oynatma modu (proje sahibinin 9 Aralik 2026 karari; docs/protokol.md bolum 8, soru 3). */
  @Serializable
  enum class PlaybackMode {
    /** Ses ve goruntu senkron: alici goruntuyu sesin gecikmesine gore bekletir. Varsayilan. */
    @SerialName("film") FILM,

    /** Oyun / sunum: goruntu en dusuk gecikmeyle gosterilir, ses geride kalabilir. */
    @SerialName("low_latency") LOW_LATENCY,
  }

  /** G→A, kontrol baglantisi kurulunca ve kullanici modu degistirince gonderilir. */
  @Serializable
  @SerialName("playback_mode")
  data class SetPlaybackMode(val mode: PlaybackMode) : ControlMessage

  @Serializable
  @SerialName("bitrate")
  data class Bitrate(val bitrate: Int) : ControlMessage

  /** Ardindan baglanti kapanir. */
  @Serializable
  @SerialName("error")
  data class Error(val code: String, val message: String) : ControlMessage
}
