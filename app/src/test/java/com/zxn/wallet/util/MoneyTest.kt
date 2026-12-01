package com.zxn.wallet.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test fun parse_basic() {
        assertEquals(1250L, Money.parseMinor("12.5", "USD"))
        assertEquals(1200L, Money.parseMinor("12.", "USD"))
        assertEquals(50L, Money.parseMinor(".5", "USD"))
        assertEquals(1000L, Money.parseMinor("1000", "JPY"))
    }
    @Test fun parse_invalid() {
        assertNull(Money.parseMinor("", "USD"))
        assertNull(Money.parseMinor(".", "USD"))
    }
    @Test fun toPlain_roundTrip() {
        assertEquals("12.5", Money.toPlain(1250, "USD"))
        assertEquals("1000", Money.toPlain(100000, "USD"))
        assertEquals("0", Money.toPlain(0, "USD"))
    }
}
