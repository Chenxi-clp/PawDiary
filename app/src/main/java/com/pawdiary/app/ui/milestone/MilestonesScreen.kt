package com.pawdiary.app.ui.milestone

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.Dog
import com.pawdiary.app.data.MILESTONE_PRESETS
import com.pawdiary.app.data.Milestone
import com.pawdiary.app.data.deleteMilestone
import com.pawdiary.app.data.saveMilestone
import com.pawdiary.app.ui.common.AddFab
import com.pawdiary.app.ui.common.DateField
import com.pawdiary.app.ui.common.EditorDialog
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.SectionTitle
import com.pawdiary.app.ui.common.ageText
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.currentDogState
import com.pawdiary.app.ui.common.forDog
import com.pawdiary.app.ui.common.listPadding
import com.pawdiary.app.ui.common.monthDay
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.toState
import com.pawdiary.app.ui.theme.Pastel
import com.pawdiary.app.ui.theme.container
import com.pawdiary.app.ui.theme.ledge
import java.time.LocalDate
import kotlinx.coroutines.launch

/** 自己写的「第一次」可以挑的图标 */
private val EMOJI_CHOICES = listOf("⭐", "🎉", "🐾", "❤️", "🏆", "🎈", "🌸", "📸", "🍖", "🎾", "🌈", "👑")

class MilestonesViewModel(private val app: PawApp) : ViewModel() {
    val dog = app.currentDogState(viewModelScope)
    val milestones = app.currentDog().forDog(emptyList()) { app.db.milestoneDao().observe(it) }.toState(viewModelScope, emptyList())

    fun newMilestone(emoji: String = "⭐", title: String = ""): Milestone? =
        dog.value?.let { Milestone(dogId = it.id, emoji = emoji, title = title, date = LocalDate.now()) }

    fun save(milestone: Milestone, photo: Uri?, removePhoto: Boolean) = viewModelScope.launch { app.saveMilestone(milestone, photo, removePhoto) }
    fun delete(milestone: Milestone) = viewModelScope.launch { app.deleteMilestone(milestone) }
}

/** 狗狗的第一次：按时间排成一条成长时间轴，下面是还没解锁的 */
@Composable
fun MilestonesScreen(onBack: () -> Unit) {
    val vm = pawViewModel { MilestonesViewModel(it) }
    val milestones by vm.milestones.collectAsStateWithLifecycle()
    val dog by vm.dog.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Milestone?>(null) }
    val waiting = remember(milestones) { MILESTONE_PRESETS.filter { (_, title) -> milestones.none { it.title == title } } }

    PawScaffold(
        title = "狗狗的第一次",
        onBack = onBack,
        floatingActionButton = { AddFab("记录第一次") { editing = vm.newMilestone() } },
    ) { padding ->
        LazyColumn(contentPadding = listPadding(padding), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            item { MilestoneCover(dog, milestones.size) }
            items(milestones, key = { it.id }) { m ->
                MilestoneItem(
                    m,
                    dog = dog,
                    isFirst = m == milestones.first(),
                    isLast = m == milestones.last(),
                    onClick = { editing = m },
                )
            }
            if (waiting.isNotEmpty()) {
                item {
                    Column(Modifier.padding(top = 20.dp)) {
                        SectionTitle("等待解锁 🔒", Modifier.padding(start = 4.dp))
                        Text(
                            "点一下就能记下来",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            waiting.forEach { (emoji, title) ->
                                SuggestionChip(
                                    onClick = { editing = vm.newMilestone(emoji, title) },
                                    label = { Text("$emoji $title") },
                                    shape = RoundedCornerShape(50),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { m ->
        MilestoneEditor(
            initial = m,
            presets = waiting,
            onDismiss = { editing = null },
            onSave = { milestone, photo, remove -> vm.save(milestone, photo, remove); editing = null },
            onDelete = if (m.id != 0L) ({ vm.delete(m); editing = null }) else null,
        )
    }
}

@Composable
private fun MilestoneCover(dog: Dog?, count: Int) {
    PawCard(Modifier.fillMaxWidth().padding(bottom = 16.dp), color = Pastel.PEACH.container, ledgeColor = Pastel.PEACH.ledge) {
        Box(Modifier.fillMaxWidth().padding(18.dp)) {
            Text("🎉", fontSize = 44.sp, modifier = Modifier.align(Alignment.TopEnd).rotate(15f).alpha(0.5f))
            Column {
                Text(
                    if (count == 0) "每一个第一次都值得记住 💛" else "${dog?.name ?: "狗狗"} 已经解锁了",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$count", fontSize = 44.sp, fontWeight = FontWeight.Black, lineHeight = 48.sp)
                    Text(" 个第一次 🏅", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                }
            }
        }
    }
}

/** 时间轴上的一个「第一次」 */
@Composable
private fun MilestoneItem(m: Milestone, dog: Dog?, isFirst: Boolean, isLast: Boolean, onClick: () -> Unit) {
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val app = LocalContext.current.applicationContext as PawApp
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        Box(
            Modifier
                .width(52.dp)
                .fillMaxHeight()
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val x = size.width / 2
                val top = if (isFirst) 26.dp.toPx() else 0f
                val bottom = if (isLast) 26.dp.toPx() else size.height
                if (bottom > top) drawLine(lineColor, Offset(x, top), Offset(x, bottom), strokeWidth = 2.dp.toPx())
            }
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Pastel.PEACH.container),
                contentAlignment = Alignment.Center,
            ) {
                Text(m.emoji, fontSize = 20.sp)
            }
        }
        PawCard(
            Modifier
                .weight(1f)
                .padding(bottom = 12.dp),
            onClick = onClick,
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(m.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                val age = dog?.birthday?.takeIf { !it.isAfter(m.date) }?.let { "${ageText(it, m.date)}大" }
                Text(
                    listOfNotNull(monthDay(m.date), age).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (m.note.isNotBlank()) {
                    Text(m.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                m.photo?.let { name ->
                    Spacer(Modifier.height(4.dp))
                    AsyncImage(
                        model = remember(name) { app.photos.file(name) },
                        contentDescription = m.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                }
            }
        }
    }
}

/**
 * 记录 / 编辑一个「第一次」。[presets] 是可以一键填上的建议。
 * 保存时回传：内容、新选的照片（没换是 null）、是否去掉了原来的照片。
 */
@Composable
fun MilestoneEditor(
    initial: Milestone,
    presets: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSave: (Milestone, Uri?, Boolean) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val app = LocalContext.current.applicationContext as PawApp
    var emoji by remember { mutableStateOf(initial.emoji) }
    var title by remember { mutableStateOf(initial.title) }
    var date by remember { mutableStateOf(initial.date) }
    var note by remember { mutableStateOf(initial.note) }
    var newPhoto by remember { mutableStateOf<Uri?>(null) }
    var removePhoto by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            newPhoto = uri
            removePhoto = false
        }
    }
    val shownPhoto: Any? = newPhoto ?: initial.photo?.takeUnless { removePhoto }?.let { app.photos.file(it) }

    EditorDialog(
        title = if (initial.id == 0L) "记录第一次" else "编辑第一次",
        onDismiss = onDismiss,
        onDelete = onDelete,
        saveEnabled = title.isNotBlank(),
        onSave = { onSave(initial.copy(emoji = emoji, title = title.trim(), date = date, note = note.trim()), newPhoto, removePhoto) },
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("第一次做了什么") },
            placeholder = { Text("如：第一次学会握手") },
            leadingIcon = { Text(emoji, fontSize = 20.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (initial.id == 0L && presets.isNotEmpty()) {
            // 一行横着滑，免得把下面的日期、照片挤出去
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.forEach { (e, t) ->
                    SuggestionChip(onClick = { emoji = e; title = t }, label = { Text("$e $t") })
                }
            }
        }
        Text("图标", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (listOf(emoji) + EMOJI_CHOICES).distinct().forEach { e ->
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (e == emoji) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable { emoji = e },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(e, fontSize = 18.sp)
                }
            }
        }
        DateField("日期", date, { it?.let { d -> date = d } })
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("想说的话（选填）") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        if (shownPhoto != null) {
            AsyncImage(
                model = shownPhoto,
                contentDescription = "照片",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Row {
                TextButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("换一张") }
                TextButton(onClick = { newPhoto = null; removePhoto = true }) { Text("去掉照片") }
            }
        } else {
            OutlinedButton(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("配一张照片（选填）")
            }
        }
    }
}
