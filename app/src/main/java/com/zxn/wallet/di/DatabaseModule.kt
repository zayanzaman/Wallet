package com.zxn.wallet.di

import android.content.Context
import androidx.room.Room
import com.zxn.wallet.data.local.SeedCallback
import com.zxn.wallet.data.local.WalletDatabase
import com.zxn.wallet.data.local.dao.AccountDao
import com.zxn.wallet.data.local.dao.CategoryDao
import com.zxn.wallet.data.local.dao.RecurringRuleDao
import com.zxn.wallet.data.local.dao.TransactionDao
import com.zxn.wallet.util.defaultCurrencyCode
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun provideDatabase(@ApplicationContext context: Context): WalletDatabase =
        Room.databaseBuilder(context, WalletDatabase::class.java, WalletDatabase.NAME)
            .addMigrations(*WalletDatabase.ALL_MIGRATIONS)
            .addCallback(SeedCallback(defaultCurrencyCode()))
            .build()

    @Provides fun accountDao(db: WalletDatabase): AccountDao = db.accountDao()
    @Provides fun categoryDao(db: WalletDatabase): CategoryDao = db.categoryDao()
    @Provides fun transactionDao(db: WalletDatabase): TransactionDao = db.transactionDao()
    @Provides fun recurringRuleDao(db: WalletDatabase): RecurringRuleDao = db.recurringRuleDao()
    @Provides fun noteDao(db: WalletDatabase): com.zxn.wallet.data.local.dao.NoteDao = db.noteDao()
    @Provides fun budgetDao(db: WalletDatabase): com.zxn.wallet.data.local.dao.BudgetDao = db.budgetDao()
}
