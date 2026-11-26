package com.pawdiary.app.ui.daily

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.DailyLog
import com.pawdiary.app.data.DailyType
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

/** 每种日常事项的代表色：日历上的小点、统计图都用它 */
val DailyType.color: Color
    get() = when (this) {
        DailyType.FEED -> Color(0xFFFFB74D)
        DailyType.WALK -> Color(0xFF66BB6A)
        DailyType.POOP -> Color(0xFFA1887F)
        DailyType.PLAY -> Color(0xFF4DB6AC)
        DailyType.BATH -> Color(0xFF64B5F6)
        DailyType.GROOM -> Color(0xFFF06292)
        DailyType.MEDICINE -> Color(0xFF9575CD)
        DailyType.OTHER -> Color(0xFF90A4AE)
    }

/** 日常页的四种看法 */
enum class DailyView(val label: String) {
    LIST("列表"),
    WEEK("周历"),
    MONTH("月历"),
    STATS("分析"),
}

private const val PREFS = "ui"
private const val KEY_VIEW = "daily_view"

class DailyViewModel(private val app: PawApp) : ViewModel() {
    private val dog = app.currentDogState(viewModelScope)
    val logs = app.currentDog().forDog(emptyList()) { app.db.dailyDao().observe(it) }.toState(viewModelScope, emptyList())
    val goals = app.currentDog().forDog(emptyList()) { app.db.goalDao().observe(it) }.toState(viewModelScope, emptyList())

    /** 新建一条记录；在日历上给某一天补记时传 [date]（钟点用现在的） */
    fun newLog(type: DailyType = DailyType.FEED, date: LocalDate? = null): DailyLog? {
        val now = LocalDateTime.now().withSecond(0).withNano(0)
        return dog.value?.let { DailyLog(dogId = it.id, type = type, time = date?.atTime(now.toLocalTime()) ?: now) }
    }

    fun save(log: DailyLog) = viewModelScope.launch { app.db.dailyDao().upsert(log) }
    fun delete(log: DailyLog) = viewModelScope.launch { app.db.dailyDao().delete(log) }
}

@Composable
fun DailyScreen(onOpenGoals: () -> Unit, onOpenMilestones: () -> Unit) {
    val vm = pawViewModel { DailyViewModel(it) }
    val logs by vm.logs.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    // 记住上次用的是哪种看法，下次打开还是它
    var view by rememberSaveable {
        mutableStateOf(prefs.getString(KEY_VIEW, null)?.let { runCatching { DailyView.valueOf(it) }.getOrNull() } ?: DailyView.LIST)
    }
    var selected by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var editing by remember { mutableStateOf<DailyLog?>(null) }

    PawScaffold(
        title = "日常",
        actions = { TextButton(onClick = onOpenMilestones) { Text("🎉 狗狗的第一次") } },
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            ViewSwitcher(view) {
                view = it
                prefs.edit().putString(KEY_VIEW, it.name).apply()
            }
            val onAddForDay: (LocalDate) -> Unit = { date -> editing = vm.newLog(date = date) }
            when (view) {
                DailyView.LIST -> DailyListView(logs, onEdit = { editing = it })
                DailyView.WEEK -> WeekView(logs, selected, onSelect = { selected = it }, onEdit = { editing = it }, onAdd = onAddForDay)
                DailyView.MONTH -> MonthView(logs, selected, onSelect = { selected = it }, onEdit = { editing = it }, onAdd = onAddForDay)
                DailyView.STATS -> DailyStatsView(logs, goals, onOpenGoals)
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

/** 顶部的「列表 / 周历 / 月历 / 分析」切换 */
@Composable
private fun ViewSwitcher(view: DailyView, onChange: (DailyView) -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(3.dp)
    ) {
        DailyView.entries.forEach { v ->
            val on = v == view
            Text(
                v.label,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { if (!on) onChange(v) }
                    .padding(vertical = 7.dp),
            )
        }
    }
}

// ---------------- 列表 ----------------

@Composable
private fun DailyListView(logs: List<DailyLog>, onEdit: (DailyLog) -> Unit) {
    var filter by rememberSaveable { mutableStateOf<DailyType?>(null) }
    val shown = remember(logs, filter) { filter?.let { f -> logs.filter { it.type == f } } ?: logs }
    val grouped = remember(shown) { shown.groupBy { it.time.toLocalDate() } }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "header") { DailyHeaderCard(logs) }
        item(key = "filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 2.dp)) {
                item { FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("全部") }, shape = RoundedCornerShape(50)) }
                items(DailyType.entries) { type ->
                    FilterChip(
                        selected = filter == type,
                        onClick = { filter = if (filter == type) null else type },
                        label = { Text("${type.emoji} ${type.label}") },
                        shape = RoundedCornerShape(50),
                    )
                }
            }
        }
        if (shown.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    filter?.emoji ?: "🦮",
                    if (filter == null) "还没有记录\n点下面中间的「记一笔」开始吧" else "还没有${filter?.label}记录",
                )
            }
        }
        grouped.forEach { (date, items) ->
            item(key = date.toEpochDay()) { DayTitle(date, items.size) }
            item(key = "card-${date.toEpochDay()}") {
                PawCard(Modifier.fillMaxWidth()) {
                    items.forEachIndexed { index, log ->
                        DailyLogRow(log, onClick = { onEdit(log) })
                        if (index < items.lastIndex) HorizontalDivider(Modifier.padding(start = 64.dp, end = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DayTitle(date: LocalDate, count: Int) {
    Row(Modifier.padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.Bottom) {
        Text(friendlyDate(date), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("  $count 条", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 列表顶上的小卡片：连续打卡天数 + 本周概况 */
@Composable
private fun DailyHeaderCard(logs: List<DailyLog>) {
    val today = LocalDate.now()
    val dates = remember(logs) { logs.map { it.time.toLocalDate() }.toSet() }
    val streak = remember(dates) { streakDays(dates, today) }
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val week = remember(logs) { logs.filter { !it.time.toLocalDate().isBefore(monday) && !it.time.toLocalDate().isAfter(today) } }
    val top = remember(week) { week.groupingBy { it.type }.eachCount().entries.sortedByDescending { it.value }.take(3) }

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.tertiaryContainer)))
            .padding(18.dp)
    ) {
        Text("🐾", fontSize = 44.sp, modifier = Modifier.align(Alignment.TopEnd).rotate(18f).alpha(0.3f))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val onCard = MaterialTheme.colorScheme.onPrimaryContainer
            Text(
                when {
                    today in dates -> "已连续打卡 $streak 天 🔥"
                    streak > 0 -> "已连续 $streak 天，今天还没打卡哦"
                    else -> "今天还没打卡，记一笔吧 ✏️"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = onCard,
            )
            Text(
                if (week.isEmpty()) "本周还没有记录" else "本周记了 ${week.size} 条：" + top.joinToString("、") { "${it.key.label} ${it.value} 次" },
                style = MaterialTheme.typography.bodyMedium,
                color = onCard.copy(alpha = 0.8f),
            )
        }
    }
}

/** 到今天为止连续有记录的天数；今天还没记就从昨天往前数 */
private fun streakDays(dates: Set<LocalDate>, today: LocalDate): Int {
    var day = if (today in dates) today else today.minusDays(1)
    var count = 0
    while (day in dates) {
        count++
        day = day.minusDays(1)
    }
    return count
}

// ---------------- 通用：一条记录、编辑框 ----------------

fun DailyLog.detailText(): String = listOfNotNull(
    durationMin?.let { "$it 分钟" },
    distanceKm?.let { "${formatNumber(it)} 公里" },
    note.takeIf { it.isNotBlank() },
).joinToString(" · ")

/** 彩色圆底的事项 emoji */
@Composable
fun DailyTypeIcon(type: DailyType, modifier: Modifier = Modifier, size: Dp = 38.dp) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(type.color.copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(type.emoji, fontSize = (size.value * 0.46f).sp)
    }
}

@Composable
fun DailyLogRow(log: DailyLog, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DailyTypeIcon(log.type)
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
