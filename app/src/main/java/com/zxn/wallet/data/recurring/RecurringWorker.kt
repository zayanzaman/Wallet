package com.zxn.wallet.data.recurring

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.zxn.wallet.R
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.notifications.Notifications
import com.zxn.wallet.util.Money
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RecurringWorkerEntryPoint {
    fun engine(): RecurringEngine
}

/** Runs about once a day: generates due transactions and posts reminders. */
class RecurringWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val engine = EntryPointAccessors.fromApplication(applicationContext, RecurringWorkerEntryPoint::class.java).engine()
        val created = engine.runDue()
        if (created.isNotEmpty()) {
            Notifications.post(
                applicationContext, Notifications.ID_ADDED,
                applicationContext.resources.getQuantityString(R.plurals.notif_added, created.size, created.size),
                created.take(5).joinToString("\n") { describe(it) },
            )
        }
        val upcoming = engine.dueOn(LocalDate.now().plusDays(1))
        if (upcoming.isNotEmpty()) {
            Notifications.post(
                applicationContext, Notifications.ID_UPCOMING,
                applicationContext.getString(R.string.notif_upcoming_title),
                upcoming.take(5).joinToString("\n") { describe(it) },
            )
        }
        return Result.success()
    }

    private fun describe(i: DueItem): String {
        val sign = if (i.type == TransactionType.INCOME) "+" else "−"
        return "${i.name}  $sign${Money.format(i.amountMinor, i.currencyCode)}"
    }
}
