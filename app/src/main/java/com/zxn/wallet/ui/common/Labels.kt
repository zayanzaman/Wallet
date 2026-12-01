package com.zxn.wallet.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.zxn.wallet.R
import com.zxn.wallet.domain.model.AccountType
import com.zxn.wallet.domain.model.Frequency
import com.zxn.wallet.domain.model.TransactionType

@Composable
fun TransactionType.label(): String = stringResource(
    when (this) {
        TransactionType.INCOME -> R.string.type_income
        TransactionType.EXPENSE -> R.string.type_expense
        TransactionType.TRANSFER -> R.string.type_transfer
    },
)

@Composable
fun AccountType.label(): String = stringResource(
    when (this) {
        AccountType.CASH -> R.string.account_type_cash
        AccountType.CARD -> R.string.account_type_card
        AccountType.BANK -> R.string.account_type_bank
        AccountType.TRANSIT -> R.string.account_type_transit
        AccountType.SAVINGS -> R.string.account_type_savings
        AccountType.OTHER -> R.string.account_type_other
    },
)

@Composable
fun Frequency.label(): String = stringResource(
    when (this) {
        Frequency.DAILY -> R.string.freq_daily
        Frequency.WEEKLY -> R.string.freq_weekly
        Frequency.MONTHLY -> R.string.freq_monthly
        Frequency.YEARLY -> R.string.freq_yearly
    },
)

/** "Every month", "Every 2 weeks"... */
@Composable
fun recurrenceLabel(f: Frequency, n: Int): String = pluralStringResource(
    when (f) {
        Frequency.DAILY -> R.plurals.every_day
        Frequency.WEEKLY -> R.plurals.every_week
        Frequency.MONTHLY -> R.plurals.every_month
        Frequency.YEARLY -> R.plurals.every_year
    },
    n, n,
)
