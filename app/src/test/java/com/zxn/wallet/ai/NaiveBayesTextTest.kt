package com.zxn.wallet.ai

import com.zxn.wallet.ai.suggest.NaiveBayesText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NaiveBayesTextTest {
    @Test fun learns_from_examples_and_handles_prefixes() {
        val nb = NaiveBayesText<Long>()
        repeat(3) { nb.add("starbucks latte", 1L) }
        repeat(3) { nb.add("uber ride home", 2L) }
        assertEquals(1L, nb.predict("starbucks", 1).first().first)
        assertEquals(2L, nb.predict("Uber trip", 1).first().first)
        assertEquals(1L, nb.predict("starbuck", 1).first().first)   // prefix token
    }

    @Test fun unknown_text_gives_no_suggestion() {
        val nb = NaiveBayesText<Long>()
        nb.add("rent", 1L)
        assertTrue(nb.predict("zzzz qqqq").isEmpty())
    }
}
