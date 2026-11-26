package com.pawdiary.app.ui.album

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.AlbumItem
import com.pawdiary.app.data.AlbumItemType
import com.pawdiary.app.data.Dog
import com.pawdiary.app.data.WeightRecord
import com.pawdiary.app.ui.common.EmptyState
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.ageText
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.currentDogState
import com.pawdiary.app.ui.common.daysBetween
import com.pawdiary.app.ui.common.forDog
import com.pawdiary.app.ui.common.formatNumber
import com.pawdiary.app.ui.common.monthDay
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.toState
import com.pawdiary.app.ui.theme.PawBrown
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

private const val PREFS = "ui"
private const val KEY_THEN = "compare_then"
private const val KEY_NOW = "compare_now"

class CompareViewModel(app: PawApp) : ViewModel() {
    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val dog = app.currentDogState(viewModelScope)

    /** 能拿来对比的照片（视频不行），从旧到新 */
    val photos = app.currentDog().forDog(emptyList()) { app.db.albumDao().observe(it) }
        .map { list -> list.filter { it.type != AlbumItemType.VIDEO }.sortedBy { it.takenAt } }
        .toState(viewModelScope, emptyList())
    val weights = app.currentDog().forDog(emptyList()) { app.db.weightDao().observe(it) }.toState(viewModelScope, emptyList())

    // 选过的两张记下来，下次打开还是它们；没选过（或被删了）就用最早和最新的
    var thenId by mutableLongStateOf(prefs.getLong(KEY_THEN, -1))
        private set
    var nowId by mutableLongStateOf(prefs.getLong(KEY_NOW, -1))
        private set

    fun choose(isThen: Boolean, id: Long) {
        if (isThen) thenId = id else nowId = id
        prefs.edit().putLong(if (isThen) KEY_THEN else KEY_NOW, id).apply()
    }
}

/** 那时和现在：两张照片叠在一起，左右拖动滑块对比 */
@Composable
fun CompareScreen(onBack: () -> Unit) {
    val vm = pawViewModel { CompareViewModel(it) }
    val photos by vm.photos.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val dog by vm.dog.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf<Boolean?>(null) }
    val then = photos.firstOrNull { it.id == vm.thenId } ?: photos.firstOrNull()
    val now = photos.firstOrNull { it.id == vm.nowId } ?: photos.lastOrNull()
    val name = dog?.name ?: "狗狗"

    PawScaffold(title = "那时和现在", onBack = onBack) { padding ->
        if (photos.size < 2 || then == null || now == null) {
            EmptyState("📷", "相册里至少要有 2 张照片才能对比\n先去相册放几张${name}的照片吧", Modifier.padding(padding))
            return@PawScaffold
        }
        Column(
            Modifier
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "左右拖动中间的滑块，看看 $name 变化有多大",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            CompareSlider(then, now)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SideCard("那时", then, dog, weights, Modifier.weight(1f)) { picking = true }
                SideCard("现在", now, dog, weights, Modifier.weight(1f)) { picking = false }
            }
            GapText(then, now, weights)
        }
    }

    picking?.let { isThen ->
        PhotoPicker(
            photos = photos,
            current = if (isThen) then?.id else now?.id,
            title = if (isThen) "选一张「那时」的照片" else "选一张「现在」的照片",
            onPick = { vm.choose(isThen, it.id); picking = null },
            onDismiss = { picking = null },
        )
    }
}

@Composable
private fun CompareSlider(then: AlbumItem, now: AlbumItem) {
    val app = LocalContext.current.applicationContext as PawApp
    var split by remember { mutableFloatStateOf(0.5f) }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .pointerInput(Unit) { detectTapGestures { split = (it.x / size.width).coerceIn(0f, 1f) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    split = (change.position.x / size.width).coerceIn(0f, 1f)
                }
            }
    ) {
        val width = constraints.maxWidth.toFloat()
        AsyncImage(
            model = remember(now.file) { app.photos.file(now.file) },
            contentDescription = "现在",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // 「那时」盖在上面，只露出滑块左边那部分
        AsyncImage(
            model = remember(then.file) { app.photos.file(then.file) },
            contentDescription = "那时",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent { clipRect(right = size.width * split) { this@drawWithContent.drawContent() } },
        )
        Box(
            Modifier
                .offset { IntOffset((split * width - 1.5.dp.toPx()).roundToInt(), 0) }
                .width(3.dp)
                .fillMaxHeight()
                .background(Color.White)
        )
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset((split * width - 20.dp.toPx()).roundToInt(), 0) }
                .size(40.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.SwapHoriz, contentDescription = "拖动对比", tint = PawBrown)
        }
        Tag("那时", Modifier.align(Alignment.TopStart))
        Tag("现在", Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun Tag(text: String, modifier: Modifier) {
    Text(
        text,
        color = Color.White,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .padding(12.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

/** 离 [date] 最近的一次体重（前后一个月内） */
private fun weightNear(weights: List<WeightRecord>, date: LocalDate): WeightRecord? =
    weights.filter { abs(daysBetween(it.date, date)) <= 30 }.minByOrNull { abs(daysBetween(it.date, date)) }

@Composable
private fun SideCard(label: String, item: AlbumItem, dog: Dog?, weights: List<WeightRecord>, modifier: Modifier, onChange: () -> Unit) {
    val date = item.takenAt.toLocalDate()
    PawCard(modifier) {
        Column(Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(monthDay(date), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            val info = listOfNotNull(
                dog?.birthday?.takeIf { !it.isAfter(date) }?.let { "${ageText(it, date)}大" },
                weightNear(weights, date)?.let { "${formatNumber(it.weightKg)} kg" },
            )
            if (info.isNotEmpty()) {
                Text(info.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onChange, contentPadding = PaddingValues(0.dp)) { Text("换一张") }
        }
    }
}

@Composable
private fun GapText(then: AlbumItem, now: AlbumItem, weights: List<WeightRecord>) {
    val a = then.takenAt.toLocalDate()
    val b = now.takenAt.toLocalDate()
    val days = abs(daysBetween(a, b))
    val wa = weightNear(weights, a)
    val wb = weightNear(weights, b)
    val text = buildString {
        append(if (days == 0L) "两张是同一天拍的" else "两张照片相隔 $days 天")
        if (wa != null && wb != null && wa.id != wb.id) append("，体重从 ${formatNumber(wa.weightKg)} kg 变成了 ${formatNumber(wb.weightKg)} kg")
    }
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(14.dp),
    )
}

/** 从相册里挑一张 */
@Composable
private fun PhotoPicker(photos: List<AlbumItem>, current: Long?, title: String, onPick: (AlbumItem) -> Unit, onDismiss: () -> Unit) {
    val app = LocalContext.current.applicationContext as PawApp
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.85f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column {
                Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("取消") }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // 新的在前，和相册一致
                    items(photos.reversed(), key = { it.id }) { item ->
                        Box(
                            Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .then(if (item.id == current) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)) else Modifier)
                                .clickable { onPick(item) }
                        ) {
                            AsyncImage(
                                model = remember(item.file) { app.photos.file(item.file) },
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Text(
                                monthDay(item.takenAt.toLocalDate()),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.Black.copy(alpha = 0.4f))
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
