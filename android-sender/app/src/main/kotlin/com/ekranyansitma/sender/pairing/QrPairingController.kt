package com.ekranyansitma.sender.pairing

import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.ProtocolException
import com.ekranyansitma.protocol.pairing.QrPayload
import java.io.IOException
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * QR eslesmesinin ekran akisi (Android'den bagimsiz, birim testli): okunan metin -> baglaniyor ->
 * eslesti / hata. Ag islemleri [executor]'da yapilir.
 *
 * @param onPaired eslesme basarili: TV'yi kaydeder (arka plan is parcaciginda cagrilir). Hata atarsa
 *   eslesme basarisiz sayilir.
 */
class QrPairingController(
  private val client: Client,
  private val onPaired: (Paired) -> Unit,
  private val executor: Executor = Executors.newSingleThreadExecutor { Thread(it, "QrPairing") },
) {
  fun interface Client {
    /** @throws WrongReceiverException TLS'te QR'daki parmak izi yok; [IOException], [ProtocolException]. */
    @Throws(IOException::class, ProtocolException::class)
    fun pair(payload: QrPayload): Result
  }

  sealed interface Result {
    data object Paired : Result

    data class Rejected(val reason: String?) : Result
  }

  /** Eslesilen TV: kayit ve yansitma hedefi icin gereken her sey QR'dan gelir. */
  data class Paired(val name: String, val id: String, val host: String, val port: Int, val fingerprint: String) {
    /** Yansitma hedefi metni (SecureTarget bicimi). */
    val target: String get() = "$host:$port#$fingerprint"
  }

  sealed interface State {
    data object Idle : State

    data class Connecting(val name: String) : State

    data class Done(val paired: Paired) : State

    data class Failed(val error: Error, val detail: String? = null) : State
  }

  enum class Error {
    /** Bizim QR'imiz degil (baska bir uygulamanin veya bir web sitesinin QR'i). */
    NOT_OURS,

    /** Bizim bicimimiz ama okunamadi: surum farkli veya bozuk. */
    UNREADABLE,

    /** QR'in suresi dolmus veya kullanilmis (TV yeni QR gosteriyor). */
    EXPIRED,

    /** Adresteki cihaz QR'daki TV degil. */
    WRONG_TV,
    NETWORK,
    REJECTED,
    STORE,
  }

  private val _state = MutableStateFlow<State>(State.Idle)
  val state: StateFlow<State> = _state.asStateFlow()

  @Volatile private var generation = 0

  /** Kameradan okunan [text] ile eslesmeyi baslatir. */
  fun start(text: String) {
    val gen = ++generation
    val payload = QrPayload.parse(text)
    if (payload == null) {
      _state.value = State.Failed(if (text.startsWith(QrPayload.PREFIX)) Error.UNREADABLE else Error.NOT_OURS)
      return
    }
    val name = payload.name ?: payload.host
    _state.value = State.Connecting(name)
    executor.execute {
      val next = try {
        when (val result = client.pair(payload)) {
          Result.Paired -> {
            val paired = Paired(name, payload.id, payload.host, payload.port, payload.fingerprint)
            try {
              onPaired(paired)
              State.Done(paired)
            } catch (e: Exception) {
              State.Failed(Error.STORE, e.message)
            }
          }
          is Result.Rejected -> when (result.reason) {
            ControlMessage.PairReason.QR_INVALID -> State.Failed(Error.EXPIRED)
            else -> State.Failed(Error.REJECTED, result.reason)
          }
        }
      } catch (e: WrongReceiverException) {
        State.Failed(Error.WRONG_TV)
      } catch (e: ProtocolException) {
        State.Failed(Error.REJECTED, e.message)
      } catch (e: IOException) {
        State.Failed(Error.NETWORK, e.message)
      }
      if (gen == generation) _state.value = next
    }
  }

  /** Pencere kapandi: suren denemenin sonucu yok sayilir. */
  fun reset() {
    generation++
    _state.value = State.Idle
  }
}
