package com.pawdiary.app.data

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * 照片和视频的存放处。从相册选的照片会复制一份到 App 自己的目录，
 * 这样即使手机相册里删了原图，App 里的记录也还在。视频会先压缩再存。
 * （目录名沿用 photos，视频也放在这里，靠扩展名区分）
 */
class PhotoStorage(private val context: Context) {
    val dir = File(context.filesDir, "photos").apply { mkdirs() }

    fun file(name: String): File = File(dir, name)

    fun isVideo(name: String): Boolean = mimeTypeOf(name.substringAfterLast('.', "")).startsWith("video/")

    fun isVideo(uri: Uri): Boolean = context.contentResolver.getType(uri)?.startsWith("video/") == true

    /** 复制一张照片（或一段不用压缩的视频）进来，返回保存后的文件名；失败返回 null */
    suspend fun import(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(context.contentResolver.getType(uri)) ?: "jpg"
            val name = "${UUID.randomUUID()}.$ext"
            context.contentResolver.openInputStream(uri)!!.use { input ->
                File(dir, name).outputStream().use { input.copyTo(it) }
            }
            name
        }.getOrNull()
    }

    /**
     * 存一段视频：超过 720p 的先压缩；压缩不了（格式特殊等）就原样保存，保证视频不会丢。
     * [onProgress] 报告压缩进度 0～1。
     */
    suspend fun importVideo(uri: Uri, onProgress: (Float) -> Unit): String? {
        val temp = File(context.cacheDir, "video-${UUID.randomUUID()}.mp4")
        try {
            val compressed = VideoCompressor.compress(context, uri, temp, onProgress)
            if (!compressed) return import(uri)
            return withContext(Dispatchers.IO) {
                val name = "${UUID.randomUUID()}.mp4"
                if (temp.renameTo(File(dir, name))) name else null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return import(uri)
        } finally {
            withContext(Dispatchers.IO + NonCancellable) { temp.delete() }
        }
    }

    suspend fun delete(names: Collection<String>) = withContext(Dispatchers.IO) {
        names.forEach { File(dir, it).delete() }
    }

    private fun mimeTypeOf(ext: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase()) ?: ""
}
