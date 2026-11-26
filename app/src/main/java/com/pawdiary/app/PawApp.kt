package com.pawdiary.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.pawdiary.app.data.AppDatabase
import com.pawdiary.app.data.PhotoStorage
import com.pawdiary.app.reminder.Notifications
import com.pawdiary.app.reminder.ReminderWorker

/** 整个 App 共用的东西放在这里：数据库、照片存储、图片加载器 */
class PawApp : Application(), ImageLoaderFactory {
    val db: AppDatabase by lazy { AppDatabase.create(this) }
    val photos: PhotoStorage by lazy { PhotoStorage(this) }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannel(this)
        ReminderWorker.schedule(this)
    }

    // 让列表里的视频也能显示封面（取视频的第一帧）
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()
}
