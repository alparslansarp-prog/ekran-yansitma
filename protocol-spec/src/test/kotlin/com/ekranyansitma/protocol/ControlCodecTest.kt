package com.ekranyansitma.protocol

import com.ekranyansitma.protocol.ControlMessage.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ControlCodecTest {

  private val allMessages: List<ControlMessage> = listOf(
    Hello(v = 1, role = Role.CONTROL, deviceName = "Galaxy A37"),
    Hello(v = 1, role = Role.MEDIA, deviceName = "Galaxy A37", session = "abc123"),
    Hello(v = 1, role = Role.CONTROL, deviceName = "Galaxy A37", takeover = true),
    Hello(v = 1, role = Role.CONTROL, deviceName = "Galaxy A37", pairing = true),
    HelloAck(v = 1, paired = true),
    PairRequest(method = PairMethod.QR, proof = "ZmFrZS1wcm9vZg"),
    Pake(round = 1, data = "AAEC"),
    PakeConfirm(tag = "dGFn"),
    PairResult(ok = false, reason = "expired"),
    PairResult(ok = true),
    Start(width = 1920, height = 1080, fps = 60, bitrate = 8_000_000, audio = true),
    StartAck(session = "abc123"),
    Stop(reason = "user"),
    Stop(),
    ControlMessage.Replaced(by = "Galaxy Tab S10+"),
    KeyframeRequest,
    Ping(id = 7, t0 = 1_000_000),
    Pong(id = 7, t0 = 1_000_000, t1 = 5_000_100, t2 = 5_000_200),
    Bitrate(bitrate = 4_000_000),
    ControlMessage.SetPlaybackMode(ControlMessage.PlaybackMode.FILM),
    ControlMessage.SetPlaybackMode(ControlMessage.PlaybackMode.LOW_LATENCY),
    ControlMessage.Error(code = "version", message = "Desteklenmeyen surum"),
  )

  private fun frame(json: String): ByteArray {
    val body = json.encodeToByteArray()
    return ByteBuffer.allocate(4).putInt(body.size).array() + body
  }

  @Test
  fun `tum mesaj tipleri yazilip okununca ayni kalir`() {
    val out = ByteArrayOutputStream()
    allMessages.forEach { ControlCodec.write(it, out) }
    val input = ByteArrayInputStream(out.toByteArray())
    allMessages.forEach { assertEquals(it, ControlCodec.read(input)) }
    assertNull(ControlCodec.read(input), "akis sonunda null donmeli")
  }

  @Test
  fun `JSON bicimi belgeyle ayni`() {
    assertEquals("""{"t":"ping","id":1,"t0":123}""", ControlCodec.encode(Ping(id = 1, t0 = 123)).decodeToString())
    assertEquals("""{"t":"keyframe"}""", ControlCodec.encode(KeyframeRequest).decodeToString())
    assertEquals("""{"t":"pake","round":2,"data":"AA"}""", ControlCodec.encode(Pake(2, "AA")).decodeToString())
    assertEquals("""{"t":"pake_confirm","tag":"dA"}""", ControlCodec.encode(PakeConfirm("dA")).decodeToString())
    assertEquals(
      """{"t":"playback_mode","mode":"low_latency"}""",
      ControlCodec.encode(ControlMessage.SetPlaybackMode(ControlMessage.PlaybackMode.LOW_LATENCY)).decodeToString(),
    )
    // null alanlar yazilmaz
    assertEquals("""{"t":"stop"}""", ControlCodec.encode(Stop()).decodeToString())
    assertEquals(
      """{"t":"hello","v":1,"role":"media","deviceName":"A","session":"s"}""",
      ControlCodec.encode(Hello(1, Role.MEDIA, "A", "s")).decodeToString(),
    )
    // takeover yalnizca true iken yazilir (v1.0.7); eski alicilar alani yok sayar
    assertEquals(
      """{"t":"hello","v":1,"role":"control","deviceName":"A","takeover":true}""",
      ControlCodec.encode(Hello(1, Role.CONTROL, "A", takeover = true)).decodeToString(),
    )
    assertEquals("""{"t":"replaced","by":"Tablet"}""", ControlCodec.encode(ControlMessage.Replaced("Tablet")).decodeToString())
  }

  @Test
  fun `uzunluk oneki big-endian`() {
    val out = ByteArrayOutputStream()
    ControlCodec.write(KeyframeRequest, out)
    val bytes = out.toByteArray()
    val body = """{"t":"keyframe"}"""
    assertEquals(listOf<Byte>(0, 0, 0, body.length.toByte()), bytes.take(4))
  }

  @Test
  fun `bilinmeyen alanlar yok sayilir`() {
    val msg = ControlCodec.read(ByteArrayInputStream(frame("""{"t":"ping","id":1,"t0":2,"yeniAlan":"x"}""")))
    assertEquals(Ping(1, 2), msg)
  }

  @Test
  fun `bilinmeyen mesaj tipi reddedilir`() {
    assertFailsWith<ProtocolException> { ControlCodec.read(ByteArrayInputStream(frame("""{"t":"uydurma"}"""))) }
  }

  @Test
  fun `eksik zorunlu alan reddedilir`() {
    assertFailsWith<ProtocolException> { ControlCodec.read(ByteArrayInputStream(frame("""{"t":"ping","id":1}"""))) }
  }

  @Test
  fun `bozuk JSON reddedilir`() {
    assertFailsWith<ProtocolException> { ControlCodec.read(ByteArrayInputStream(frame("""{"t":"ping",""" ))) }
  }

  @Test
  fun `gecersiz UTF-8 reddedilir`() {
    val body = byteArrayOf(0xC3.toByte(), 0x28)
    val bytes = ByteBuffer.allocate(4).putInt(body.size).array() + body
    assertFailsWith<ProtocolException> { ControlCodec.read(ByteArrayInputStream(bytes)) }
  }

  @Test
  fun `64 KiB ustu uzunluk veri okunmadan reddedilir`() {
    val bytes = ByteBuffer.allocate(4).putInt(Protocol.MAX_CONTROL_BYTES + 1).array()
    assertFailsWith<ProtocolException> { ControlCodec.read(ByteArrayInputStream(bytes)) }
  }

  @Test
  fun `u32 en buyuk uzunluk reddedilir`() {
    val bytes = byteArrayOf(-1, -1, -1, -1)
    assertFailsWith<ProtocolException> { ControlCodec.read(ByteArrayInputStream(bytes)) }
  }

  @Test
  fun `yarim kalan mesaj hata verir`() {
    val full = frame("""{"t":"keyframe"}""")
    assertFailsWith<ProtocolException> { ControlCodec.read(ByteArrayInputStream(full.copyOf(2))) }
    assertFailsWith<ProtocolException> { ControlCodec.read(ByteArrayInputStream(full.copyOf(full.size - 1))) }
  }

  @Test
  fun `cok buyuk mesaj yazilmaz`() {
    val huge = ControlMessage.Error(code = "x", message = "a".repeat(Protocol.MAX_CONTROL_BYTES))
    assertFailsWith<IllegalArgumentException> { ControlCodec.write(huge, ByteArrayOutputStream()) }
  }
}
