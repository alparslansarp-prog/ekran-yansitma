package com.ekranyansitma.sender.stream

import com.ekranyansitma.sender.stream.StreamSender.State
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.security.cert.CertificateException
import javax.net.ssl.SSLHandshakeException
import org.junit.Assert.assertEquals
import org.junit.Test

class LinkStatusTest {

  @Test
  fun `yeniden denerken son sorun korunur, baglaninca silinir`() {
    var s = LinkStatus().next(State.Connecting)
    assertEquals(LinkStatus(), s)
    s = s.next(State.Failed(LinkProblem.UNREACHABLE)).copy(advice = true)
    s = s.next(State.Connecting)
    assertEquals(LinkStatus(connected = false, problem = LinkProblem.UNREACHABLE, advice = true), s)
    assertEquals(LinkStatus(connected = true), s.next(State.Connected))
  }

  @Test
  fun `hata turleri`() {
    assertEquals(LinkProblem.NO_WIFI, LinkProblem.ofConnectError(NoLocalNetworkException()))
    assertEquals(LinkProblem.UNREACHABLE, LinkProblem.ofConnectError(NoRouteToHostException("No route to host")))
    assertEquals(LinkProblem.UNREACHABLE, LinkProblem.ofConnectError(SocketTimeoutException("after 3000ms")))
    // Android'in gercek metinleri
    assertEquals(
      LinkProblem.TV_APP_CLOSED,
      LinkProblem.ofConnectError(ConnectException("failed to connect to /192.168.1.5 (port 47801): connect failed: ECONNREFUSED (Connection refused)")),
    )
    assertEquals(
      LinkProblem.UNREACHABLE,
      LinkProblem.ofConnectError(ConnectException("failed to connect to /192.168.1.5 (port 47801): connect failed: EHOSTUNREACH (No route to host)")),
    )
    val ssl = SSLHandshakeException("el sikisma").apply { initCause(CertificateException("parmak izi")) }
    assertEquals(LinkProblem.WRONG_TV, LinkProblem.ofConnectError(ssl))
  }

  @Test
  fun `ekran koruyucu bilgisi baglaninca korunur, baglanti kopunca silinir`() {
    val waiting = LinkStatus(screensaver = true)
    assertEquals(LinkStatus(connected = true, screensaver = true), waiting.next(State.Connected))
    assertEquals(false, waiting.next(State.Failed(LinkProblem.LOST)).screensaver)
  }
}
