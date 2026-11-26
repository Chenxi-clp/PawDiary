package com.pawdiary.app.ui.album

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.AlbumImporter
import com.pawdiary.app.data.AlbumItem
import com.pawdiary.app.data.AlbumItemType
import com.pawdiary.app.data.Dog
import com.pawdiary.app.ui.common.DogAvatar
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.currentDogState
import com.pawdiary.app.ui.common.forDog
import com.pawdiary.app.ui.common.friendlyDate
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.toState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.YearMonth
import kotlin.math.roundToInt

/** 顶部的分类：全部 / 照片 / 实况 / 视频 */
enum class AlbumFilter(val label: String, val emoji: String, val types: Set<AlbumItemType>) {
    ALL("全部", "🐾", AlbumItemType.entries.toSet()),
    PHOTO("照片", "📷", setOf(AlbumItemType.PHOTO)),
    LIVE("实况", "✨", setOf(AlbumItemType.LIVE)),
    VIDEO("视频", "🎬", setOf(AlbumItemType.VIDEO)),
}

/** 网格的缩放档位：双指捏合在三档之间切换 */
enum class GridLevel(val columns: Int, val byMonth: Boolean) {
    LARGE(3, false),
    DAY(4, false),
    MONTH(7, true),
}

/** 导入进度：第 [current] 个（共 [total] 个）；正在压缩视频时 [videoProgress] 是 0～1 */
data class ImportProgress(val current: Int, val total: Int, val videoProgress: Float?)

class AlbumViewModel(private val app: PawApp) : ViewModel() {
    val dog = app.currentDogState(viewModelScope)
    val items = app.currentDog().forDog(emptyList()) { app.db.albumDao().observe(it) }.toState(viewModelScope, emptyList())

    var importProgress by mutableStateOf<ImportProgress?>(null)
        private set
    var message by mutableStateOf<String?>(null)
    private var importJob: Job? = null

    fun import(uris: List<Uri>) {
        val dogId = dog.value?.id ?: return
        if (uris.isEmpty()) return
        importJob = viewModelScope.launch {
            var done = 0
            var failed = 0
            try {
                uris.forEachIndexed { index, uri ->
                    importProgress = ImportProgress(index + 1, uris.size, null)
                    val item = AlbumImporter.import(app, dogId, uri) { p -> importProgress = ImportProgress(index + 1, uris.size, p) }
                    if (item == null) failed++ else done++
                }
                if (failed > 0) message = "导入了 $done 个，有 $failed 个没能导入，可能已被删除或格式不支持。"
            } catch (e: CancellationException) {
                message = "已导入 $done 个，剩下的已取消。"
                throw e
            } finally {
                importProgress = null
            }
        }
    }

    fun cancelImport() {
        importJob?.cancel()
    }

    fun delete(items: List<AlbumItem>) = viewModelScope.launch {
        app.db.albumDao().delete(items)
        app.photos.delete(items.flatMap { listOfNotNull(it.file, it.motionFile) })
    }
}

@Composable
fun AlbumScreen(onOpenCompare: () -> Unit) {
    val vm = pawViewModel { AlbumViewModel(it) }
    val all by vm.items.collectAsStateWithLifecycle()
    val dog by vm.dog.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(AlbumFilter.ALL) }
    var level by rememberSaveable { mutableStateOf(GridLevel.DAY) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var viewingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmDelete by remember { mutableStateOf<List<AlbumItem>?>(null) }
    val selecting = selected.isNotEmpty()

    val shown = remember(all, filter) { all.filter { it.type in filter.types } }
    val counts = remember(all) { all.groupingBy { it.type }.eachCount() }
    val groups = remember(shown, level) {
        if (level.byMonth) shown.groupBy { YearMonth.from(it.takenAt) }.map { (month, list) -> "m$month" to (monthTitle(month) to list) }
        else shown.groupBy { it.takenAt.toLocalDate() }.map { (day, list) -> "d$day" to (friendlyDate(day) to list) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris -> vm.import(uris) }
    BackHandler(enabled = selecting) { selected = emptySet() }

    PawScaffold(
        title = if (selecting) "已选 ${selected.size} 项" else "相册",
        onBack = if (selecting) ({ selected = emptySet() }) else null,
        actions = {
            if (selecting) {
                IconButton(onClick = { selected = if (selected.size == shown.size) emptySet() else shown.map { it.id }.toSet() }) {
                    Icon(Icons.Filled.SelectAll, contentDescription = "全选")
                }
                IconButton(onClick = { confirmDelete = shown.filter { it.id in selected } }) {
                    Icon(Icons.Filled.Delete, contentDescription = "删除")
                }
            } else {
                TextButton(onClick = onOpenCompare) { Text("🔍 那时和现在") }
            }
        },
        floatingActionButton = {
            if (!selecting) {
                ExtendedFloatingActionButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    icon = { Icon(Icons.Filled.AddAPhoto, contentDescription = null) },
                    text = { Text("添加") },
                )
            }
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(level.columns),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = padding.calculateTopPadding() + 4.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .fillMaxSize()
                .pinchToZoom(
                    onZoomIn = { level = GridLevel.entries.getOrElse(level.ordinal - 1) { level } },
                    onZoomOut = { level = GridLevel.entries.getOrElse(level.ordinal + 1) { level } },
                ),
        ) {
            val fullWidth: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
            item(key = "cover", span = fullWidth) { AlbumCover(dog, counts) }
            item(key = "filters", span = fullWidth) {
                FilterBar(filter, counts, all.size, level, onFilter = { filter = it; selected = emptySet() }, onLevel = { level = it })
            }
            if (shown.isEmpty()) {
                item(key = "empty", span = fullWidth) { EmptyAlbum(filter, dog?.name ?: "狗狗") }
            }
            groups.forEach { (key, group) ->
                val (title, list) = group
                item(key = key, span = fullWidth) { GroupHeader(title, list.size, level.byMonth) }
                items(list, key = { it.id }) { item ->
                    Thumbnail(
                        item = item,
                        compact = level == GridLevel.MONTH,
                        selecting = selecting,
                        isSelected = item.id in selected,
                        onClick = {
                            if (selecting) selected = if (item.id in selected) selected - item.id else selected + item.id
                            else viewingId = item.id
                        },
                        onLongClick = { selected = selected + item.id },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    viewingId?.let { id ->
        val index = shown.indexOfFirst { it.id == id }
        if (index < 0) {
            // 正在看的那张被删掉了（或者切了分类），关掉大图
            LaunchedEffect(id) { viewingId = null }
        } else {
            AlbumViewer(
                items = shown,
                startIndex = index,
                onDismiss = { viewingId = null },
                onDelete = { confirmDelete = listOf(it) },
            )
        }
    }
    confirmDelete?.let { list ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("删除 ${list.size} 个${if (list.all { it.type == AlbumItemType.VIDEO }) "视频" else "照片 / 视频"}？") },
            text = { Text("只会从汪汪日记里删除，手机相册里的原文件不受影响。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.delete(list)
                        selected = emptySet()
                        confirmDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("取消") } },
        )
    }
    vm.importProgress?.let { ImportProgressDialog(it, onCancel = vm::cancelImport) }
    vm.message?.let { text ->
        AlertDialog(
            onDismissRequest = { vm.message = null },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { vm.message = null }) { Text("好的") } },
        )
    }
}

private fun monthTitle(month: YearMonth): String = "${month.year}年${month.monthValue}月"

/** 双指捏合：张开放大缩略图，捏拢缩小（切到按月看） */
private fun Modifier.pinchToZoom(onZoomIn: () -> Unit, onZoomOut: () -> Unit): Modifier = composed {
    val zoomIn by rememberUpdatedState(onZoomIn)
    val zoomOut by rememberUpdatedState(onZoomOut)
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var zoom = 1f
            var fired = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) {
                    zoom *= event.calculateZoom()
                    // 两根手指时不让列表滚动
                    event.changes.forEach { it.consume() }
                    if (!fired && zoom > 1.2f) { zoomIn(); fired = true }
                    if (!fired && zoom < 0.83f) { zoomOut(); fired = true }
                }
            } while (event.changes.any { it.pressed })
        }
    }
}

/** 顶部的相册封面卡片 */
@Composable
private fun AlbumCover(dog: Dog?, counts: Map<AlbumItemType, Int>) {
    val total = counts.values.sum()
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.tertiaryContainer)))
            .padding(18.dp)
    ) {
        // 装饰用的小爪印
        Text("🐾", fontSize = 44.sp, modifier = Modifier.align(Alignment.TopEnd).rotate(18f).alpha(0.3f))
        Text("🐾", fontSize = 24.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 56.dp).rotate(-20f).alpha(0.22f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (dog != null) DogAvatar(dog, 60.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    "${dog?.name ?: "狗狗"} 的相册",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    if (total == 0) "还空空的，快放点照片进来吧 📸" else "收藏了 $total 个美好瞬间 💛",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
private fun FilterBar(
    filter: AlbumFilter,
    counts: Map<AlbumItemType, Int>,
    total: Int,
    level: GridLevel,
    onFilter: (AlbumFilter) -> Unit,
    onLevel: (GridLevel) -> Unit,
) {
    Column(Modifier.padding(bottom = 4.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AlbumFilter.entries) { f ->
                val count = if (f == AlbumFilter.ALL) total else f.types.sumOf { counts[it] ?: 0 }
                FilterChip(
                    selected = f == filter,
                    onClick = { onFilter(f) },
                    label = { Text("${f.emoji} ${f.label} $count") },
                    shape = RoundedCornerShape(50),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "双指捏合可以缩放",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            // 「日 / 月」切换
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(3.dp)
            ) {
                listOf("日" to GridLevel.DAY, "月" to GridLevel.MONTH).forEach { (label, target) ->
                    val on = level.byMonth == target.byMonth
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { if (!on) onLevel(target) }
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupHeader(title: String, count: Int, byMonth: Boolean) {
    Row(Modifier.padding(top = 14.dp, bottom = 6.dp, start = 2.dp), verticalAlignment = Alignment.Bottom) {
        Text(
            title,
            style = if (byMonth) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "  $count 个",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Thumbnail(
    item: AlbumItem,
    compact: Boolean,
    selecting: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val app = LocalContext.current.applicationContext as PawApp
    Box(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(if (compact) 3.dp else 8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        AsyncImage(
            model = remember(item.file) { app.photos.file(item.file) },
            contentDescription = item.type.label,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (isSelected) 0.6f else 1f),
        )
        when (item.type) {
            AlbumItemType.VIDEO -> {
                Row(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(horizontal = if (compact) 2.dp else 6.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (compact) 10.dp else 14.dp))
                    if (!compact) item.durationMs?.let { Text(formatDuration(it), color = Color.White, fontSize = 11.sp) }
                }
            }
            AlbumItemType.LIVE -> Icon(
                Icons.Filled.MotionPhotosOn,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .size(if (compact) 12.dp else 18.dp),
            )
            AlbumItemType.PHOTO -> Unit
        }
        if (selecting) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(if (compact) 14.dp else 22.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.25f))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) Icon(Icons.Filled.Check, contentDescription = "已选", tint = Color.White, modifier = Modifier.size(if (compact) 10.dp else 15.dp))
            }
        }
    }
}

@Composable
private fun EmptyAlbum(filter: AlbumFilter, dogName: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (filter == AlbumFilter.ALL) "🐶📸" else filter.emoji, fontSize = 56.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            when (filter) {
                AlbumFilter.ALL -> "$dogName 的相册还是空的"
                else -> "还没有${filter.label}"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            when (filter) {
                AlbumFilter.LIVE -> "用手机「动态照片」拍的照片，导入时会自动识别成实况"
                AlbumFilter.VIDEO -> "视频会自动压缩成 720p 保存，省空间"
                else -> "点右下角「添加」，把手机里$dogName 的照片、实况和视频放进来\n会按拍摄日期自动整理好"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ImportProgressDialog(progress: ImportProgress, onCancel: () -> Unit) {
    // 导入期间不让屏幕自动熄灭
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val overall = ((progress.current - 1) + (progress.videoProgress ?: 0f)) / progress.total
    AlertDialog(
        onDismissRequest = {},
        title = { Text("正在放进相册 🐾") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("第 ${progress.current} / ${progress.total} 个")
                LinearProgressIndicator(
                    progress = { overall },
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                    modifier = Modifier.fillMaxWidth(),
                )
                progress.videoProgress?.let {
                    Text(
                        "正在压缩视频 ${(it * 100).roundToInt()}%，视频越长需要越久，请不要退出 App",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onCancel) { Text("取消") } },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    )
}

fun formatDuration(ms: Long): String {
    val total = (ms / 1000.0).roundToInt()
    val h = total / 3600
    val m = total % 3600 / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
