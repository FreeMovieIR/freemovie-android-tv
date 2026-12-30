package ir.freemovie.tv.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream

class RemoteProtocolTest {
    @Test
    fun `pair accepts valid pin and rejects wrong pin`() {
        val auth = RemoteAuth(initialPin = "482910")
        assertNull(auth.pair("000000", "Phone"))
        val token = auth.pair("482910", "My Phone")
        assertNotNull(token)
        assertTrue(auth.isAuthorized(token))
        assertFalse(auth.isAuthorized("invalid-token-1234567890"))
        assertEquals(1, auth.pairedCount)
    }

    @Test
    fun `regenerate pin revokes existing tokens`() {
        val auth = RemoteAuth(initialPin = "123456")
        val oldToken = auth.pair("123456", "Phone A")
        assertNotNull(oldToken)
        val newPin = auth.regeneratePinAndRevokeAll()
        assertTrue(RemoteAuth.isValidPinFormat(newPin))
        assertFalse(auth.isAuthorized(oldToken))
        assertEquals(0, auth.pairedCount)
    }

    @Test
    fun `constant time equals compares accurately`() {
        assertTrue(RemoteAuth.constantTimeEquals("abc123", "abc123"))
        assertFalse(RemoteAuth.constantTimeEquals("abc123", "abc124"))
        assertFalse(RemoteAuth.constantTimeEquals("abc", "abcd"))
    }

    @Test
    fun `http parser reads method path query headers and utf8 body`() {
        val body = """{"text":"سلام دنیا","submit":true}"""
        val bodyBytes = body.toByteArray(Charsets.UTF_8)
        val raw = buildString {
            append("POST /api/v1/text?foo=bar&q=%D8%B3%D9%84%D8%A7%D9%85 HTTP/1.1\r\n")
            append("Host: 192.168.1.10:8765\r\n")
            append("X-FM-Token: abcdef1234567890\r\n")
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("\r\n")
        }.toByteArray(Charsets.UTF_8) + bodyBytes

        val req = RemoteHttpParser.readRequest(BufferedInputStream(ByteArrayInputStream(raw)))
        assertNotNull(req)
        req!!
        assertEquals("POST", req.method)
        assertEquals("/api/v1/text", req.path)
        assertEquals("bar", req.queryParams["foo"])
        assertEquals("سلام", req.queryParams["q"])
        assertEquals("abcdef1234567890", req.header("X-FM-Token"))
        assertEquals(body, req.body)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `http parser rejects oversized payload`() {
        val raw = "POST /api/v1/text HTTP/1.1\r\nContent-Length: ${RemoteHttpParser.MAX_BODY_BYTES + 1}\r\n\r\n"
            .toByteArray(Charsets.UTF_8)
        RemoteHttpParser.readRequest(BufferedInputStream(ByteArrayInputStream(raw)))
    }

    @Test
    fun `http parser rejects invalid and overflowing content length`() {
        val badValues = listOf("abc", "-5", "99999999999999999999")
        for (value in badValues) {
            val raw = "POST /api/v1/text HTTP/1.1\r\nContent-Length: $value\r\n\r\n"
                .toByteArray(Charsets.UTF_8)
            var thrown: IllegalArgumentException? = null
            try {
                RemoteHttpParser.readRequest(BufferedInputStream(ByteArrayInputStream(raw)))
            } catch (e: IllegalArgumentException) {
                thrown = e
            }
            assertNotNull("Expected IllegalArgumentException for Content-Length: $value", thrown)
            assertEquals("invalid_content_length", thrown?.message)
        }
    }

    @Test
    fun `http parser returns null on truncated body`() {
        val raw = "POST /api/v1/text HTTP/1.1\r\nContent-Length: 20\r\n\r\nhello"
            .toByteArray(Charsets.UTF_8)
        val req = RemoteHttpParser.readRequest(BufferedInputStream(ByteArrayInputStream(raw)))
        assertNull(req)
    }

    @Test
    fun `pair locks out after repeated invalid attempts and recovers after window`() {
        var now = 1_000L
        val auth = RemoteAuth(initialPin = "654321", clock = { now })

        repeat(RemoteAuth.MAX_FAILED_ATTEMPTS) {
            assertNull(auth.pair("000000", "Attacker"))
        }
        assertTrue(auth.isLockedOut())
        assertNull(auth.pair("654321", "Legit"))

        now += RemoteAuth.LOCKOUT_MS
        assertFalse(auth.isLockedOut())
        assertNotNull(auth.pair("654321", "Legit"))
    }

    @Test
    fun `pair caps active tokens to prevent unbounded growth`() {
        val auth = RemoteAuth(initialPin = "112233")
        repeat(RemoteAuth.MAX_PAIRED_DEVICES + 5) { idx ->
            assertNotNull(auth.pair("112233", "Device $idx"))
        }
        assertEquals(RemoteAuth.MAX_PAIRED_DEVICES, auth.pairedCount)
    }
}
