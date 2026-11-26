package com.pawdiary.app.ui.album

import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.Moment
import com.pawdiary.app.data.Mood
import com.pawdiary.app.ui.common.AddFab
import com.pawdiary.app.ui.common.ChipSelector
import com.pawdiary.app.ui.common.DateField
import com.pawdiary.app.ui.common.EditorDialog
import com.pawdiary.app.ui.common.EmptyState
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.currentDogState
import com.pawdiary.app.ui.common.forDog
import com.pawdiary.app.ui.common.friendlyDate
import com.pawdiary.app.ui.common.listPadding
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.toState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import kotlin.math.roundToInt

/** 每条瞬间最多放几张照片 / 几段视频（合计） */
private const val MAX_ITEMS = 9

/** 正在压缩第 [current] 段视频（共 [total] 段），当前这段完成了 [progress]（0～1） */
data class VideoProgress(val current: Int, val total: Int, val progress: Float)

class AlbumViewModel(private val app: PawApp) : ViewModel() {
    private val dog = app.currentDogState(viewModelScope)
    val moments = app.currentDog().forDog(emptyList()) { app.db.momentDao().observe(it) }.toState(viewModelScope, emptyList())

    var videoProgress by mutableStateOf<VideoProgress?>(null)
        private set
    var message by mutableStateOf<String?>(null)
    private var saveJob: Job? = null

    fun newMoment(): Moment? = dog.value?.let { Moment(dogId = it.id, date = LocalDate.now()) }

    /** [edited].photos 是保留下来的老照片 / 视频，[newMedia] 是这次新选的 */
    fun save(initial: Moment, edited: Moment, newMedia: List<Uri>) {
        saveJob = viewModelScope.launch {
            val imported = mutableListOf<String>()
            val videoCount = newMedia.count { app.photos.isVideo(it) }
            var videoIndex = 0
            try {
                for (uri in newMedia) {
                    val name = if (app.photos.isVideo(uri)) {
                        videoIndex++
                        videoProgress = VideoProgress(videoIndex, videoCount, 0f)
                        app.photos.importVideo(uri) { p -> videoProgress = VideoProgress(videoIndex, videoCount, p) }
                    } else {
                        app.photos.import(uri)
                    }
                    name?.let(imported::add)
                }
                app.db.momentDao().upsert(edited.copy(photos = edited.photos + imported))
                app.photos.delete(initial.photos - edited.photos.toSet())
                if (imported.size < newMedia.size) message = "有 ${newMedia.size - imported.size} 个文件没能保存，可能已被删除或格式不支持。"
            } catch (e: CancellationException) {
                // 用户取消：已经处理好的文件也删掉，这条瞬间不保存
                withContext(NonCancellable) { app.photos.delete(imported) }
                message = "已取消，这条瞬间没有保存。"
                throw e
            } finally {
                videoProgress = null
            }
        }
    }

    fun cancelSave() {
        saveJob?.cancel()
    }

    fun delete(moment: Moment) = viewModelScope.launch {
        app.db.momentDao().delete(moment)
        app.photos.delete(moment.photos)
    }
}

/** 照片 / 视频可能是 App 里已存的（文件名），也可能是刚从相册选的（Uri） */
@Composable
private fun photoModel(item: Any): Any {
    val app = LocalContext.current.applicationContext as PawApp
    return if (item is String) app.photos.file(item) else item
}

@Composable
private fun rememberIsVideo(item: Any): Boolean {
    val app = LocalContext.current.applicationContext as PawApp
    return remember(item) {
        when (item) {
            is String -> app.photos.isVideo(item)
            is Uri -> app.photos.isVideo(item)
            else -> false
        }
    }
}

@Composable
fun AlbumScreen() {
    val vm = pawViewModel { AlbumViewModel(it) }
    val moments by vm.moments.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Moment?>(null) }
    var viewing by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    val app = LocalContext.current.applicationContext as PawApp

    PawScaffold(
        title = "成长相册",
        floatingActionButton = { AddFab("记录瞬间") { editing = vm.newMoment() } },
    ) { padding ->
        if (moments.isEmpty()) {
            EmptyState("📸", "记录和狗狗的每一个美好瞬间\n可以配上照片、视频和心情", Modifier.padding(padding))
        } else {
            LazyColumn(contentPadding = listPadding(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    val all = moments.flatMap { it.photos }
                    val videos = all.count(app.photos::isVideo)
                    Text(
                        "共 ${moments.size} 个瞬间 · ${all.size - videos} 张照片" + if (videos > 0) " · $videos 段视频" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
                items(moments, key = { it.id }) { moment ->
                    MomentCard(
                        moment,
                        onClick = { editing = moment },
                        onPhotoClick = { index -> viewing = moment.photos to index },
                    )
                }
            }
        }
    }

    editing?.let { moment ->
        MomentEditor(
            initial = moment,
            onDismiss = { editing = null },
            onSave = { edited, newMedia -> vm.save(moment, edited, newMedia); editing = null },
            onDelete = if (moment.id != 0L) ({ vm.delete(moment); editing = null }) else null,
        )
    }
    viewing?.let { (items, index) -> MediaViewer(items, index, onDismiss = { viewing = null }) }
    vm.videoProgress?.let { VideoProgressDialog(it, onCancel = vm::cancelSave) }
    vm.message?.let { text ->
        AlertDialog(
            onDismissRequest = { vm.message = null },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { vm.message = null }) { Text("好的") } },
        )
    }
}

@Composable
private fun VideoProgressDialog(progress: VideoProgress, onCancel: () -> Unit) {
    // 处理期间不让屏幕自动熄灭
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    AlertDialog(
        onDismissRequest = {},
        title = { Text("正在压缩视频") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val which = if (progress.total > 1) "第 ${progress.current} / ${progress.total} 段 · " else ""
                Text("$which${(progress.progress * 100).roundToInt()}%")
                LinearProgressIndicator(
                    progress = { progress.progress },
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "视频越长需要的时间越久，处理完之前请不要退出 App。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onCancel) { Text("取消") } },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    )
}

@Composable
private fun MomentCard(moment: Moment, onClick: () -> Unit, onPhotoClick: (Int) -> Unit) {
    PawCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(friendlyDate(moment.date), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("${moment.mood.emoji} ${moment.mood.label}", style = MaterialTheme.typography.bodyMedium)
            }
            if (moment.text.isNotBlank()) Text(moment.text, style = MaterialTheme.typography.bodyLarge)
            if (moment.photos.isNotEmpty()) PhotoGrid(moment.photos, onPhotoClick)
        }
    }
}

/** 照片或视频封面，视频会在中间叠一个播放标记 */
@Composable
private fun MediaImage(item: Any, modifier: Modifier, badgeSize: Dp = 36.dp) {
    Box(modifier) {
        AsyncImage(
            model = photoModel(item),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (rememberIsVideo(item)) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "视频", tint = Color.White, modifier = Modifier.size(badgeSize * 0.65f))
            }
        }
    }
}

/** 1 个显示大图，多个按九宫格排 */
@Composable
private fun PhotoGrid(photos: List<String>, onPhotoClick: (Int) -> Unit) {
    if (photos.size == 1) {
        MediaImage(
            photos[0],
            Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onPhotoClick(0) },
            badgeSize = 52.dp,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        photos.chunked(3).forEachIndexed { row, rowPhotos ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (col in 0 until 3) {
                    val photo = rowPhotos.getOrNull(col)
                    if (photo == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        MediaImage(
                            photo,
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onPhotoClick(row * 3 + col) },
                        )
                    }
                }
            }
        }
    }
}

/** 全屏看照片 / 播放视频，左右滑动切换；点照片关闭 */
@Composable
private fun MediaViewer(items: List<String>, startIndex: Int, onDismiss: () -> Unit) {
    // 铺满整个屏幕（包括状态栏和底部导航条下面）
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // 让弹窗窗口从屏幕最顶端开始画，盖住状态栏
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
                if (Build.VERSION.SDK_INT >= 28) {
                    // 有刘海 / 挖孔的屏幕，也画到刘海两边
                    window.attributes = window.attributes.apply {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
            }
        }
        val app = LocalContext.current.applicationContext as PawApp
        val pager = rememberPagerState(initialPage = startIndex) { items.size }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                val item = items[page]
                if (app.photos.isVideo(item)) {
                    VideoPage(app.photos.file(item), active = pager.settledPage == page)
                } else {
                    AsyncImage(
                        model = photoModel(item),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(onClick = onDismiss),
                    )
                }
            }
            // 页码放在顶部，免得挡住视频底部的进度条
            if (items.size > 1) {
                Text(
                    "${pager.currentPage + 1} / ${items.size}",
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 20.dp),
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(8.dp),
            ) {
                Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Color.White)
            }
        }
    }
}

/** 一段视频：滑到这一页时自动播放，滑走就暂停，带播放 / 暂停和进度条 */
@OptIn(UnstableApi::class)
@Composable
private fun VideoPage(file: File, active: Boolean) {
    val context = LocalContext.current
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(active) { player.playWhenReady = active }
    AndroidView(
        factory = {
            PlayerView(it).apply {
                this.player = player
                keepScreenOn = true
                setShowNextButton(false)
                setShowPreviousButton(false)
                setShowFastForwardButton(false)
                setShowRewindButton(false)
            }
        },
        // 这种全屏窗口拿不到系统栏高度，上下留出空间，免得播放控制条被挡住
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 64.dp, bottom = 40.dp),
    )
}

@Composable
private fun MomentEditor(
    initial: Moment,
    onDismiss: () -> Unit,
    onSave: (Moment, List<Uri>) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var date by remember { mutableStateOf(initial.date) }
    var mood by remember { mutableStateOf(initial.mood) }
    var text by remember { mutableStateOf(initial.text) }
    var kept by remember { mutableStateOf(initial.photos) }
    var added by remember { mutableStateOf(listOf<Uri>()) }
    val remaining = MAX_ITEMS - kept.size - added.size

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_ITEMS)) { uris ->
        added = (added + uris).distinct().take(MAX_ITEMS - kept.size)
    }

    EditorDialog(
        title = if (initial.id == 0L) "记录瞬间" else "编辑瞬间",
        onDismiss = onDismiss,
        onDelete = onDelete,
        saveEnabled = text.isNotBlank() || kept.isNotEmpty() || added.isNotEmpty(),
        onSave = { onSave(initial.copy(date = date, mood = mood, text = text.trim(), photos = kept), added) },
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            kept.forEach { name -> Thumbnail(name, onRemove = { kept = kept - name }) }
            added.forEach { uri -> Thumbnail(uri, onRemove = { added = added - uri }) }
            if (remaining > 0) {
                Box(
                    Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "添加照片或视频", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        ChipSelector(Mood.entries, mood, { "${it.emoji} ${it.label}" }, { mood = it })
        DateField("日期", date, { it?.let { d -> date = d } })
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("今天发生了什么？") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Thumbnail(item: Any, onRemove: () -> Unit) {
    Box(Modifier.size(72.dp)) {
        MediaImage(
            item,
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp)),
            badgeSize = 26.dp,
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Close, contentDescription = "移除", tint = Color.White, modifier = Modifier.size(14.dp))
        }
    }
}
