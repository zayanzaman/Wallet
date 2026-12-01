package com.zxn.wallet.ai.text

import java.text.Normalizer
import java.util.Locale

object TextNormalizer {
    private val control = Regex("\\p{Cc}")
    private val format = Regex("\\p{Cf}")        // zero-width, bidi overrides, etc.
    private val spaces = Regex("\\s+")
    private val wordRegex = Regex("[\\p{L}\\p{N}]+")

    /** NFKC (folds look-alike/full-width characters), strips invisible chars, collapses whitespace. */
    fun normalize(raw: String): String =
        Normalizer.normalize(raw, Normalizer.Form.NFKC)
            .replace(control, " ")
            .replace(format, "")
            .replace(spaces, " ")
            .trim()

    fun lower(s: String): String = s.lowercase(Locale.ROOT)

    fun words(s: String): List<String> = wordRegex.findAll(lower(s)).map { it.value }.toList()
}
