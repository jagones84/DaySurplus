package com.daysurp.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.daysurp.app.data.CounterDataRepository
import com.daysurp.app.domain.nextSurplusRunDelayMs
import com.daysurp.app.domain.shouldApplyDailyIncrease
import com.daysurp.app.utils.AppLog
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class SurplusWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            runDailySurplus()
            scheduleNextRun()
            Result.success()
        } catch (t: Throwable) {
            AppLog.e("SurplusWorker", "Daily surplus run failed (attempt $runAttemptCount)", t)
            Result.retry()
        }
    }

    private suspend fun runDailySurplus() {
        val repository = CounterDataRepository(applicationContext)
        val now = System.currentTimeMillis()

        // Idempotency guard: if a snapshot already exists for today the chain
        // was interrupted and restarted; applying the increase again would
        // double-count today's surplus.
        val lastSnapshotDate = repository.dailySnapshots.first().maxOfOrNull { it.date }
        if (!shouldApplyDailyIncrease(lastSnapshotDate, now)) {
            AppLog.i("SurplusWorker", "Snapshot already present for today, skipping increase")
            return
        }

        val dailyIncrease = repository.dailyIncrease.first()

        // The running total and the snapshot are written in a single DataStore
        // edit, so an interrupted run can never leave an applied increase
        // without the snapshot that guards it against a second application.
        val newTotal = repository.applyDailySurplus(dailyIncrease, now)
        AppLog.i("SurplusWorker", "Daily surplus applied: +$dailyIncrease, total=$newTotal")
    }

    private fun scheduleNextRun() {
        val delayMs = nextSurplusRunDelayMs(System.currentTimeMillis())
        val nextWorkRequest = OneTimeWorkRequestBuilder<SurplusWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(applicationContext).enqueueUniqueWork(
            "SurplusWorkerChain",
            ExistingWorkPolicy.REPLACE,
            nextWorkRequest
        )
        AppLog.i("SurplusWorker", "Next run scheduled in ${delayMs / 60000} minutes")
    }
}
