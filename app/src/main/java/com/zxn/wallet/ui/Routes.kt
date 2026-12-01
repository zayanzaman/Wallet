package com.zxn.wallet.ui

import com.zxn.wallet.domain.model.TransactionType

object Routes {
    const val TRANSACTION = "transaction?id={id}"
    fun transaction(id: Long = -1) = "transaction?id=$id"

    const val ACCOUNTS = "accounts"
    const val ACCOUNT = "account?id={id}"
    fun account(id: Long = -1) = "account?id=$id"

    const val RECURRING = "recurring"
    const val RECURRING_EDIT = "recurring_edit?id={id}"
    fun recurringEdit(id: Long = -1) = "recurring_edit?id=$id"

    const val BUDGETS = "budgets"
    const val SETTINGS = "settings"
    const val AI_SETTINGS = "ai_settings"

    const val NOTE = "note?id={id}&checklist={checklist}"
    fun note(id: Long = -1, checklist: Boolean = false) = "note?id=$id&checklist=$checklist"

    const val CATEGORIES = "categories"
    const val CATEGORY = "category?id={id}&type={type}"
    fun category(id: Long = -1, type: TransactionType = TransactionType.EXPENSE) = "category?id=$id&type=${type.name}"
}
