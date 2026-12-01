package com.zxn.wallet.ai.assistant

enum class ModelStatus { READY, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE }

/** Abstraction over the assistant's language model (on-device Gemini Nano or a cloud provider). */
interface LanguageModel {
    suspend fun status(): ModelStatus
    /** Triggers the system-managed model download (best effort; re-check [status] afterwards). */
    suspend fun download()
    /** Raw model text, or null on any failure/timeout. */
    suspend fun complete(system: String, user: String, maxTokens: Int = 400): String?
    /** String resource explaining why the last [complete] call failed (e.g. invalid API key), if known. */
    fun lastFailure(): Int? = null
    /** Max characters of the DATA block sent with a question (small local models have small context windows). */
    val factsBudget: Int get() = 3000
    /** True for small local models: fewer help topics and history turns go into the prompt. */
    val compactPrompt: Boolean get() = false
}

object NoLanguageModel : LanguageModel {
    override suspend fun status() = ModelStatus.UNAVAILABLE
    override suspend fun download() = Unit
    override suspend fun complete(system: String, user: String, maxTokens: Int): String? = null
}
