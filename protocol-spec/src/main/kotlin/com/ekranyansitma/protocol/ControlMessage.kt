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
    /**
     * Yalnizca kontrol baglantisinda: kullanici yansitmayi kendisi baslatti ("Yakalamayi baslat" veya
     * "Yeniden baglan"). Alicida baska bir cihaz yansitiyorsa onu devralir. Otomatik yeniden denemede
     * `false`: baska cihaz yansitiyorsa alici `replaced` ile reddeder (bolum 4, v1.0.7).
     */
    val takeover: Boolean = false,
    /**
     * Yalnizca kontrol baglantisinda: gonderici yansitmak icin degil ESLESMEK icin geldi (v1.0.8). Alici bu
     * cihazi tanisa bile `hello_ack(paired=false)` doner ve `pair_request` bekler. Telefonda TV unutulmus
     * (kayit silinmis) ama TV'de duruyorsa yeniden PIN eslesmesi ancak boyle yapilabilir.
     */
    val pairing: Boolean = false,
  ) : ControlMessage

  @Serializable
  @SerialName("hello_ack")
  data class HelloAck(
    val v: Int,
    val paired: Boolean,
    /** TV su an ekran koruyucuda (v1.1.0): goruntu ve PIN, kumandada bir tusa basilinca gorunur. */
    val screensaver: Boolean = false,
  ) : ControlMessage

  /** A→G, oturum surerken TV ekran koruyucuya girdi veya cikti (v1.1.0). */
  @Serializable
  @SerialName("screensaver")
  data class Screensaver(val active: Boolean) : ControlMessage

  /**
   * G→A, `hello_ack(paired=false)` sonrasi. QR yolunda [proof] = HMAC-SHA256(k, gonderici parmak izi).
   * PIN yolunda [proof] yoktur: alici PIN'i ekranda gosterir, ardindan `pake` turlari gelir (bolum 3.3).
   */
  @Serializable
  @SerialName("pair_request")
  data class PairRequest(val method: PairMethod, val proof: String? = null) : ControlMessage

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

  /**
   * A→G, eslesme denemesinin sonucu; ardindan alici baglantiyi kapatir. [reason] basarisizlikta
   * `wrong_pin`, `pin_renewed`, `locked`, `busy`, `invalid` veya `qr_invalid` ([PairReason]); [attemptsLeft] yalnizca
   * `wrong_pin`'de. [retryAfterSec] (v1.0.10) `pin_renewed` ve `locked`'da: PIN yolu bu kadar saniye kilitli.
   */
  @Serializable
  @SerialName("pair_result")
  data class PairResult(
    val ok: Boolean,
    val reason: String? = null,
    val attemptsLeft: Int? = null,
    val retryAfterSec: Int? = null,
  ) : ControlMessage

  /** [PairResult.reason] degerleri. */
  object PairReason {
    /** PIN yanlis; ayni PIN ile `attemptsLeft` deneme kaldi. */
    const val WRONG_PIN = "wrong_pin"

    /** Deneme hakki bitti; alici yeni PIN uretti. v1.0.10'dan beri PIN yolu `retryAfterSec` kadar kilitli. */
    const val PIN_RENEWED = "pin_renewed"

    /** Cok fazla yanlis deneme: PIN yolu `retryAfterSec` saniye daha kilitli; PIN gosterilmez (v1.0.10). */
    const val LOCKED = "locked"

    /** Baska bir cihaz su an eslesiyor. */
    const val BUSY = "busy"

    /** Mesaj bozuk, sira yanlis veya desteklenmeyen yontem. */
    const val INVALID = "invalid"

    /** QR kaniti tutmadi: QR'in suresi dolmus, kullanilmis veya baska bir QR (v1.0.4). */
    const val QR_INVALID = "qr_invalid"
  }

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

  /**
   * A→G: yansitmayi [by] adli cihaz devraldi (veya otomatik yeniden denemede: alici [by] ile mesgul).
   * Gonderici kendiliginden yeniden baglanmaz; yalnizca kullanici yeniden baslatabilir (bolum 4, v1.0.7).
   */
  @Serializable
  @SerialName("replaced")
  data class Replaced(val by: String) : ControlMessage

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
