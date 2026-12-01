package com.zxn.wallet.ai

import com.zxn.wallet.ai.cloud.AiProvider
import com.zxn.wallet.ai.cloud.CloudApi
import com.zxn.wallet.ai.cloud.CloudError
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudApiTest {
    private val key = "test-key-not-real-0000000000"

    @Test fun key_goes_in_header_never_in_url_or_body() {
        for (p in listOf(AiProvider.GEMINI, AiProvider.GROQ)) {
            assertFalse(CloudApi.url(p).contains(key))
            assertTrue(CloudApi.url(p).startsWith("https://"))
            assertFalse(CloudApi.body(p, "sys", "user", 100).contains(key))
            assertTrue(CloudApi.headers(p, key).values.any { it.contains(key) })
        }
    }

    @Test fun gemini_request_shape() {
        val o = JSONObject(CloudApi.body(AiProvider.GEMINI, "rules", "question", 300))
        assertEquals("rules", o.getJSONObject("system_instruction").getJSONArray("parts").getJSONObject(0).getString("text"))
        assertEquals("question", o.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text"))
    }

    @Test fun groq_request_shape() {
        val o = JSONObject(CloudApi.body(AiProvider.GROQ, "rules", "question", 300))
        assertEquals("system", o.getJSONArray("messages").getJSONObject(0).getString("role"))
        assertEquals(300, o.getInt("max_tokens"))
    }

    @Test fun parses_gemini_and_skips_thoughts() {
        val json = """{"candidates":[{"content":{"parts":[{"text":"thinking...","thought":true},{"text":"You spent 12.00 on food."}]}}]}"""
        assertEquals("You spent 12.00 on food.", CloudApi.parse(AiProvider.GEMINI, json))
        assertNull(CloudApi.parse(AiProvider.GEMINI, """{"promptFeedback":{"blockReason":"SAFETY"}}"""))
        assertNull(CloudApi.parse(AiProvider.GEMINI, "not json"))
    }

    @Test fun parses_groq() {
        val json = """{"choices":[{"message":{"role":"assistant","content":" Hello "}}]}"""
        assertEquals("Hello", CloudApi.parse(AiProvider.GROQ, json))
        assertNull(CloudApi.parse(AiProvider.GROQ, """{"choices":[]}"""))
    }

    @Test fun maps_errors() {
        assertEquals(CloudError.INVALID_KEY, CloudApi.errorFor(401, ""))
        assertEquals(CloudError.INVALID_KEY, CloudApi.errorFor(400, """{"error":{"status":"INVALID_ARGUMENT","details":[{"reason":"API_KEY_INVALID"}]}}"""))
        assertEquals(CloudError.QUOTA, CloudApi.errorFor(429, ""))
        assertEquals(CloudError.SERVER, CloudApi.errorFor(503, ""))
    }

    @Test fun key_format_check() {
        assertTrue(CloudApi.looksLikeKey(key))
        assertFalse(CloudApi.looksLikeKey("short"))
        assertFalse(CloudApi.looksLikeKey("has a space in it but long enough"))
    }
}
