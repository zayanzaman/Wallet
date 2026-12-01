package com.zxn.wallet.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.zxn.wallet.data.local.dao.AccountDao
import com.zxn.wallet.data.local.dao.BudgetDao
import com.zxn.wallet.data.local.entity.BudgetEntity
import com.zxn.wallet.data.local.dao.CategoryDao
import com.zxn.wallet.data.local.dao.RecurringRuleDao
import com.zxn.wallet.data.local.dao.TransactionDao
import com.zxn.wallet.data.local.dao.NoteDao
import com.zxn.wallet.data.local.entity.NoteEntity
import com.zxn.wallet.data.local.entity.NoteItemEntity
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.local.entity.RecurringRuleEntity
import com.zxn.wallet.data.local.entity.TransactionEntity

@Database(
    entities = [AccountEntity::class, CategoryEntity::class, TransactionEntity::class, RecurringRuleEntity::class, BudgetEntity::class, NoteEntity::class, NoteItemEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class WalletDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun recurringRuleDao(): RecurringRuleDao
    abstract fun budgetDao(): BudgetDao
    abstract fun noteDao(): NoteDao

    companion object {
        const val NAME = "wallet.db"

        /** v1 -> v2: monthly budgets. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`categoryId` INTEGER, `limitMinor` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_budgets_categoryId` ON `budgets` (`categoryId`)")
            }
        }
    
        /** v2 -> v3: notes + checklist items. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, " +
                        "`body` TEXT NOT NULL, `isChecklist` INTEGER NOT NULL, `pinned` INTEGER NOT NULL, `colorArgb` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_updatedAt` ON `notes` (`updatedAt`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `note_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `noteId` INTEGER NOT NULL, " +
                        "`text` TEXT NOT NULL, `checked` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_items_noteId` ON `note_items` (`noteId`)")
            }
        }

        val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
    }
}
