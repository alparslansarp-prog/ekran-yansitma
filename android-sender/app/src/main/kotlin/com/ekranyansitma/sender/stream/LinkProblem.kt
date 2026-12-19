package com.ekranyansitma.sender.stream

import java.io.IOException
import java.net.ConnectException
import java.security.cert.CertificateException

/** Telefonda Wi-Fi (yerel ag) yok; TV'ye hic denenmedi. */
class NoLocalNetworkException : IOException("Wi-Fi bağlı değil")

/** Baglantinin neden kurulamadigi veya koptugu; her biri icin arayuzde ne yapilacagini soyleyen bir metin var. */
enum class LinkProblem {
  /** Telefon Wi-Fi'ye bagli degil. */
  NO_WIFI,

  /** TV ag uzerinden yanit vermiyor: kapali, baska agda veya Wi-Fi yolu bozuk. */
  UNREACHABLE,

  /** TV aciliyor ama uygulama dinlemiyor (baglanti reddedildi). */
  TV_APP_CLOSED,

  /** Adresteki cihaz eslesilen TV degil (sertifika parmak izi farkli). */
  WRONG_TV,

  /** TV bu telefonu tanimiyor: eslesme TV'de silinmis. Kalici. */
  NOT_PAIRED,

  /** Iki uygulamanin protokol surumu farkli. Kalici. */
  VERSION,

  /** Acik oturum koptu; hemen yeniden deneniyor. */
  LOST,

  OTHER,
  ;

  companion object {
    /** Baglanti KURULURKEN olusan hatanin turu. */
    fun ofConnectError(e: IOException): LinkProblem = when {
      e is NoLocalNetworkException -> NO_WIFI
      causes(e).any { it is CertificateException } -> WRONG_TV
      e is ConnectException && e.message.orEmpty().contains("refused", ignoreCase = true) -> TV_APP_CLOSED
      else -> UNREACHABLE
    }

    private fun causes(e: Throwable): Sequence<Throwable> = generateSequence(e) { it.cause }.take(MAX_CAUSES)

    private const val MAX_CAUSES = 8
  }
}

/**
 * Arayuzde ve bildirimde gosterilen baglanti durumu. Gonderici her denemede Connecting -> Failed diye
 * gidip gelir; burada yeniden denerken son sorun korunur ki metin surekli degismesin.
 *
 * @param advice baglanti uzun suredir yok: kullaniciya ne yapacagi ayrintili anlatilir.
 * @param screensaver TV ekran koruyucuda: kullanicinin kumandada bir tusa basmasi gerekir.
 */
data class LinkStatus(val connected: Boolean = false, val problem: LinkProblem? = null, val advice: Boolean = false, val screensaver: Boolean = false) {

  fun next(state: StreamSender.State): LinkStatus = when (state) {
    StreamSender.State.Connected -> LinkStatus(connected = true, screensaver = screensaver)
    StreamSender.State.Connecting -> copy(connected = false)
    is StreamSender.State.Failed -> copy(connected = false, problem = state.problem, screensaver = false)
    is StreamSender.State.Replaced -> this
  }
}
