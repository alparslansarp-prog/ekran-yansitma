package com.ekranyansitma.protocol

import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionTokenTest {
  @Test
  fun `belirtec 128 bit ve base64url`() {
    val token = SessionToken.generate()
    assertEquals(22, token.length)
    assertEquals(SessionToken.BYTES, Base64.getUrlDecoder().decode(token).size)
    assertTrue(token.all { it.isLetterOrDigit() || it == '-' || it == '_' })
  }

  @Test
  fun `her belirtec farkli`() {
    val tokens = List(1_000) { SessionToken.generate() }.toSet()
    assertEquals(1_000, tokens.size)
  }

  @Test
  fun `eslesme yalnizca ayni belirtecte`() {
    val token = SessionToken.generate()
    assertTrue(SessionToken.matches(token, token))
    assertFalse(SessionToken.matches(token, SessionToken.generate()))
    assertFalse(SessionToken.matches(token, token.dropLast(1)))
    assertFalse(SessionToken.matches(token, ""))
  }

  @Test
  fun `null hicbir seyle eslesmez`() {
    assertFalse(SessionToken.matches(null, null))
    assertFalse(SessionToken.matches(null, "abc"))
    assertFalse(SessionToken.matches("abc", null))
  }
}
