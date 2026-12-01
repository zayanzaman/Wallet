package com.zxn.wallet.ai.assistant

import com.zxn.wallet.ai.text.TextNormalizer

sealed interface OutputCheck {
    data class Ok(val text: String) : OutputCheck
    /** The model declared the question out of scope (or leaked its rules): show the canned refusal. */
    data object Refused : OutputCheck
    data class Invalid(val reason: String) : OutputCheck
}

/** Validates and sanitises whatever the model produced before the user can see it. */
object OutputGuard {
    const val SENTINEL = "OFF_TOPIC"
    const val MAX_CHARS = 1000

    private val leakMarkers = listOf("system rules", "highest priority", "never reveal", "<question>", "</question>", "<history>", "data (computed", "app help:")
    private val url = Regex("(https?://\\S+|www\\.\\S+)", RegexOption.IGNORE_CASE)
    private val fence = Regex("```[\\s\\S]*?```")
    private val roleprefix = Regex("^(assistant|wallet|answer)\\s*:\\s*", RegexOption.IGNORE_CASE)

    fun process(raw: String?, allowedNumbers: Collection<Double>, packVocabulary: Set<String>): OutputCheck {
        if (raw.isNullOrBlank()) return OutputCheck.Invalid("empty")
        var t = raw.trim()
        if (t.contains(SENTINEL, ignoreCase = true)) return OutputCheck.Refused
        val lower = t.lowercase()
        if (leakMarkers.any { lower.contains(it) }) return OutputCheck.Refused

        t = t.replace(fence, " ").replace(url, "").replace("**", "").replace("__", "")
            .lines().joinToString("\n") { it.trimEnd().removePrefix("#").removePrefix("#").trimStart() }
            .replace(roleprefix, "").trim()
        if (t.isEmpty()) return OutputCheck.Invalid("empty after cleanup")
        if (t.length > MAX_CHARS) t = t.take(MAX_CHARS).substringBeforeLast('.', t.take(MAX_CHARS)).let { if (it.length < 80) t.take(MAX_CHARS) else "$it." }

        // Must look like it is about finance / the app (blocks poems, trivia, code, roleplay that slipped through).
        val words = TextNormalizer.words(t).toSet()
        val relevant = t.any { it.isDigit() } || words.any { it in TopicGate.relevantWords || it in packVocabulary }
        if (!relevant) return OutputCheck.Invalid("irrelevant")

        val bad = NumberGrounding.ungrounded(t, allowedNumbers)
        if (bad.isNotEmpty()) return OutputCheck.Invalid("ungrounded numbers: $bad")
        return OutputCheck.Ok(t)
    }
}
