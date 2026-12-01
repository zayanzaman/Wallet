package com.zxn.wallet.data.local

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

data class SeedCategory(val key: String, val name: String, val icon: String, val color: Long)

object DefaultData {
    val expense = listOf(
        SeedCategory("food", "Food & Drink", "restaurant", 0xFFE8590C),
        SeedCategory("groceries", "Groceries", "groceries", 0xFF2F9E44),
        SeedCategory("transport", "Transport", "transport", 0xFF1971C2),
        SeedCategory("shopping", "Shopping", "shopping", 0xFFAE3EC9),
        SeedCategory("bills", "Bills & Utilities", "bills", 0xFFF08C00),
        SeedCategory("rent", "Rent", "home", 0xFF495057),
        SeedCategory("health", "Health", "health", 0xFFE03131),
        SeedCategory("entertainment", "Entertainment", "entertainment", 0xFFD6336C),
        SeedCategory("education", "Education", "education", 0xFF0C8599),
        SeedCategory("travel", "Travel", "travel", 0xFF3B5BDB),
        SeedCategory("subscriptions", "Subscriptions", "subscriptions", 0xFF7048E8),
        SeedCategory("other_expense", "Other", "more", 0xFF868E96),
    )
    val income = listOf(
        SeedCategory("salary", "Salary", "salary", 0xFF2F9E44),
        SeedCategory("freelance", "Freelance", "work", 0xFF1971C2),
        SeedCategory("gifts", "Gifts", "gift", 0xFFD6336C),
        SeedCategory("investments", "Investments", "invest", 0xFF0C8599),
        SeedCategory("refunds", "Refunds", "refund", 0xFFF08C00),
        SeedCategory("other_income", "Other", "more", 0xFF868E96),
    )
}

/** Runs once when the DB file is first created: default categories + a "Cash" account. */
class SeedCallback(private val currencyCode: String) : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        db.beginTransaction()
        try {
            db.insert("accounts", SQLiteDatabase.CONFLICT_NONE, ContentValues().apply {
                put("name", "Cash")
                put("type", "CASH")
                put("currencyCode", currencyCode)
                put("initialBalanceMinor", 0L)
                put("colorArgb", 0xFF05944F.toInt())
                put("iconKey", "cash")
                put("includeInTotal", 1)
                put("isArchived", 0)
                put("sortOrder", 0)
                put("createdAt", System.currentTimeMillis())
            })
            fun insertAll(list: List<SeedCategory>, type: String) = list.forEachIndexed { i, c ->
                db.insert("categories", SQLiteDatabase.CONFLICT_NONE, ContentValues().apply {
                    put("name", c.name)
                    put("type", type)
                    put("iconKey", c.icon)
                    put("colorArgb", c.color.toInt())
                    put("defaultKey", c.key)
                    put("isArchived", 0)
                    put("sortOrder", i)
                })
            }
            insertAll(DefaultData.expense, "EXPENSE")
            insertAll(DefaultData.income, "INCOME")
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
