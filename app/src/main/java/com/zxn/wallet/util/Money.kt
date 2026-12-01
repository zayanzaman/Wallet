package com.zxn.wallet.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * All money is stored as Long minor units (cents) – never Double.
 */
object Money {
    fun format(minor: Long, currencyCode: String, locale: Locale = Locale.getDefault()): String {
        val currency = runCatching { Currency.getInstance(currencyCode) }.getOrDefault(Currency.getInstance("USD"))
        val fmt = NumberFormat.getCurrencyInstance(locale).apply { this.currency = currency }
        return fmt.format(BigDecimal.valueOf(minor, currency.defaultFractionDigits))
    }
}

fun Money.fractionDigits(code: String): Int =
    runCatching { Currency.getInstance(code).defaultFractionDigits }.getOrDefault(2).coerceAtLeast(0)

fun Money.symbol(code: String, locale: Locale = Locale.getDefault()): String =
    runCatching { Currency.getInstance(code).getSymbol(locale) }.getOrDefault(code)

/** "12.5" -> 1250 (USD). Returns null for blank/invalid input. */
fun Money.parseMinor(text: String, code: String): Long? {
    if (text.isBlank() || text == ".") return null
    val digits = fractionDigits(code)
    return runCatching {
        BigDecimal(text).setScale(digits, RoundingMode.HALF_UP).movePointRight(digits).longValueExact()
    }.getOrNull()
}

/** 1250 -> "12.5" (plain, editable text). */
fun Money.toPlain(minor: Long, code: String): String =
    BigDecimal.valueOf(minor, fractionDigits(code)).stripTrailingZeros().toPlainString()

fun defaultCurrencyCode(): String =
    runCatching { Currency.getInstance(Locale.getDefault()).currencyCode }.getOrDefault("USD")
