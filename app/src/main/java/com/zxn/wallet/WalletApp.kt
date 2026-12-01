package com.zxn.wallet

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.zxn.wallet.data.recurring.RecurringWorker
import com.zxn.wallet.notifications.Notifications
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit

@HiltAndroidApp
class WalletApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "recurring-daily",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RecurringWorker>(1, TimeUnit.DAYS).build(),
        )
    }
}
