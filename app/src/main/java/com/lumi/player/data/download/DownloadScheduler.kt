package com.lumi.player.data.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object DownloadScheduler {
    const val WORK_NAME = "lumi-download-queue"
    const val TAG = "lumi-download"

    fun start(context: Context, onlyWifi: Boolean = false, batteryCare: Boolean = false) {
        val constraintsBuilder = Constraints.Builder()
            .setRequiredNetworkType(
                if (onlyWifi) NetworkType.UNMETERED else NetworkType.CONNECTED,
            )
        if (batteryCare) {
            // Ahorro de batería: no arrancar descargas con batería baja.
            constraintsBuilder.setRequiresBatteryNotLow(true)
        }
        val constraints = constraintsBuilder.build()
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(androidx.work.BackoffPolicy.LINEAR, 15, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }
}
