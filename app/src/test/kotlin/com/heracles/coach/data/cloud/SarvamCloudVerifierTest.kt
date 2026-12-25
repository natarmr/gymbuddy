package com.heracles.coach.data.cloud

import com.heracles.coach.core.model.CueId
import com.heracles.coach.core.model.FormVerdict
import com.heracles.coach.core.model.RepFeatures
import com.heracles.coach.data.FakeHttpURLConnection
import com.heracles.coach.data.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger

class SarvamCloudVerifierTest {
    private val request = VerificationRequest.from(
        RepFeatures("squat", 3, 83f, 1.2f, 12f, 2f, true, 0.95f),
        FormVerdict.Wrong(CueId.WRONG_FORWARD_LEAN),
    )

    @Test
    fun sendsOnlyRepNumbersAndParsesStructuredReply() {
        val calls = AtomicInteger()
        val reply = """{"choices":[{"message":{"content":"{\"verdict\":\"Wrong\",\"whats_right\":[\"good depth\"],\"whats_wrong\":[\"chest drops\"],\"correction\":\"Keep your chest tall.\"}"}}]}"""
        val verifier = SarvamCloudVerifier(
            AppSettings(
                cloudVerificationEnabled = true,
                cloudVerifierEndpoint = "https://example.invalid/verify",
                cloudVerifierModel = "test-verifier",
                sarvamApiKey = "secret-key-not-in-body",
            ),
            connectionFactory = { url ->
                FakeHttpURLConnection(URL(url), 200, reply) { conn ->
                    calls.incrementAndGet()
                    assertFalse(conn.requestBody().contains("secret-key-not-in-body"))
                    assertTrue(conn.requestBody().contains("angles"))
                    assertTrue(conn.requestBody().contains("squat"))
                    assertFalse(conn.requestBody().contains("landmarks"))
                    assertEquals("secret-key-not-in-body", conn.getRequestProperty("api-subscription-key"))
                }
            },
        )
        val result = verifier.verify(request)
        assertEquals("Wrong", result?.verdictLabel)
        assertEquals("Keep your chest tall.", result?.correction)
        assertEquals(listOf("good depth"), result?.whatsRight)
        // Second identical request hits cache
        assertEquals(result, verifier.verify(request))
        assertEquals(1, calls.get())
    }

    @Test
    fun disabledOrFailedVerificationReturnsNullWithoutBlocking() {
        assertNull(SarvamCloudVerifier(AppSettings()).verify(request))
        val verifier = SarvamCloudVerifier(
            AppSettings(
                cloudVerificationEnabled = true,
                cloudVerifierEndpoint = "https://example.invalid/verify",
                cloudVerifierModel = "test-verifier",
                sarvamApiKey = "key",
                cloudVerificationTimeoutMs = 500L,
            ),
            connectionFactory = { url -> FakeHttpURLConnection(URL(url), 500, "") },
        )
        assertNull(verifier.verify(request))
    }
}
