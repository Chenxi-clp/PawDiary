package com.pawdiary.app.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.pawdiary.app.PawApp
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** 每天上午 9 点左右检查一次：今天和明天到期的待办，发一条通知 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as PawApp
        val today = LocalDate.now()
        val due = app.db.reminderDao().pendingDueBy(today.plusDays(1))
        if (due.isEmpty() && inputData.getBoolean(KEY_TEST, false)) {
            Notifications.showTest(applicationContext)
        } else {
            Notifications.showReminders(applicationContext, due, today)
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "daily-reminders"
        private const val KEY_TEST = "test"

        /** 立刻按每日提醒的流程跑一遍；没有到期待办时也发一条，方便确认手机允许了通知 */
        fun testNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInputData(workDataOf(KEY_TEST to true))
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }

        fun schedule(context: Context) {
            val now = LocalDateTime.now()
            var firstRun = now.toLocalDate().atTime(9, 0)
            if (!firstRun.isAfter(now)) firstRun = firstRun.plusDays(1)
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(Duration.between(now, firstRun).toMinutes(), TimeUnit.MINUTES)
                .build()
            // KEEP：已经排好的任务不重复排
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
