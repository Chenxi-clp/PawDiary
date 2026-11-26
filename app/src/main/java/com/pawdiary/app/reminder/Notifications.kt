package com.pawdiary.app.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pawdiary.app.MainActivity
import com.pawdiary.app.R
import com.pawdiary.app.data.Reminder
import com.pawdiary.app.ui.common.dueText
import java.time.LocalDate

object Notifications {
    private const val CHANNEL_ID = "reminders"
    private const val NOTIFICATION_ID = 1

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "待办提醒", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "疫苗、驱虫等到期提醒"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun showReminders(context: Context, reminders: List<Reminder>, today: LocalDate) {
        if (reminders.isEmpty()) return
        val lines = reminders.map { "${it.title}（${dueText(it.dueDate, today)}）" }
        show(
            context,
            builder(context)
                .setContentTitle("有 ${reminders.size} 件狗狗待办")
                .setContentText(lines.first())
                .setStyle(NotificationCompat.InboxStyle().also { style -> lines.forEach(style::addLine) }),
        )
    }

    fun showTest(context: Context) {
        show(
            context,
            builder(context)
                .setContentTitle("通知功能正常 🐾")
                .setContentText("有待办到期时，每天上午 9 点左右会这样提醒你"),
        )
    }

    private fun builder(context: Context): NotificationCompat.Builder {
        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openApp)
            .setAutoCancel(true)
    }

    @SuppressLint("MissingPermission")
    private fun show(context: Context, builder: NotificationCompat.Builder) {
        if (!canNotify(context)) return
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
    }

    /** 打开系统里本 App 的通知设置页 */
    fun openSettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
