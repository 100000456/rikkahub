package me.rerere.rikkahub.data.service

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import me.rerere.rikkahub.data.datastore.ProactiveMessageStore
import java.util.concurrent.TimeUnit

/**
 * 主动消息的 WorkManager 兜底：闹钟被系统压住时，JobScheduler 还能把它叫起来。
 */
class ProactiveMessageWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    companion object {
        private const val TAG = "ProactiveMessageWorker"
        private const val UNIQUE_WORK_NAME = "proactive_message_work"

        fun scheduleAt(context: Context, triggerAt: Long) {
            val delay = (triggerAt - System.currentTimeMillis()).coerceAtLeast(0L)
            val request = OneTimeWorkRequestBuilder<ProactiveMessageWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
            Log.d(TAG, "workmanager fallback in ${delay / 60000} min")
        }

        fun runNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<ProactiveMessageWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }

    override suspend fun doWork(): Result {
        val context = applicationContext
        val setting = ProactiveMessageStore.load(context)
        if (!setting.enabled) {
            Log.d(TAG, "disabled, skip")
            return Result.success()
        }
        return try {
            context.startForegroundService(
                Intent(context, ProactiveMessageTriggerService::class.java)
            )
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "failed to start trigger service from worker", e)
            Result.retry()
        }
    }
}
