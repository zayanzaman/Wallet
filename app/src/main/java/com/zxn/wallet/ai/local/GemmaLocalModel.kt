package com.zxn.wallet.ai.local

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import com.zxn.wallet.ai.assistant.LanguageModel
import com.zxn.wallet.ai.assistant.ModelStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Gemma 3 1B (instruction-tuned, 4-bit) running fully on the phone through MediaPipe LLM Inference.
 * Only used after the user opted in and the model file passed its SHA-256 check ([ModelManager]).
 * Nothing leaves the device. The engine is created on first use and released when the model is deleted.
 */
// MediaPipe's LLM Inference API is deprecated in favour of LiteRT-LM but still maintained and working; migrate later.
@Suppress("DEPRECATION")
@Singleton
class GemmaLocalModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val manager: ModelManager,
) : LanguageModel {
    private val lock = Mutex()
    @Volatile private var engine: LlmInference? = null

    init { manager.onDeleted = { release() } }

    override suspend fun status(): ModelStatus = when (manager.state.value) {
        is ModelState.Installed -> ModelStatus.READY
        is ModelState.Downloading, is ModelState.Verifying -> ModelStatus.DOWNLOADING
        else -> if (DeviceCheck.check(context) == DeviceSupport.UNSUPPORTED_CPU) ModelStatus.UNAVAILABLE else ModelStatus.DOWNLOADABLE
    }

    override suspend fun download() = manager.download()

    /** Small context window: keep the DATA block short. */
    override val factsBudget: Int get() = FACTS_BUDGET

    override suspend fun complete(system: String, user: String, maxTokens: Int): String? {
        if (!manager.isInstalled) return null
        return withTimeoutOrNull(TIMEOUT_MS) {
            withContext(Dispatchers.Default) {
                lock.withLock {
                    try {
                        val llm = engine ?: create().also { engine = it }
                        val options = LlmInferenceSession.LlmInferenceSessionOptions.builder()
                            .setTemperature(0.2f)
                            .setTopK(40)
                            .build()
                        LlmInferenceSession.createFromOptions(llm, options).use { session ->
                            session.addQueryChunk(prompt(system, user))
                            session.generateResponse()?.let(::clean)?.ifBlank { null }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        // Out of memory or an unsupported phone: drop the engine and fall back to basic answers.
                        release()
                        null
                    }
                }
            }
        }
    }

    private fun create(): LlmInference = LlmInference.createFromOptions(
        context,
        LlmInference.LlmInferenceOptions.builder()
            .setModelPath(manager.modelFile.absolutePath)
            .setMaxTokens(MAX_CONTEXT_TOKENS)
            .setMaxTopK(40)
            .setPreferredBackend(LlmInference.Backend.CPU)
            .build(),
    )

    fun release() {
        engine?.let { runCatching { it.close() } }
        engine = null
    }

    companion object {
        const val MAX_CONTEXT_TOKENS = 2048
        const val FACTS_BUDGET = 2000
        private const val TIMEOUT_MS = 120_000L
        private val CONTROL = Regex("<(start|end)_of_turn>|<bos>|<eos>", RegexOption.IGNORE_CASE)

        /** Gemma chat format. Gemma has no system role, so the rules go first in the user turn. */
        fun prompt(system: String, user: String): String =
            "<start_of_turn>user\n" + CONTROL.replace(system, " ") + "\n\n" + CONTROL.replace(user, " ") +
                "<end_of_turn>\n<start_of_turn>model\n"

        fun clean(raw: String): String = raw.substringBefore("<end_of_turn>").replace(CONTROL, "").trim()
    }
}
