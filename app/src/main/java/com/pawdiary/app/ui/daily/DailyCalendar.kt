package com.pawdiary.app.ui.daily

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pawdiary.app.data.DailyLog
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.formatTime
import com.pawdiary.app.ui.common.monthDay
import com.pawdiary.app.ui.common.weekdayName
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

private val WEEK_HEADER = listOf("一", "二", "三", "四", "五", "六", "日")

// ---------------- 周历：一周七天的时间轴 ----------------

@Composable
fun WeekView(
    logs: List<DailyLog>,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    onEdit: (DailyLog) -> Unit,
    onAdd: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    val monday = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val days = remember(monday) { (0L..6L).map { monday.plusDays(it) } }
    val byDay = remember(logs, monday) {
        logs.filter { it.time.toLocalDate() in days }.sortedBy { it.time }.groupBy { it.time.toLocalDate() }
    }
    val listState = rememberLazyListState()
    // 选中哪天就滚到哪天
    LaunchedEffect(selected) { listState.animateScrollToItem(days.indexOf(selected).coerceAtLeast(0)) }

    Column {
        val total = byDay.values.sumOf { it.size }
        PeriodHeader(
            title = "${monthDay(monday, today)} – ${monday.plusDays(6).let { if (it.month == monday.month) "${it.dayOfMonth}日" else monthDay(it, today) }}",
            subtitle = if (total == 0) "这周还没有记录" else "这周记了 $total 条",
            onPrev = { onSelect(selected.minusWeeks(1)) },
            onNext = { onSelect(selected.plusWeeks(1)) },
            todayLabel = if (today !in days) "回到本周" else null,
            onToday = { onSelect(today) },
        )
        WeekStrip(days, byDay, selected, today, onSelect)
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            days.forEach { day ->
                item(key = day.toEpochDay()) {
                    DaySection(day, byDay[day].orEmpty(), today, highlight = day == selected, onEdit = onEdit, onAdd = onAdd)
                }
            }
        }
    }
}

/** 周历顶部的七天：日期 + 当天记了哪些（彩色小点） */
@Composable
private fun WeekStrip(
    days: List<LocalDate>,
    byDay: Map<LocalDate, List<DailyLog>>,
    selected: LocalDate,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
) {
    Row(Modifier.padding(horizontal = 12.dp)) {
        days.forEachIndexed { i, day ->
            val on = day == selected
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .clickable { onSelect(day) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(WEEK_HEADER[i], style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(2.dp))
                DayNumber(day, today, inFuture = day.isAfter(today))
                Spacer(Modifier.height(4.dp))
                TypeDots(byDay[day].orEmpty())
            }
        }
    }
}

/** 一天记了哪几种事，最多 4 个彩色小点 */
@Composable
private fun TypeDots(logs: List<DailyLog>) {
    val types = logs.map { it.type }.distinct().sorted()
    Row(Modifier.height(6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        types.take(4).forEach { type ->
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(type.color)
            )
        }
    }
}

/** 时间轴里的一天 */
@Composable
private fun DaySection(
    day: LocalDate,
    logs: List<DailyLog>,
    today: LocalDate,
    highlight: Boolean,
    onEdit: (DailyLog) -> Unit,
    onAdd: (LocalDate) -> Unit,
) {
    val future = day.isAfter(today)
    Column(Modifier.padding(top = 10.dp)) {
        Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${monthDay(day, today)} ${weekdayName(day)}" + if (day == today) " · 今天" else "",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (day == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            if (logs.isNotEmpty()) {
                Text("  ${logs.size} 条", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.weight(1f))
            if (!future) TextButton(onClick = { onAdd(day) }) { Text("＋ 补记") }
        }
        if (logs.isEmpty()) {
            Text(
                if (future) "还没到这一天" else "这天没有记录",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
            )
        } else {
            PawCard(
                Modifier
                    .fillMaxWidth()
                    .then(if (highlight) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp)) else Modifier)
            ) {
                DayTimeline(logs, onEdit)
            }
        }
    }
}

/** 一天里的记录，按时间从早到晚串成一条线 */
@Composable
fun DayTimeline(logs: List<DailyLog>, onEdit: (DailyLog) -> Unit) {
    Column(Modifier.padding(vertical = 6.dp)) {
        logs.forEachIndexed { index, log ->
            TimelineRow(log, isFirst = index == 0, isLast = index == logs.lastIndex, onClick = { onEdit(log) })
        }
    }
}

@Composable
private fun TimelineRow(log: DailyLog, isFirst: Boolean, isLast: Boolean, onClick: () -> Unit) {
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clickable(onClick = onClick)
            .padding(end = 14.dp)
    ) {
        Text(
            formatTime(log.time),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier
                .width(52.dp)
                .padding(top = 15.dp),
        )
        Box(
            Modifier
                .width(48.dp)
                .fillMaxHeight()
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val x = size.width / 2
                val nodeCenter = 23.dp.toPx()
                val top = if (isFirst) nodeCenter else 0f
                val bottom = if (isLast) nodeCenter else size.height
                if (bottom > top) drawLine(lineColor, Offset(x, top), Offset(x, bottom), strokeWidth = 2.dp.toPx())
            }
            DailyTypeIcon(
                log.type,
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape),
                size = 34.dp,
            )
        }
        Column(
            Modifier
                .weight(1f)
                .padding(top = 8.dp, bottom = 10.dp)
        ) {
            Text(log.type.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            val detail = log.detailText()
            if (detail.isNotEmpty()) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ---------------- 月历 ----------------

@Composable
fun MonthView(
    logs: List<DailyLog>,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    onEdit: (DailyLog) -> Unit,
    onAdd: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    val month = YearMonth.from(selected)
    val byDay = remember(logs, month) {
        logs.filter { YearMonth.from(it.time) == month }.sortedBy { it.time }.groupBy { it.time.toLocalDate() }
    }
    val dayLogs = byDay[selected].orEmpty()
    val changeMonth: (Long) -> Unit = { delta -> onSelect(selected.plusMonths(delta)) }

    LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
        item(key = "header") {
            val total = byDay.values.sumOf { it.size }
            PeriodHeader(
                title = "${month.year}年${month.monthValue}月",
                subtitle = if (total == 0) "这个月还没有记录" else "${byDay.size} 天有记录，共 $total 条",
                onPrev = { changeMonth(-1) },
                onNext = { changeMonth(1) },
                todayLabel = if (month != YearMonth.from(today)) "回到本月" else null,
                onToday = { onSelect(today) },
            )
        }
        item(key = "grid") {
            PawCard(Modifier.fillMaxWidth()) {
                MonthGrid(month, byDay, selected, today, onSelect, onSwipe = changeMonth)
            }
        }
        item(key = "day") {
            Row(Modifier.padding(start = 8.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${monthDay(selected, today)} ${weekdayName(selected)}" + if (selected == today) " · 今天" else "",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (dayLogs.isNotEmpty()) {
                    Text("  ${dayLogs.size} 条", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
                if (!selected.isAfter(today)) TextButton(onClick = { onAdd(selected) }) { Text("＋ 补记") }
            }
        }
        item(key = "day-logs") {
            if (dayLogs.isEmpty()) {
                Text(
                    if (selected.isAfter(today)) "还没到这一天" else "这天没有记录，点上面「补记」可以补上",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp),
                )
            } else {
                PawCard(Modifier.fillMaxWidth()) { DayTimeline(dayLogs, onEdit) }
            }
        }
    }
}

/** 月历格子：每天显示记了哪些事（emoji）；左右滑动换月 */
@Composable
private fun MonthGrid(
    month: YearMonth,
    byDay: Map<LocalDate, List<DailyLog>>,
    selected: LocalDate,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
    onSwipe: (Long) -> Unit,
) {
    val swipe by rememberUpdatedState(onSwipe)
    val lead = month.atDay(1).dayOfWeek.value - 1
    val length = month.lengthOfMonth()
    val rows = (lead + length + 6) / 7
    Column(
        Modifier
            .padding(6.dp)
            .pointerInput(Unit) {
                var total = 0f
                val threshold = 60.dp.toPx()
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (total > threshold) swipe(-1) else if (total < -threshold) swipe(1)
                    },
                ) { _, delta -> total += delta }
            }
    ) {
        Row {
            WEEK_HEADER.forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 4.dp),
                )
            }
        }
        repeat(rows) { row ->
            Row {
                repeat(7) { col ->
                    val dayOfMonth = row * 7 + col - lead + 1
                    if (dayOfMonth in 1..length) {
                        val date = month.atDay(dayOfMonth)
                        DayCell(date, byDay[date].orEmpty(), date == selected, today, Modifier.weight(1f)) { onSelect(date) }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, logs: List<DailyLog>, selected: Boolean, today: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val types = logs.map { it.type }.distinct().sorted()
    // 最多放 4 个，放不下就 3 个 + 「+n」
    val marks = if (types.size <= 4) types.map { it.emoji } else types.take(3).map { it.emoji } + "+${types.size - 3}"
    Column(
        modifier
            .height(64.dp)
            .padding(1.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DayNumber(date, today, inFuture = date.isAfter(today))
        Spacer(Modifier.height(2.dp))
        marks.chunked(2).forEach { pair ->
            Row {
                pair.forEach { Text(it, fontSize = 11.sp, lineHeight = 14.sp) }
            }
        }
    }
}

/** 日期数字，今天画成橙色圆 */
@Composable
private fun DayNumber(date: LocalDate, today: LocalDate, inFuture: Boolean) {
    val isToday = date == today
    Box(
        Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "${date.dayOfMonth}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.alpha(if (inFuture) 0.4f else 1f),
        )
    }
}

/** 「‹ 标题 ›」翻页条，标题居中，右边可以放「回到今天」 */
@Composable
fun PeriodHeader(
    title: String,
    subtitle: String?,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    todayLabel: String?,
    onToday: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onPrev) { Icon(Icons.Filled.ChevronLeft, contentDescription = "往前") }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        IconButton(onClick = onNext) { Icon(Icons.Filled.ChevronRight, contentDescription = "往后") }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (todayLabel != null) {
                TextButton(onClick = onToday, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text(todayLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
