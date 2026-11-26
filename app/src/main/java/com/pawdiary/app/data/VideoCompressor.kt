package com.pawdiary.app.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 把视频压缩成 720p（短边 720 像素）的 MP4，码率 2.5Mbps，1 分钟约 20MB。
 * 用的是手机自带的硬件编码器，一般比视频本身的时长快得多。
 */
@OptIn(UnstableApi::class)
object VideoCompressor {
    private const val SHORT_SIDE = 720
    private const val VIDEO_BITRATE = 2_500_000

    /**
     * 压缩 [source] 写到 [output]。视频本来就不超过 720p 时不处理，返回 false（调用方原样复制即可）。
     * 压缩失败会抛出异常；取消协程会同时停止压缩。
     */
    suspend fun compress(context: Context, source: Uri, output: File, onProgress: (Float) -> Unit): Boolean {
        val (width, height) = withContext(Dispatchers.IO) { displaySize(context, source) } ?: return false
        val shortSide = min(width, height)
        if (shortSide <= SHORT_SIDE) return false
        val scale = SHORT_SIDE.toFloat() / shortSide
        val outWidth = even(width * scale)
        val outHeight = even(height * scale)

        // Transformer 只能在主线程上启动和查询
        withContext(Dispatchers.Main) {
            val done = CompletableDeferred<Unit>()
            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(
                    DefaultEncoderFactory.Builder(context)
                        .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(VIDEO_BITRATE).build())
                        .build()
                )
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        done.complete(Unit)
                    }

                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        done.completeExceptionally(exportException)
                    }
                })
                .build()
            val item = EditedMediaItem.Builder(MediaItem.fromUri(source))
                .setEffects(Effects(emptyList(), listOf(Presentation.createForWidthAndHeight(outWidth, outHeight, Presentation.LAYOUT_SCALE_TO_FIT))))
                .build()
            val composition = Composition.Builder(EditedMediaItemSequence(item))
                // 新手机拍的 HDR 视频转成普通画面，否则很多手机放不出来
                .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
                .build()
            transformer.start(composition, output.path)

            val poller = launch {
                val holder = ProgressHolder()
                while (isActive) {
                    if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress / 100f)
                    delay(300)
                }
            }
            try {
                done.await()
            } finally {
                poller.cancel()
                if (!done.isCompleted) transformer.cancel()
            }
        }
        return true
    }

    /** 画面实际显示的宽高（手机竖着拍的视频，文件里存的是横的，要按旋转角度换过来） */
    private fun displaySize(context: Context, uri: Uri): Pair<Int, Int>? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rotation % 180 == 0) w to h else h to w
        } catch (e: Exception) {
            null
        } finally {
            retriever.release()
        }
    }

    // 视频编码器要求宽高是偶数
    private fun even(value: Float): Int = (value / 2).roundToInt() * 2
}
