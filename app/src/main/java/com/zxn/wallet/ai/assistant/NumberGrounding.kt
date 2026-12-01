package com.zxn.wallet.ai.assistant

import kotlin.math.abs
import kotlin.math.max

/**
 * Anti-hallucination check: every "money-like" number in a model reply must exist (within rounding) in the
 * facts we gave it. Small whole numbers (<100: counts, days, percents) and years are not checked.
 */
object NumberGrounding {
    private val numberRegex = Regex("\\d+(?:[.,\\u00A0\\u202F]\\d+)*")

    fun extract(text: String): List<Double> = numberRegex.findAll(text).mapNotNull { parse(it.value) }.toList()

    fun parse(raw: String): Double? {
        val t = raw.replace("\u00A0", "").replace("\u202F", "")
        val dot = t.lastIndexOf('.')
        val comma = t.lastIndexOf(',')
        val normalized = when {
            dot >= 0 && comma >= 0 -> if (dot > comma) t.replace(",", "") else t.replace(".", "").replace(',', '.')
            comma >= 0 -> single(t, ',')
            dot >= 0 -> single(t, '.')
            else -> t
        }
        return normalized.toDoubleOrNull()
    }

    private fun single(t: String, sep: Char): String {
        val count = t.count { it == sep }
        val after = t.length - t.lastIndexOf(sep) - 1
        val thousands = count > 1 || (after == 3 && t.indexOf(sep) in 1..3 && t[0] != '0')
        return if (thousands) t.replace(sep.toString(), "") else t.replace(sep, '.')
    }

    private fun needsCheck(n: Double) = !(n % 1.0 == 0.0 && (n < 100 || n in 1900.0..2100.0))

    /** Numbers in [output] that are not backed by [allowed]. */
    fun ungrounded(output: String, allowed: Collection<Double>): List<Double> =
        extract(output).filter { n -> needsCheck(n) && allowed.none { a -> abs(abs(n) - abs(a)) <= max(1.0, 0.005 * abs(a)) } }
}
