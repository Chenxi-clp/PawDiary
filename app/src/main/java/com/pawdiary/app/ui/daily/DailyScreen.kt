package com.pawdiary.app.ui.daily

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.DailyLog
import com.pawdiary.app.data.DailyType
import com.pawdiary.app.ui.common.AddFab
import com.pawdiary.app.ui.common.ChipSelector
import com.pawdiary.app.ui.common.DateField
import com.pawdiary.app.ui.common.EditorDialog
import com.pawdiary.app.ui.common.EmptyState
import com.pawdiary.app.ui.common.NumberField
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.TimeField
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.currentDogState
import com.pawdiary.app.ui.common.forDog
import com.pawdiary.app.ui.common.formatNumber
import com.pawdiary.app.ui.common.formatTime
import com.pawdiary.app.ui.common.friendlyDate
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.toState
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

class DailyViewModel(private val app: PawApp) : ViewModel() {
    private val dog = app.currentDogState(viewModelScope)
    val logs = app.currentDog().forDog(emptyList()) { app.db.dailyDao().observe(it) }.toState(viewModelScope, emptyList())

    fun newLog(type: DailyType = DailyType.FEED): DailyLog? =
        dog.value?.let { DailyLog(dogId = it.id, type = type, time = LocalDateTime.now().withSecond(0).withNano(0)) }

    fun save(log: DailyLog) = viewModelScope.launch { app.db.dailyDao().upsert(log) }
    fun delete(log: DailyLog) = viewModelScope.launch { app.db.dailyDao().delete(log) }
}

@Composable
fun DailyScreen() {
    val vm = pawViewModel { DailyViewModel(it) }
    val logs by vm.logs.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf<DailyType?>(null) }
    var editing by remember { mutableStateOf<DailyLog?>(null) }

    val shown = remember(logs, filter) { filter?.let { f -> logs.filter { it.type == f } } ?: logs }
    val grouped = remember(shown) { shown.groupBy { it.time.toLocalDate() } }
    val weekSummary = remember(logs) { weekWalkSummary(logs) }

    PawScaffold(
        title = "日常记录",
        floatingActionButton = { AddFab("记一笔") { editing = vm.newLog(filter ?: DailyType.FEED) } },
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("全部") }) }
                items(DailyType.entries) { type ->
                    FilterChip(
                        selected = filter == type,
                        onClick = { filter = if (filter == type) null else type },
                        label = { Text("${type.emoji} ${type.label}") },
                    )
                }
            }
            if (shown.isEmpty()) {
                EmptyState("🦮", "还没有记录\n点右下角「记一笔」开始吧")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (filter == null || filter == DailyType.WALK) {
                        item {
                            Text(
                                weekSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                        }
                    }
                    grouped.forEach { (date, items) ->
                        item(key = date.toEpochDay()) {
                            Text(
                                friendlyDate(date),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                            )
                        }
                        item(key = "card-${date.toEpochDay()}") {
                            PawCard(Modifier.fillMaxWidth()) {
                                items.forEachIndexed { index, log ->
                                    DailyLogRow(log, onClick = { editing = log })
                                    if (index < items.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { log ->
        DailyLogEditor(
            initial = log,
            onDismiss = { editing = null },
            onSave = { vm.save(it); editing = null },
            onDelete = if (log.id != 0L) ({ vm.delete(log); editing = null }) else null,
        )
    }
}

private fun weekWalkSummary(logs: List<DailyLog>): String {
    val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val walks = logs.filter { it.type == DailyType.WALK && !it.time.toLocalDate().isBefore(monday) }
    if (walks.isEmpty()) return "🦮 本周还没遛过狗哦"
    val minutes = walks.sumOf { it.durationMin ?: 0 }
    val km = walks.sumOf { it.distanceKm ?: 0.0 }
    return buildString {
        append("🦮 本周遛狗 ${walks.size} 次")
        if (minutes > 0) append(" · 共 $minutes 分钟")
        if (km > 0) append(" · ${formatNumber(km)} 公里")
    }
}

fun DailyLog.detailText(): String = listOfNotNull(
    durationMin?.let { "$it 分钟" },
    distanceKm?.let { "${formatNumber(it)} 公里" },
    note.takeIf { it.isNotBlank() },
).joinToString(" · ")

@Composable
fun DailyLogRow(log: DailyLog, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(log.type.emoji, fontSize = 24.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(log.type.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            val detail = log.detailText()
            if (detail.isNotEmpty()) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(formatTime(log.time), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun DailyLogEditor(
    initial: DailyLog,
    onDismiss: () -> Unit,
    onSave: (DailyLog) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var type by remember { mutableStateOf(initial.type) }
    var date by remember { mutableStateOf(initial.time.toLocalDate()) }
    var time by remember { mutableStateOf(initial.time.toLocalTime()) }
    var duration by remember { mutableStateOf(initial.durationMin?.toString() ?: "") }
    var distance by remember { mutableStateOf(initial.distanceKm?.let(::formatNumber) ?: "") }
    var note by remember { mutableStateOf(initial.note) }

    EditorDialog(
        title = if (initial.id == 0L) "记一笔" else "编辑记录",
        onDismiss = onDismiss,
        onDelete = onDelete,
        onSave = {
            onSave(
                initial.copy(
                    type = type,
                    time = LocalDateTime.of(date, time),
                    durationMin = if (type.hasDuration) duration.toIntOrNull() else null,
                    distanceKm = if (type == DailyType.WALK) distance.toDoubleOrNull() else null,
                    note = note.trim(),
                )
            )
        },
    ) {
        ChipSelector(DailyType.entries, type, { "${it.emoji} ${it.label}" }, { type = it })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateField("日期", date, { it?.let { d -> date = d } }, Modifier.weight(1f))
            TimeField("时间", time, { time = it }, Modifier.weight(1f))
        }
        if (type.hasDuration) NumberField("时长", duration, { duration = it }, suffix = "分钟", decimal = false)
        if (type == DailyType.WALK) NumberField("距离", distance, { distance = it }, suffix = "公里")
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("备注") },
            placeholder = { Text(type.hint) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
