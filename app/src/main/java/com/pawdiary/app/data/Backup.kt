package com.pawdiary.app.data

import android.content.Context
import android.net.Uri
import com.pawdiary.app.PawApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.Properties
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 备份与恢复：把数据库和全部照片打包成一个 zip 文件。
 * 包里的文件：backup.properties（版本信息）、pawdiary.db、photos/xxx.jpg（视频也在 photos/ 里）
 */
object Backup {
    private const val MANIFEST = "backup.properties"
    private const val PHOTOS = "photos/"
    private const val PREFS = "backup"
    private const val KEY_LAST = "last"

    class BackupException(message: String) : Exception(message)

    fun suggestedFileName(): String = "汪汪日记备份-${LocalDate.now()}.zip"

    fun lastBackupDate(context: Context): LocalDate? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LAST, null)?.let(LocalDate::parse)

    /** 导出到用户选的位置，返回打包的（照片数, 视频数） */
    suspend fun export(app: PawApp, target: Uri): Pair<Int, Int> = withContext(Dispatchers.IO) {
        // 先把还在日志里的改动写回数据库主文件，保证复制出来的是完整的
        app.db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        val photos = app.photos.dir.listFiles().orEmpty().filter { it.isFile }
        val output = app.contentResolver.openOutputStream(target) ?: throw BackupException("无法写入这个位置")
        ZipOutputStream(output.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write("app=pawdiary\nversion=$DB_VERSION\ndate=${LocalDate.now()}\n".toByteArray())
            zip.putFile(DB_NAME, app.getDatabasePath(DB_NAME))
            // 照片、视频本身已经是压缩过的格式，再压一遍只会白白变慢
            zip.setLevel(Deflater.NO_COMPRESSION)
            photos.forEach { zip.putFile(PHOTOS + it.name, it) }
        }
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_LAST, LocalDate.now().toString()).apply()
        val videos = photos.count { app.photos.isVideo(it.name) }
        (photos.size - videos) to videos
    }

    /**
     * 用备份替换现在的全部数据。成功后数据库已关闭，调用方必须重启 App。
     * 先完整解压到临时目录并检查无误，再替换，避免坏文件把现有数据弄丢。
     */
    suspend fun restore(app: PawApp, source: Uri) = withContext(Dispatchers.IO) {
        val tmp = File(app.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        try {
            val manifest = Properties()
            val input = app.contentResolver.openInputStream(source) ?: throw BackupException("无法读取这个文件")
            runCatching {
                ZipInputStream(input.buffered()).use { zip ->
                    generateSequence { zip.nextEntry }.forEach { entry ->
                        val name = entry.name
                        when {
                            name == MANIFEST -> manifest.load(zip)
                            name == DB_NAME -> File(tmp, DB_NAME).outputStream().use { zip.copyTo(it) }
                            isSafePhotoPath(name) -> File(tmp, name).apply { parentFile?.mkdirs() }.outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
            }.onFailure { throw BackupException("文件已损坏，或者不是备份文件") }

            if (manifest.getProperty("app") != "pawdiary" || !File(tmp, DB_NAME).exists()) {
                throw BackupException("这不是汪汪日记的备份文件")
            }
            val version = manifest.getProperty("version")?.toIntOrNull() ?: 0
            if (version > DB_VERSION) throw BackupException("这个备份来自更新版本的汪汪日记，请先升级 App")

            app.db.close()
            val dbFile = app.getDatabasePath(DB_NAME)
            listOf("", "-wal", "-shm", "-journal").forEach { File(dbFile.path + it).delete() }
            File(tmp, DB_NAME).copyTo(dbFile, overwrite = true)
            app.photos.dir.deleteRecursively()
            app.photos.dir.mkdirs()
            File(tmp, PHOTOS).listFiles().orEmpty().forEach { it.copyTo(File(app.photos.dir, it.name), overwrite = true) }
        } finally {
            tmp.deleteRecursively()
        }
    }

    // 只接受 photos/文件名 这种路径，防止恶意压缩包往别的目录写文件
    private fun isSafePhotoPath(name: String): Boolean {
        if (!name.startsWith(PHOTOS)) return false
        val file = name.removePrefix(PHOTOS)
        return file.isNotEmpty() && !file.contains('/') && !file.contains('\\') && file != "." && file != ".."
    }

    private fun ZipOutputStream.putFile(name: String, file: File) {
        putNextEntry(ZipEntry(name))
        file.inputStream().use { it.copyTo(this) }
        closeEntry()
    }
}
