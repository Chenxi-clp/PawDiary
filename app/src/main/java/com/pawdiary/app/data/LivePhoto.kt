package com.pawdiary.app.data

import android.media.MediaMetadataRetriever
import java.io.File

/**
 * 实况（动态）照片：华为、小米、三星、谷歌等安卓手机拍的「动态照片」都是一个普通 .jpg，
 * 静态图后面直接拼接了一段 MP4 小视频（华为的视频头是 ftypmp42）。
 * 这里把那段 MP4 找出来单独存，照片只留静态图部分（画质不变）。
 */
object LivePhoto {
    // MP4 顶层可能出现的数据块类型；遇到不认识的就认为视频到此结束（华为后面还会跟一段算法描述数据）
    private val MP4_BOXES = setOf(
        "ftyp", "moov", "mdat", "free", "skip", "wide", "uuid", "meta", "udta", "pdin", "moof", "mfra", "sidx", "styp",
    )

    class Result(val durationMs: Long)

    /**
     * [photo] 是动态照片时：把视频写到 [videoOut]，并把 [photo] 截成纯静态图，返回视频时长。
     * 不是动态照片（或者视频坏了）就什么都不改，返回 null。
     */
    fun split(photo: File, videoOut: File): Result? {
        val bytes = photo.readBytes()
        // 只处理 JPEG（开头是 FF D8）
        if (bytes.size < 64 || bytes[0] != 0xFF.toByte() || bytes[1] != 0xD8.toByte()) return null
        val (start, end) = findMp4(bytes) ?: return null
        videoOut.writeBytes(bytes.copyOfRange(start, end))
        val duration = playableDurationMs(videoOut)
        if (duration == null) {
            videoOut.delete()
            return null
        }
        // 先写临时文件再替换，避免中途出错把照片弄坏
        val still = File(photo.path + ".still")
        still.writeBytes(bytes.copyOfRange(0, start))
        if (!still.renameTo(photo)) {
            still.delete()
            videoOut.delete()
            return null
        }
        return Result(duration)
    }

    /** 找到嵌在文件里的 MP4：返回它的起止位置 */
    private fun findMp4(bytes: ByteArray): Pair<Int, Int>? {
        var i = 4
        while (i + 12 <= bytes.size) {
            // 「ftyp」前面 4 个字节是这个数据块的长度，那里就是 MP4 的开头
            if (bytes[i] == 'f'.code.toByte() && bytes[i + 1] == 't'.code.toByte() &&
                bytes[i + 2] == 'y'.code.toByte() && bytes[i + 3] == 'p'.code.toByte()
            ) {
                val start = i - 4
                mp4End(bytes, start)?.let { return start to it }
            }
            i++
        }
        return null
    }

    /** 从 [start] 开始一块一块地走 MP4 的数据块，必须同时有 moov（索引）和 mdat（画面数据）才算有效 */
    private fun mp4End(bytes: ByteArray, start: Int): Int? {
        var pos = start
        var hasMoov = false
        var hasMdat = false
        while (pos + 8 <= bytes.size) {
            var size = readUInt32(bytes, pos)
            val type = String(bytes, pos + 4, 4, Charsets.ISO_8859_1)
            if (type !in MP4_BOXES) break
            if (pos == start && (type != "ftyp" || size !in 8L..512L)) return null
            if (size == 1L) {
                if (pos + 16 > bytes.size) break
                size = readUInt64(bytes, pos + 8)
            } else if (size == 0L) {
                size = (bytes.size - pos).toLong()
            }
            if (size < 8 || pos + size > bytes.size) break
            if (type == "moov") hasMoov = true
            if (type == "mdat") hasMdat = true
            pos += size.toInt()
        }
        return if (hasMoov && hasMdat) pos else null
    }

    private fun playableDurationMs(video: File): Long? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(video.path)
            if (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) != "yes") return null
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.takeIf { it > 0 }
        } catch (e: Exception) {
            null
        } finally {
            retriever.release()
        }
    }

    private fun readUInt32(b: ByteArray, at: Int): Long =
        ((b[at].toLong() and 0xFF) shl 24) or ((b[at + 1].toLong() and 0xFF) shl 16) or
            ((b[at + 2].toLong() and 0xFF) shl 8) or (b[at + 3].toLong() and 0xFF)

    private fun readUInt64(b: ByteArray, at: Int): Long = (readUInt32(b, at) shl 32) or readUInt32(b, at + 4)
}
