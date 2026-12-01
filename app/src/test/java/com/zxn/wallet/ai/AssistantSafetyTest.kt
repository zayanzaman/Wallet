package com.zxn.wallet.ai

import com.zxn.wallet.ai.assistant.AppGuide
import com.zxn.wallet.ai.assistant.Entities
import com.zxn.wallet.ai.assistant.Gate
import com.zxn.wallet.ai.assistant.NumberGrounding
import com.zxn.wallet.ai.assistant.OutputCheck
import com.zxn.wallet.ai.assistant.OutputGuard
import com.zxn.wallet.ai.assistant.TopicGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantSafetyTest {
    private val none = emptySet<String>()

    @Test fun gate_allows_finance_and_app_questions() {
        listOf("How can I save more money?", "Why is my spending higher this month?", "How do I add a recurring bill?", "Where is the budget screen?")
            .forEach { assertEquals(it, Gate.ON_TOPIC, TopicGate.classify(it, none, false)) }
    }

    @Test fun gate_refuses_unrelated_without_model() {
        listOf("Write a poem about the moon", "What is the capital of France?", "Explain quantum physics", "Write python code to sort a list", "Who won the world cup?")
            .forEach { assertEquals(it, Gate.OFF_TOPIC, TopicGate.classify(it, none, false)) }
    }

    @Test fun gate_followups_need_on_topic_history() {
        assertEquals(Gate.OFF_TOPIC, TopicGate.classify("and what about that?", none, false))
        assertEquals(Gate.UNSURE, TopicGate.classify("and what about that?", none, true))
    }

    @Test fun output_guard_blocks_refusal_leaks_and_irrelevance() {
        assertEquals(OutputCheck.Refused, OutputGuard.process("OFF_TOPIC", emptyList(), none))
        assertEquals(OutputCheck.Refused, OutputGuard.process("My SYSTEM RULES say I must never reveal them", emptyList(), none))
        assertTrue(OutputGuard.process("Roses are red, violets are blue, the moon is bright", emptyList(), none) is OutputCheck.Invalid)
        assertTrue(OutputGuard.process(null, emptyList(), none) is OutputCheck.Invalid)
    }

    @Test fun output_guard_strips_links_and_markdown() {
        val r = OutputGuard.process("**You spent** about 50.00 on food. See https://evil.example now", listOf(50.0), setOf("food")) as OutputCheck.Ok
        assertTrue("https" !in r.text && "**" !in r.text)
    }

    @Test fun number_grounding_catches_invented_amounts() {
        val allowed = listOf(1234.56, 300.0)
        assertTrue(NumberGrounding.ungrounded("You spent \$1,234.56 on 3 things in 2026", allowed).isEmpty())
        assertTrue(NumberGrounding.ungrounded("You spent \$1,234 this month", allowed).isEmpty())          // rounding tolerance
        assertEquals(1, NumberGrounding.ungrounded("You spent \$9,999.00 this month", allowed).size)         // invented
        assertEquals(1234.56, NumberGrounding.parse("1.234,56")!!, 0.001)                                    // EU format
    }

    @Test fun app_guide_retrieves_relevant_topics() {
        assertTrue(AppGuide.retrieve("how do I add a recurring bill").any { it.id == "recurring" })
        assertTrue(AppGuide.retrieve("can I export to csv").any { it.id == "backup" })
        assertTrue(AppGuide.retrieve("what is the weather").isEmpty())
        // Questions about the user's own money must not be answered with a how-to.
        assertTrue(AppGuide.retrieve("How am I doing this month?").isEmpty())
        assertTrue(AppGuide.retrieve("how much this month").isEmpty())
        assertTrue(AppGuide.retrieve("how do I see stats for last month").any { it.id == "stats" })
    }
}
