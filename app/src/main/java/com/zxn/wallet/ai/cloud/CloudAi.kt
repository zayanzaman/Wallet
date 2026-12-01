package com.zxn.wallet.ai.cloud

import org.json.JSONArray
import org.json.JSONObject

/** Which brain the assistant uses. ON_DEVICE = Gemini Nano if the phone supports it, otherwise basic (rule-based) mode. */
enum class AiProvider { ON_DEVICE, GEMINI, GROQ }

val AiProvider.isCloud: Boolean get() = this != AiProvider.ON_DEVICE

/** Name of the encrypted entry in [com.zxn.wallet.security.SecretStore] holding this provider's API key. */
val AiProvider.secretName: String get() = "api_key_" + name.lowercase()

sealed interface CloudResult {
    data class Ok(val text: String) : CloudResult
    data class Failed(val error: CloudError) : CloudResult
}

enum class CloudError { INVALID_KEY, QUOTA, NETWORK, SERVER, BLOCKED }

/**
 * Request building + response parsing for the free-tier cloud providers. Pure functions (no Android), unit-tested.
 * Endpoints are fixed HTTPS URLs; the API key is sent only in a header, never in the URL.
 */
object CloudApi {
    /** Rolling alias so the app keeps working when Google retires a specific model version. */
    const val GEMINI_MODEL = "gemini-flash-latest"
    const val GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_MODEL:generateContent"

    const val GROQ_MODEL = "llama-3.3-70b-versatile"
    const val GROQ_URL = "https://api.groq.com/openai/v1/chat/completions"

    fun url(p: AiProvider): String = when (p) {
        AiProvider.GEMINI -> GEMINI_URL
        AiProvider.GROQ -> GROQ_URL
        AiProvider.ON_DEVICE -> error("not a cloud provider")
    }

    fun headers(p: AiProvider, key: String): Map<String, String> = when (p) {
        AiProvider.GEMINI -> mapOf("x-goog-api-key" to key)
        AiProvider.GROQ -> mapOf("Authorization" to "Bearer $key")
        AiProvider.ON_DEVICE -> emptyMap()
    }

    fun body(p: AiProvider, system: String, user: String, maxTokens: Int): String = when (p) {
        AiProvider.GEMINI -> JSONObject().apply {
            put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", user)))))
            // Generous limit: newer Flash models may spend part of it on internal reasoning. The prompt asks for short answers.
            put("generationConfig", JSONObject().put("temperature", 0.2).put("maxOutputTokens", maxOf(maxTokens, 2048)))
        }.toString()
        AiProvider.GROQ -> JSONObject().apply {
            put("model", GROQ_MODEL)
            put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", system))
                .put(JSONObject().put("role", "user").put("content", user)))
            put("temperature", 0.2)
            put("max_tokens", maxTokens)
        }.toString()
        AiProvider.ON_DEVICE -> error("not a cloud provider")
    }

    /** Extracts the reply text from a 2xx response body, or null if the shape is unexpected / the answer was blocked. */
    fun parse(p: AiProvider, json: String): String? = try {
        val root = JSONObject(json)
        when (p) {
            AiProvider.GEMINI -> {
                val cand = root.optJSONArray("candidates")?.optJSONObject(0)
                val parts = cand?.optJSONObject("content")?.optJSONArray("parts")
                if (parts == null) null else buildString {
                    for (i in 0 until parts.length()) {
                        val part = parts.optJSONObject(i) ?: continue
                        if (part.optBoolean("thought", false)) continue
                        append(part.optString("text", ""))
                    }
                }.trim().ifEmpty { null }
            }
            AiProvider.GROQ -> root.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                ?.optString("content", "")?.trim()?.ifEmpty { null }
            AiProvider.ON_DEVICE -> null
        }
    } catch (e: Exception) {
        null
    }

    fun errorFor(httpCode: Int, body: String): CloudError = when {
        httpCode == 401 || httpCode == 403 -> CloudError.INVALID_KEY
        httpCode == 400 && (body.contains("API_KEY_INVALID") || body.contains("API key not valid", ignoreCase = true)) -> CloudError.INVALID_KEY
        httpCode == 429 -> CloudError.QUOTA
        httpCode in 500..599 -> CloudError.SERVER
        else -> CloudError.SERVER
    }

    /** Light sanity check of a pasted key: printable ASCII, no spaces, sensible length. Provider formats change, so no prefix check. */
    fun looksLikeKey(key: String): Boolean = key.length in 20..200 && key.all { it in '!'..'~' }
}
