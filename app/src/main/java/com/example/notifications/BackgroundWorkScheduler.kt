package com.example.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object BackgroundWorkScheduler {

    private const val STRAVA_SYNC_WORK_NAME = "bikecare_strava_periodic_sync"
    private const val SEALANT_REMINDER_WORK_NAME = "bikecare_sealant_periodic_reminder"

    fun syncStravaWorker(context: Context, shouldRun: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!shouldRun) {
            workManager.cancelUniqueWork(STRAVA_SYNC_WORK_NAME)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<StravaBackgroundSyncWorker>(
            6, TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            STRAVA_SYNC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun syncSealantWorker(context: Context, shouldRun: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!shouldRun) {
            workManager.cancelUniqueWork(SEALANT_REMINDER_WORK_NAME)
            return
        }

        val request = PeriodicWorkRequestBuilder<SealantReminderWorker>(
            24, TimeUnit.HOURS
        ).build()

        workManager.enqueueUniquePeriodicWork(
            SEALANT_REMINDER_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelAll(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        workManager.cancelUniqueWork(STRAVA_SYNC_WORK_NAME)
        workManager.cancelUniqueWork(SEALANT_REMINDER_WORK_NAME)
    }
}
