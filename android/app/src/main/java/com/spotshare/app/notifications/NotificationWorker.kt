package com.spotshare.app.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.spotshare.app.SpotShareApp
import com.spotshare.app.data.remote.isUnavailable
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class NotificationWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as SpotShareApp).container
        container.session.loaded.first { it }
        if (container.session.session.value == null) return Result.success()

        return try {
            container.notificationRepository.fetchNew().forEach(container.notificationHelper::show)
            Result.success()
        } catch (e: Exception) {
            if (e.isUnavailable()) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val WORK_NAME = "notification_poll"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<NotificationWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request,
            )
        }
    }
}
