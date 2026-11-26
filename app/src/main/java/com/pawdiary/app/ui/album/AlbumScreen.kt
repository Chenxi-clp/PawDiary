package com.pawdiary.app.ui.album

import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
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
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val MAX_PHOTOS = 9

class AlbumViewModel(private val app: PawApp) : ViewModel() {
    private val dog = app.currentDogState(viewModelScope)
    val moments = app.currentDog().forDog(emptyList()) { app.db.momentDao().observe(it) }.toState(viewModelScope, emptyList())

    fun newMoment(): Moment? = dog.value?.let { Moment(dogId = it.id, date = LocalDate.now()) }

    /** [edited].photos 是保留下来的老照片，[newPhotos] 是这次新选的 */
    fun save(initial: Moment, edited: Moment, newPhotos: List<Uri>) = viewModelScope.launch {
        val imported = newPhotos.mapNotNull { app.photos.import(it) }
        app.db.momentDao().upsert(edited.copy(photos = edited.photos + imported))
        app.photos.delete(initial.photos - edited.photos.toSet())
    }

    fun delete(moment: Moment) = viewModelScope.launch {
        app.db.momentDao().delete(moment)
        app.photos.delete(moment.photos)
    }
}

/** 照片可能是 App 里已存的（文件名），也可能是刚从相册选的（Uri） */
@Composable
private fun photoModel(photo: Any): Any {
    val app = LocalContext.current.applicationContext as PawApp
    return if (photo is String) app.photos.file(photo) else photo
}

@Composable
fun AlbumScreen() {
    val vm = pawViewModel { AlbumViewModel(it) }
    val moments by vm.moments.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Moment?>(null) }
    var viewing by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }

    PawScaffold(
        title = "成长相册",
        floatingActionButton = { AddFab("记录瞬间") { editing = vm.newMoment() } },
    ) { padding ->
        if (moments.isEmpty()) {
            EmptyState("📸", "记录和狗狗的每一个美好瞬间\n可以配上照片和心情", Modifier.padding(padding))
        } else {
            LazyColumn(contentPadding = listPadding(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text(
                        "共 ${moments.size} 个瞬间 · ${moments.sumOf { it.photos.size }} 张照片",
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
            onSave = { edited, newPhotos -> vm.save(moment, edited, newPhotos); editing = null },
            onDelete = if (moment.id != 0L) ({ vm.delete(moment); editing = null }) else null,
        )
    }
    viewing?.let { (photos, index) -> PhotoViewer(photos, index, onDismiss = { viewing = null }) }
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

/** 1 张照片显示大图，多张按九宫格排 */
@Composable
private fun PhotoGrid(photos: List<String>, onPhotoClick: (Int) -> Unit) {
    if (photos.size == 1) {
        AsyncImage(
            model = photoModel(photos[0]),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onPhotoClick(0) },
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
                        AsyncImage(
                            model = photoModel(photo),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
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

/** 全屏看照片，左右滑动切换，点一下关闭 */
@Composable
private fun PhotoViewer(photos: List<String>, startIndex: Int, onDismiss: () -> Unit) {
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
        val pager = rememberPagerState(initialPage = startIndex) { photos.size }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                AsyncImage(
                    model = photoModel(photos[page]),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(onClick = onDismiss),
                )
            }
            if (photos.size > 1) {
                Text(
                    "${pager.currentPage + 1} / ${photos.size}",
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        // 这种全屏窗口拿不到底部导航条高度，直接留足空间
                        .padding(bottom = 56.dp),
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
    val remaining = MAX_PHOTOS - kept.size - added.size

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS)) { uris ->
        added = (added + uris).distinct().take(MAX_PHOTOS - kept.size)
    }

    EditorDialog(
        title = if (initial.id == 0L) "记录瞬间" else "编辑瞬间",
        onDismiss = onDismiss,
        onDelete = onDelete,
        saveEnabled = text.isNotBlank() || kept.isNotEmpty() || added.isNotEmpty(),
        onSave = { onSave(initial.copy(date = date, mood = mood, text = text.trim(), photos = kept), added) },
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            kept.forEach { name -> Thumbnail(photoModel(name), onRemove = { kept = kept - name }) }
            added.forEach { uri -> Thumbnail(uri, onRemove = { added = added - uri }) }
            if (remaining > 0) {
                Box(
                    Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "添加照片", tint = MaterialTheme.colorScheme.primary)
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
private fun Thumbnail(model: Any, onRemove: () -> Unit) {
    Box(Modifier.size(72.dp)) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp)),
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
