package com.ekranyansitma.protocol.tls

import java.io.IOException
import java.net.InetAddress
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Gercek TLS 1.3 el sikismasi, ayni bilgisayarda iki uc arasinda.
 * Test sertifikalari src/test/resources/tls altinda (keytool ile uretildi, yalnizca test icin).
 */
class TlsTest {
  private val receiver = load("receiver")
  private val sender = load("sender")
  private val intruder = load("intruder")
  private val pool = Executors.newSingleThreadExecutor()

  @AfterTest
  fun tearDown() {
    pool.shutdownNow()
  }

  @Test
  fun `parmak izi 64 karakter onaltilik ve kisa bicim 4lu gruplar`() {
    assertTrue(Regex("[0-9a-f]{64}").matches(receiver.fingerprint))
    assertEquals(receiver.fingerprint.take(4), Tls.shortFingerprint(receiver.fingerprint).take(4))
    assertEquals(19, Tls.shortFingerprint(receiver.fingerprint).length)
  }

  @Test
  fun `dogru parmak izleriyle karsilikli TLS 1_3 kurulur ve veri gecer`() {
    val result = handshake(serverId = receiver, serverTrusts = setOf(sender.fingerprint), clientId = sender, clientTrusts = setOf(receiver.fingerprint))
    assertEquals("TLSv1.3", result.protocol)
    assertEquals(receiver.fingerprint, result.serverSeenByClient)
    assertEquals(sender.fingerprint, result.server.get(5, TimeUnit.SECONDS))
  }

  @Test
  fun `sahte alici reddedilir`() {
    // Gonderici alicinin parmak izini bekliyor ama karsisinda baska bir sertifika var
    assertFailsWith<IOException> {
      handshake(serverId = intruder, serverTrusts = setOf(sender.fingerprint), clientId = sender, clientTrusts = setOf(receiver.fingerprint))
    }
  }

  @Test
  fun `eslesmemis gonderici reddedilir`() {
    val outcome = runCatching {
      handshake(serverId = receiver, serverTrusts = setOf(sender.fingerprint), clientId = intruder, clientTrusts = setOf(receiver.fingerprint))
    }
    // TLS 1.3'te istemci reddi istemci tarafinda el sikismadan sonra, ilk okumada gorulebilir;
    // her durumda sunucu tarafi kesinlikle basarisiz olmali.
    val result = outcome.getOrNull()
    if (result != null) {
      val e = assertFailsWith<Exception> { result.server.get(5, TimeUnit.SECONDS) }
      assertTrue(e.cause is IOException, "sunucu IOException ile reddetmeli: $e")
    }
  }

  @Test
  fun `TLS 1_2 kabul edilmez`() {
    assertFailsWith<IOException> {
      handshake(
        serverId = receiver, serverTrusts = setOf(sender.fingerprint),
        clientId = sender, clientTrusts = setOf(receiver.fingerprint),
        clientProtocols = arrayOf("TLSv1.2"),
      )
    }
  }

  private class Result(val protocol: String, val serverSeenByClient: String, val server: Future<String>)

  /** Sunucuyu ayri is parcaciginda calistirir; istemci tarafinda el sikisir ve 1 bayt alisverisi yapar. */
  private fun handshake(
    serverId: Identity,
    serverTrusts: Set<String>,
    clientId: Identity,
    clientTrusts: Set<String>,
    clientProtocols: Array<String> = arrayOf(Tls.PROTOCOL),
  ): Result {
    val serverCtx = Tls.context(serverId, PinnedTrustManager { it in serverTrusts })
    val ss = Tls.configure(serverCtx.serverSocketFactory.createServerSocket(0, 1, InetAddress.getLoopbackAddress()) as SSLServerSocket)
    val server = pool.submit<String> {
      ss.use {
        (it.accept() as SSLSocket).use { s ->
          s.soTimeout = 5_000
          s.startHandshake()
          s.outputStream.write(42)
          s.outputStream.flush()
          check(s.inputStream.read() == 7) { "istemciden veri gelmedi" }
          Tls.peerFingerprint(s)
        }
      }
    }
    val clientCtx = Tls.context(clientId, PinnedTrustManager { it in clientTrusts })
    (clientCtx.socketFactory.createSocket(InetAddress.getLoopbackAddress(), ss.localPort) as SSLSocket).use { c ->
      Tls.configure(c)
      c.enabledProtocols = clientProtocols
      c.soTimeout = 5_000
      c.startHandshake()
      val seen = Tls.peerFingerprint(c)
      if (c.inputStream.read() != 42) throw IOException("sunucudan veri gelmedi")
      c.outputStream.write(7)
      c.outputStream.flush()
      return Result(c.session.protocol, seen, server)
    }
  }

  private fun load(name: String): Identity {
    val password = "testtest".toCharArray()
    val ks = KeyStore.getInstance("PKCS12")
    javaClass.getResourceAsStream("/tls/$name.p12")!!.use { ks.load(it, password) }
    return Identity(ks.getKey("id", password) as PrivateKey, ks.getCertificate("id") as X509Certificate)
  }
}
