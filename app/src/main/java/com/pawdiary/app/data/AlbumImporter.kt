package com.pawdiary.app.data

import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.pawdiary.app.PawApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

/** 把从手机相册选的照片 / 视频导入 App 相册 */
object AlbumImporter {
    private val EXIF_TIME = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")
    private val VIDEO_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")

    /**
     * 导入一个文件并存进数据库，失败返回 null。
     * 视频会压缩（[onProgress] 报告 0～1 的进度），动态照片会自动拆成「静态图 + 小视频」。
     */
    suspend fun import(app: PawApp, dogId: Long, uri: Uri, onProgress: (Float) -> Unit): AlbumItem? {
        val photos = app.photos
        val item = if (photos.isVideo(uri)) {
            // 拍摄时间要从原视频里读，压缩后的文件里没有
            val takenAt = withContext(Dispatchers.IO) { videoTime(app, uri) ?: pickerTime(app, uri) } ?: LocalDateTime.now()
            val name = photos.importVideo(uri, onProgress) ?: return null
            AlbumItem(dogId = dogId, type = AlbumItemType.VIDEO, file = name, takenAt = takenAt, durationMs = videoDuration(photos.file(name)))
        } else {
            val name = photos.import(uri) ?: return null
            withContext(Dispatchers.IO) {
                val file = photos.file(name)
                val takenAt = photoTime(file) ?: pickerTime(app, uri) ?: LocalDateTime.now()
                val motionName = "${UUID.randomUUID()}.mp4"
                val live = runCatching { LivePhoto.split(file, photos.file(motionName)) }.getOrNull()
                if (live != null) {
                    AlbumItem(dogId = dogId, type = AlbumItemType.LIVE, file = name, motionFile = motionName, takenAt = takenAt, durationMs = live.durationMs)
                } else {
                    AlbumItem(dogId = dogId, type = AlbumItemType.PHOTO, file = name, takenAt = takenAt)
                }
            }
        }
        app.db.albumDao().insert(item)
        return item
    }

    /** 照片 EXIF 里的拍摄时间（手机拍的照片几乎都有） */
    private fun photoTime(file: File): LocalDateTime? = runCatching {
        val exif = ExifInterface(file.path)
        val text = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
        LocalDateTime.parse(text!!.trim(), EXIF_TIME)
    }.getOrNull()

    /** 视频里记录的拍摄时间（存的是世界时间，转成本地时间） */
    private fun videoTime(context: Context, uri: Uri): LocalDateTime? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val text = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE) ?: return null
            val utc = LocalDateTime.parse(text.take(15), VIDEO_TIME)
            // 没设置时间的视频会写成 1904 年之类，不能用
            if (utc.year < 2000) null else utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()
        } catch (e: Exception) {
            null
        } finally {
            retriever.release()
        }
    }

    /** 系统相册记录的拍摄时间；拿不到就用文件的修改时间 */
    private fun pickerTime(context: Context, uri: Uri): LocalDateTime? {
        fun query(column: String): Long? = runCatching {
            context.contentResolver.query(uri, arrayOf(column), null, null, null)?.use { c: Cursor ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
            }
        }.getOrNull()
        val millis = query(MediaStore.Images.ImageColumns.DATE_TAKEN)?.takeIf { it > 0 }
            ?: query(DocumentsContract.Document.COLUMN_LAST_MODIFIED)?.takeIf { it > 0 }
            ?: return null
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())
    }

    private fun videoDuration(file: File): Long? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (e: Exception) {
            null
        } finally {
            retriever.release()
        }
    }
}
