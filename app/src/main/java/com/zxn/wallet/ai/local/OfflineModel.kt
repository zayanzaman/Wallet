package com.zxn.wallet.ai.local

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import com.google.mediapipe.tasks.genai.llminference.PromptTemplates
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

// Offline model (Qwen 2.5 0.5B Instruct) run with MediaPipe. Only used once installed and verified.
// MediaPipe's LLM Inference API is deprecated in favour of LiteRT-LM but still maintained and working; migrate later.
@Suppress("DEPRECATION")
@Singleton
class OfflineModel @Inject constructor(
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

    /** Small context window: keep the DATA block and the rest of the prompt short. */
    override val factsBudget: Int get() = FACTS_BUDGET
    override val compactPrompt: Boolean get() = true

    override suspend fun complete(system: String, user: String, maxTokens: Int): String? {
        if (!manager.isInstalled) return null
        return withTimeoutOrNull(TIMEOUT_MS) {
            withContext(Dispatchers.Default) {
                lock.withLock {
                    try {
                        val llm = engine ?: create().also { engine = it }
                        val text = prompt(system, user)
                        // Leave room for the answer; if the question doesn't fit, fall back to the built-in answers.
                        if (llm.sizeInTokens(text) > MAX_CONTEXT_TOKENS - MIN_ANSWER_TOKENS) return@withLock null
                        val options = LlmInferenceSession.LlmInferenceSessionOptions.builder()
                            .setTemperature(0.2f)
                            .setTopK(40)
                            // Empty templates: the chat format is applied by prompt() so it is never wrapped twice.
                            .setPromptTemplates(NO_TEMPLATES)
                            .build()
                        LlmInferenceSession.createFromOptions(llm, options).use { session ->
                            session.addQueryChunk(text)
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
        /** The model file was converted with a 1280-token KV cache (prompt + answer). */
        const val MAX_CONTEXT_TOKENS = 1280
        private const val MIN_ANSWER_TOKENS = 200
        const val FACTS_BUDGET = 1200
        private const val TIMEOUT_MS = 120_000L
        private val NO_TEMPLATES: PromptTemplates = PromptTemplates.builder()
            .setUserPrefix("").setUserSuffix("").setModelPrefix("").setModelSuffix("").setSystemPrefix("").setSystemSuffix("")
            .build()
        private val CONTROL = Regex("<\\|(im_start|im_end|endoftext)\\|>", RegexOption.IGNORE_CASE)

        /** Qwen chat format (ChatML). Control tokens inside the rules or the user's data are removed first. */
        fun prompt(system: String, user: String): String =
            "<|im_start|>system\n" + CONTROL.replace(system, " ") + "<|im_end|>\n" +
                "<|im_start|>user\n" + CONTROL.replace(user, " ") + "<|im_end|>\n" +
                "<|im_start|>assistant\n"

        fun clean(raw: String): String = raw.substringBefore("<|im_end|>").replace(CONTROL, "").trim()
    }
}
