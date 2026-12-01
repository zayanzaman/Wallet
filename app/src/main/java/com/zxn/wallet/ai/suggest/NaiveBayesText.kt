package com.zxn.wallet.ai.suggest

import com.zxn.wallet.ai.text.TextNormalizer
import kotlin.math.exp
import kotlin.math.ln

/**
 * Tiny multinomial Naive Bayes over word + word-prefix tokens. No training pipeline and no model file:
 * it is (re)built on the device from the user's own categorised transactions plus a few seed keywords.
 */
class NaiveBayesText<L : Any> {
    private val docWeight = HashMap<L, Double>()
    private val tokenCounts = HashMap<L, HashMap<String, Double>>()
    private val labelTotals = HashMap<L, Double>()
    private val vocab = HashSet<String>()
    private var totalDocs = 0.0

    fun add(text: String, label: L, weight: Double = 1.0) {
        val toks = tokens(text)
        if (toks.isEmpty()) return
        docWeight[label] = (docWeight[label] ?: 0.0) + weight
        totalDocs += weight
        val counts = tokenCounts.getOrPut(label) { HashMap() }
        for (t in toks) {
            counts[t] = (counts[t] ?: 0.0) + weight
            labelTotals[label] = (labelTotals[label] ?: 0.0) + weight
            vocab += t
        }
    }

    /** Probabilities (sum ≤ 1) for the best labels; empty when no token of [text] was ever seen. */
    fun predict(text: String, limit: Int = 3, minProbability: Double = 0.2): List<Pair<L, Double>> {
        val known = tokens(text).filter { it in vocab }
        if (known.isEmpty() || docWeight.isEmpty()) return emptyList()
        val alpha = 0.1
        val v = vocab.size.toDouble()
        val logs = docWeight.keys.associateWith { label ->
            var lp = ln((docWeight.getValue(label) + 1.0) / (totalDocs + docWeight.size))
            val counts = tokenCounts.getValue(label)
            val total = labelTotals[label] ?: 0.0
            for (t in known) lp += ln(((counts[t] ?: 0.0) + alpha) / (total + alpha * v))
            lp
        }
        val max = logs.values.max()
        val exps = logs.mapValues { exp(it.value - max) }
        val sum = exps.values.sum()
        return exps.map { it.key to it.value / sum }
            .filter { it.second >= minProbability }
            .sortedByDescending { it.second }
            .take(limit)
    }

    companion object {
        /** "starbucks coffee" -> [w:starbucks, p:star, w:coffee, p:coff]; prefixes tolerate plural/typo endings. */
        fun tokens(text: String): List<String> {
            val out = ArrayList<String>()
            for (w in TextNormalizer.words(text)) {
                if (w.length < 2 || w.all { it.isDigit() }) continue
                out += "w:$w"
                if (w.length >= 5) out += "p:${w.take(4)}"
            }
            return out
        }
    }
}
