package vn.hunglunna.banknoti

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

object WorkerScheduler {
    fun enqueue(context: Context, transactionId: String) {
        if (!SettingsStore.syncEnabled(context) || SettingsStore.isPaused(context)) return
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<SendTransactionWorker>()
            .setInputData(workDataOf(SendTransactionWorker.KEY_TRANSACTION_ID to transactionId))
            .addTag("banknoti-sync")
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "banknoti-send-$transactionId",
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun enqueuePending(context: Context, resetFailed: Boolean = false) {
        if (!SettingsStore.syncEnabled(context) || SettingsStore.isPaused(context)) return
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val dao = BankNotiDatabase.get(context).queueDao()
            if (resetFailed) dao.resetFailedToPending()
            val ids = dao.pendingIds()
            ids.forEach { enqueue(context, it) }
        }
    }
}
