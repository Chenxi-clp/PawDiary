package com.pawdiary.app

import android.app.Application
import com.pawdiary.app.data.AppDatabase
import com.pawdiary.app.data.PhotoStorage
import com.pawdiary.app.reminder.Notifications
import com.pawdiary.app.reminder.ReminderWorker

/** 整个 App 共用的东西放在这里：数据库、照片存储 */
class PawApp : Application() {
    val db: AppDatabase by lazy { AppDatabase.create(this) }
    val photos: PhotoStorage by lazy { PhotoStorage(this) }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannel(this)
        ReminderWorker.schedule(this)
    }
}
