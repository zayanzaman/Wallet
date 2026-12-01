package com.zxn.wallet

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zxn.wallet.data.local.WalletDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies that existing users keep their data when the notes tables are added (v2 -> v3). Needs app/schemas/2.json + 3.json. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val dbName = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), WalletDatabase::class.java)

    @Test
    fun migrate2To3_keepsTransactions() {
        helper.createDatabase(dbName, 2).apply {
            execSQL("INSERT INTO accounts (id, name, type, currencyCode, initialBalanceMinor, colorArgb, iconKey, includeInTotal, isArchived, sortOrder, createdAt) VALUES (1, 'Cash', 'CASH', 'USD', 0, 0, 'cash', 1, 0, 0, 0)")
            execSQL("INSERT INTO transactions (id, accountId, toAccountId, categoryId, type, amountMinor, timestamp, note, recurringRuleId, createdAt) VALUES (1, 1, NULL, NULL, 'EXPENSE', 250, 0, 'coffee', NULL, 0)")
            close()
        }
        helper.runMigrationsAndValidate(dbName, 3, true, WalletDatabase.MIGRATION_2_3).apply {
            query("SELECT COUNT(*) FROM transactions").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
            execSQL("INSERT INTO notes (title, body, isChecklist, pinned, colorArgb, createdAt, updatedAt) VALUES ('t', '', 1, 0, 0, 0, 0)")
            execSQL("INSERT INTO note_items (noteId, text, checked, position) VALUES (1, 'milk', 0, 0)")
            close()
        }
    }

    @Test
    fun openLatestWithAllMigrations() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        Room.databaseBuilder(ctx, WalletDatabase::class.java, dbName).addMigrations(*WalletDatabase.ALL_MIGRATIONS).build().apply {
            openHelper.writableDatabase
            close()
        }
    }
}
