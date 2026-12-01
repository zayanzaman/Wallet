package com.zxn.wallet.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation
import com.zxn.wallet.domain.model.TransactionType

data class AccountWithBalance(
    @Embedded val account: AccountEntity,
    val balanceMinor: Long,
)

data class TransactionWithDetails(
    @Embedded val transaction: TransactionEntity,
    @Relation(parentColumn = "accountId", entityColumn = "id")
    val account: AccountEntity,
    @Relation(parentColumn = "toAccountId", entityColumn = "id", entity = AccountEntity::class)
    val toAccount: AccountEntity?,
    @Relation(parentColumn = "categoryId", entityColumn = "id", entity = CategoryEntity::class)
    val category: CategoryEntity?,
)

data class TrainingRow(val note: String, val categoryId: Long, val type: TransactionType)

data class TypeTotal(val type: TransactionType, val total: Long)
