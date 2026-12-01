package com.zxn.wallet.ai.assistant

import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.SystemInstruction
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Gemini Nano through ML Kit GenAI Prompt API (Android AICore). Runs fully on-device, model is managed by
 * the system (no INTERNET permission needed in this app). Only available on supported devices; everywhere
 * else [status] is UNAVAILABLE and the assistant simply runs in "basic mode" (rule-based parser).
 */
@Singleton
class GeminiNanoModel @Inject constructor() : LanguageModel {
    private val model: GenerativeModel by lazy { Generation.getClient() }

    override suspend fun status(): ModelStatus = try {
        when (model.checkStatus()) {
            FeatureStatus.AVAILABLE -> ModelStatus.READY
            FeatureStatus.DOWNLOADABLE -> ModelStatus.DOWNLOADABLE
            FeatureStatus.DOWNLOADING -> ModelStatus.DOWNLOADING
            else -> ModelStatus.UNAVAILABLE
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ModelStatus.UNAVAILABLE
    }

    override suspend fun download() {
        try {
            model.download().collect { }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // status() will report the real state afterwards
        }
    }

    override suspend fun complete(system: String, user: String, maxTokens: Int): String? = withTimeoutOrNull(45_000) {
        try {
            // Preferred: system instruction kept separate from user text (Gemini Nano V3+).
            val request = generateContentRequest(SystemInstruction(system), TextPart(user)) {
                temperature = 0.2f
                maxOutputTokens = maxTokens
            }
            model.generateContent(request).candidates.firstOrNull()?.text
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                // Older Nano versions: single combined prompt.
                val request = generateContentRequest(TextPart("$system\n\n$user")) {
                    temperature = 0.2f
                    maxOutputTokens = maxTokens
                }
                model.generateContent(request).candidates.firstOrNull()?.text
            } catch (e2: CancellationException) {
                throw e2
            } catch (e2: Exception) {
                null
            }
        }
    }
}
