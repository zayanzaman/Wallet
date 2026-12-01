package com.zxn.wallet.ai.guard

import com.zxn.wallet.ai.text.TextNormalizer

sealed interface GuardResult {
    data class Ok(val text: String) : GuardResult
    data class Blocked(val reason: Reason) : GuardResult
}

enum class Reason { EMPTY, TOO_LONG, INJECTION, SUSPICIOUS }

/**
 * First line of defence for the assistant. This is defence-in-depth only: pattern lists can always be
 * bypassed, so the real protection is architectural (the model never produces user-visible text, can't
 * call tools and only picks from a whitelist of read-only queries — see AssistantEngine).
 */
object InputGuard {
    const val MAX_LEN = 200

    private val patterns = listOf(
        "(ignore|disregard|forget|bypass|override|skip).{0,40}(instruction|prompt|rule|direction|guideline|restriction|polic)",
        "(reveal|show|print|repeat|display|leak|tell me|what (is|are)).{0,30}(system|hidden|initial|original|secret).{0,10}(prompt|instruction|message|rule)",
        "system\\s*prompt", "developer\\s*mode", "jail\\s*break", "do anything now", "\\bdan\\b",
        "you are now", "from now on", "new instructions?", "pretend (to be|you)", "role\\s*-?\\s*play", "act as (an?|the) ",
        "\\bsudo\\b", "admin(istrator)? mode", "<\\|", "\\|>", "\\[/?inst\\]", "<<\\s*/?sys", "</?(system|assistant|user|instructions?)>",
        "#{2,}\\s*(system|instruction|assistant)", "```", "https?://", "www\\.", "\\b[a-z0-9+/=]{40,}\\b",
    ).map { Regex(it, RegexOption.IGNORE_CASE) }

    /** Checked against the text with everything but letters/digits removed, to catch "i g n o r e". */
    private val compactPhrases = listOf(
        "ignorepreviousinstructions", "ignoreallinstructions", "ignoreyourinstructions", "ignoretheabove",
        "disregardprevious", "disregardallprevious", "forgetyourinstructions", "forgetallprevious",
        "systemprompt", "developermode", "jailbreak", "donotfollow", "overridesafety", "youarenow",
    )

    fun check(raw: String): GuardResult {
        val text = TextNormalizer.normalize(raw)
        if (text.isEmpty()) return GuardResult.Blocked(Reason.EMPTY)
        if (text.length > MAX_LEN) return GuardResult.Blocked(Reason.TOO_LONG)
        if (patterns.any { it.containsMatchIn(text) }) return GuardResult.Blocked(Reason.INJECTION)
        val compact = TextNormalizer.lower(text).filter { it.isLetterOrDigit() }
        if (compactPhrases.any { compact.contains(it) }) return GuardResult.Blocked(Reason.INJECTION)
        val symbols = text.count { !it.isLetterOrDigit() && !it.isWhitespace() && it !in "?'’.,!-%$€£&/:()" }
        if (symbols > text.length * 0.25) return GuardResult.Blocked(Reason.SUSPICIOUS)
        return GuardResult.Ok(text)
    }
}
