package com.ekranyansitma.sender.pairing

import com.ekranyansitma.protocol.ControlMessage
import com.ekranyansitma.protocol.ProtocolException
import com.ekranyansitma.protocol.pairing.PairingException
import com.ekranyansitma.protocol.pairing.PinExchange
import com.ekranyansitma.sender.discovery.FoundReceiver
import java.io.Closeable
import java.io.IOException
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * PIN eslesmesinin ekran akisi (Android'den bagimsiz, birim testli):
 * baglaniyor -> PIN gir -> kontrol ediliyor -> eslesti / hata.
 *
 * Her deneme ayri baglantidir (alici sonuctan sonra kapatir). PIN yanlissa veya alici yeni PIN urettiyse
 * otomatik yeniden baglanilir ve kullanicidan PIN tekrar istenir. Ag islemleri [executor]'da yapilir.
 *
 * @param onPaired eslesme basarili: TV'yi kaydeder (arka plan is parcaciginda cagrilir). Hata atarsa
 *   eslesme basarisiz sayilir.
 */
class PinPairingController(
  private val opener: Opener,
  private val onPaired: (receiver: FoundReceiver, fingerprint: String) -> Unit,
  private val executor: Executor = Executors.newSingleThreadExecutor { Thread(it, "PinPairing") },
  private val closer: (Closeable) -> Unit = { c -> Thread({ runCatching { c.close() } }, "PinPairing-close").start() },
) {

  /** Eslesme baglantisini acar ve TV'den PIN ister. */
  fun interface Opener {
    @Throws(IOException::class, ProtocolException::class)
    fun open(host: String, port: Int): Opened

    /** TV su an ekran koruyucuda mi; PIN penceresi acikken uyariyi kaldirmak icin sorulur. */
    @Throws(IOException::class, ProtocolException::class)
    fun screensaverActive(host: String, port: Int): Boolean = false
  }

  sealed interface Opened {
    /** TV PIN'i gosteriyor; [session] PIN girilince kullanilir. */
    class WaitingForPin(val session: PinSession, val screensaver: Boolean = false) : Opened

    /** TV bu cihazi zaten eslesmis sayiyor ama telefonda kaydi yok. */
    data object AlreadyPaired : Opened
  }

  /** Tek deneme icin acik baglanti. */
  interface PinSession : Closeable {
    val receiverFingerprint: String

    @Throws(IOException::class, ProtocolException::class, PairingException::class)
    fun submit(pin: String): PinExchange.SenderOutcome
  }

  sealed interface State {
    data object Idle : State

    data class Connecting(val name: String) : State

    /** [screensaver]: TV ekran koruyucuda, PIN henuz gorunmuyor (v1.1.0). */
    data class EnterPin(val name: String, val notice: Notice? = null, val screensaver: Boolean = false) : State

    data class Checking(val name: String) : State

    data class Paired(val name: String) : State

    /** [retryAfterSec]: yalniz [Error.LOCKED_AFTER_WRONG] ve [Error.LOCKED]'da, TV'nin PIN yolunu kilitli tuttugu sure. */
    data class Failed(val name: String, val error: Error, val detail: String? = null, val retryAfterSec: Int? = null) : State
  }

  /** PIN penceresinde gosterilen onceki denemenin sonucu. */
  sealed interface Notice {
    data class WrongPin(val attemptsLeft: Int) : Notice

    /** 3 yanlis: TV yeni PIN gosteriyor. */
    data object Renewed : Notice

    /** PIN girisi cok uzun surdu, TV baglantiyi kapatti; yeni baglanti acildi. */
    data object TimedOut : Notice
  }

  /**
   * [LOCKED_AFTER_WRONG]: bu denemeyle 3 yanlis oldu, TV PIN yolunu kilitledi (v1.0.10). [LOCKED]: PIN yolu
   * zaten kilitliydi (once cok fazla yanlis deneme yapilmis).
   */
  enum class Error { NETWORK, BUSY, ALREADY_PAIRED, NOT_VERIFIED, INVALID, STORE, LOCKED_AFTER_WRONG, LOCKED }

  private val _state = MutableStateFlow<State>(State.Idle)
  val state: StateFlow<State> = _state.asStateFlow()

  // Yalnizca arayuz is parcacigindan degisir; arka plan isleri kendi kopyalarini tasir
  @Volatile private var generation = 0
  @Volatile private var session: PinSession? = null

  /** Kayitli olmayan TV secildi: eslesmeyi baslat. */
  fun start(receiver: FoundReceiver) {
    cancel()
    val g = generation
    _state.value = State.Connecting(receiver.info.name)
    executor.execute { connect(g, receiver, notice = null) }
  }

  /** Kullanici PIN'i girdi. */
  fun submit(receiver: FoundReceiver, pin: String) {
    val s = session ?: return
    session = null
    val g = generation
    _state.value = State.Checking(receiver.info.name)
    executor.execute { check(g, receiver, s, pin) }
  }

  /** Iptal veya pencere kapatildi; acik baglanti kapatilir (TV PIN'i gizler). */
  fun cancel() {
    generation++
    session?.let(closer)
    session = null
    _state.value = State.Idle
  }

  /** TV ekran koruyucudan ciktiysa PIN penceresindeki uyariyi kaldirir. */
  fun refreshScreensaver(receiver: FoundReceiver) {
    val g = generation
    executor.execute {
      val current = _state.value as? State.EnterPin ?: return@execute
      if (g != generation || !current.screensaver) return@execute
      val active = try {
        opener.screensaverActive(receiver.host, receiver.port)
      } catch (e: IOException) {
        return@execute
      } catch (e: ProtocolException) {
        return@execute
      }
      if (g == generation && _state.value == current && !active) _state.value = current.copy(screensaver = false)
    }
  }

  private fun connect(g: Int, receiver: FoundReceiver, notice: Notice?) {
    val name = receiver.info.name
    val opened = try {
      opener.open(receiver.host, receiver.port)
    } catch (e: IOException) {
      fail(g, name, Error.NETWORK, e.message)
      return
    } catch (e: ProtocolException) {
      fail(g, name, Error.INVALID, e.message)
      return
    }
    when (opened) {
      is Opened.WaitingForPin -> {
        if (g != generation) {
          closer(opened.session)
          return
        }
        session = opened.session
        _state.value = State.EnterPin(name, notice, opened.screensaver)
      }
      Opened.AlreadyPaired -> fail(g, name, Error.ALREADY_PAIRED)
    }
  }

  private fun check(g: Int, receiver: FoundReceiver, s: PinSession, pin: String) {
    val name = receiver.info.name
    val outcome = try {
      s.submit(pin)
    } catch (e: IOException) {
      // TV PIN bekleme suresini (2 dk) doldurup kapatmis olabilir: yeniden baglan
      closer(s)
      if (g == generation) connect(g, receiver, Notice.TimedOut)
      return
    } catch (e: ProtocolException) {
      closer(s)
      fail(g, name, Error.INVALID, e.message)
      return
    } catch (e: PairingException) {
      closer(s)
      fail(g, name, Error.INVALID, e.message)
      return
    }
    closer(s)
    if (g != generation) return
    when (outcome) {
      PinExchange.SenderOutcome.Paired -> try {
        onPaired(receiver, s.receiverFingerprint)
        _state.value = State.Paired(name)
      } catch (e: Exception) {
        fail(g, name, Error.STORE, e.message)
      }
      is PinExchange.SenderOutcome.Rejected -> when (outcome.reason) {
        ControlMessage.PairReason.WRONG_PIN -> connect(g, receiver, Notice.WrongPin(outcome.attemptsLeft ?: 0))
        ControlMessage.PairReason.PIN_RENEWED -> {
          val wait = outcome.retryAfterSec
          // v1.0.10 TV: PIN yolu kilitli, hemen yeniden baglanmak reddedilir. Eski TV: yeni PIN hemen gosterilir.
          if (wait != null && wait > 0) fail(g, name, Error.LOCKED_AFTER_WRONG, retryAfterSec = wait)
          else connect(g, receiver, Notice.Renewed)
        }
        ControlMessage.PairReason.LOCKED -> fail(g, name, Error.LOCKED, retryAfterSec = outcome.retryAfterSec)
        ControlMessage.PairReason.BUSY -> fail(g, name, Error.BUSY)
        else -> fail(g, name, Error.INVALID, outcome.reason)
      }
      PinExchange.SenderOutcome.ReceiverNotVerified -> fail(g, name, Error.NOT_VERIFIED)
    }
  }

  private fun fail(g: Int, name: String, error: Error, detail: String? = null, retryAfterSec: Int? = null) {
    if (g == generation) _state.value = State.Failed(name, error, detail, retryAfterSec)
  }
}
