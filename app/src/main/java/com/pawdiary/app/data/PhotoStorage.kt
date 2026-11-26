package com.pawdiary.app.data

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * 照片存放处。从相册选的照片会复制一份到 App 自己的目录，
 * 这样即使手机相册里删了原图，App 里的记录也还在。
 */
class PhotoStorage(private val context: Context) {
    val dir = File(context.filesDir, "photos").apply { mkdirs() }

    fun file(name: String): File = File(dir, name)

    /** 复制一张照片进来，返回保存后的文件名；失败返回 null */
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

    suspend fun delete(names: Collection<String>) = withContext(Dispatchers.IO) {
        names.forEach { File(dir, it).delete() }
    }
}
