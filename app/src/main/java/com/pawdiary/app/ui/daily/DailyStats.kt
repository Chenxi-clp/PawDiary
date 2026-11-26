package com.pawdiary.app.ui.daily

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pawdiary.app.data.DailyGoal
import com.pawdiary.app.data.DailyLog
import com.pawdiary.app.data.DailyType
import com.pawdiary.app.data.GoalPeriod
import com.pawdiary.app.data.describe
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PeriodHeader
import com.pawdiary.app.ui.common.PillSwitcher
import com.pawdiary.app.ui.common.SectionTitle
import com.pawdiary.app.ui.common.daysBetween
import com.pawdiary.app.ui.common.formatNumber
import com.pawdiary.app.ui.common.monthDay
import com.pawdiary.app.ui.theme.Pastel
import com.pawdiary.app.ui.theme.container
import com.pawdiary.app.ui.theme.ledge
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** 分析的时间范围：按周 / 按月 */
enum class StatsRange(val label: String, val unit: String) {
    WEEK("按周", "周"),
    MONTH("按月", "月");

    fun window(anchor: LocalDate): ClosedRange<LocalDate> = when (this) {
        WEEK -> anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { it..it.plusDays(6) }
        MONTH -> anchor.withDayOfMonth(1)..anchor.with(TemporalAdjusters.lastDayOfMonth())
    }

    fun shift(anchor: LocalDate, by: Long): LocalDate = when (this) {
        WEEK -> anchor.plusWeeks(by)
        MONTH -> anchor.plusMonths(by)
    }
}

/** 一段时间里的记录，按事项、按天分好 */
private class PeriodStats(val range: ClosedRange<LocalDate>, all: List<DailyLog>) {
    val logs = all.filter { it.time.toLocalDate() in range }
    val byType = logs.groupBy { it.type }
    val byDay = logs.groupBy { it.time.toLocalDate() }
    val days: List<LocalDate> = generateSequence(range.start) { it.plusDays(1) }.takeWhile { it <= range.endInclusive }.toList()

    fun count(type: DailyType) = byType[type]?.size ?: 0
    fun count(type: DailyType, day: LocalDate) = byDay[day]?.count { it.type == type } ?: 0

    /** 到今天为止过了几天（整段都在过去就是全部天数） */
    fun elapsedDays(today: LocalDate): Int = days.count { !it.isAfter(today) }
}

@Composable
fun DailyStatsView(logs: List<DailyLog>, goals: List<DailyGoal>, onOpenGoals: () -> Unit) {
    val today = LocalDate.now()
    var range by rememberSaveable { mutableStateOf(StatsRange.WEEK) }
    var anchor by rememberSaveable { mutableStateOf(today) }
    val window = range.window(anchor)
    val stats = remember(logs, window) { PeriodStats(window, logs) }
    val previous = remember(logs, window) { PeriodStats(range.window(range.shift(anchor, -1)), logs) }
    val isCurrent = today in window

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "range") {
            Column {
                PillSwitcher(StatsRange.entries, range, { it.label }, { range = it; anchor = today }, Modifier.padding(top = 4.dp), fillWidth = false)
                PeriodHeader(
                    title = when (range) {
                        StatsRange.WEEK -> "${monthDay(window.start, today)} – ${monthDay(window.endInclusive, today)}"
                        StatsRange.MONTH -> "${window.start.year}年${window.start.monthValue}月"
                    },
                    subtitle = if (isCurrent) "本${range.unit}" else null,
                    onPrev = { anchor = range.shift(anchor, -1) },
                    onNext = { anchor = range.shift(anchor, 1) },
                    todayLabel = if (!isCurrent) "回到本${range.unit}" else null,
                    onToday = { anchor = today },
                )
            }
        }
        item(key = "overview") { OverviewCard(stats, previous, range, isCurrent, today) }
        if (stats.logs.isNotEmpty()) {
            item(key = "chart") { ChartCard(stats, range, today) }
            if (range == StatsRange.WEEK) item(key = "grid") { HabitGridCard(stats, goals, today) }
        }
        item(key = "compare") { CompareCard(logs, today) }
        item(key = "types") { TypeBreakdownCard(stats, previous, goals, range, logs, today) }
        if (stats.count(DailyType.WALK) > 0) item(key = "walk") { WalkCard(stats.byType[DailyType.WALK].orEmpty()) }
        item(key = "goals") { GoalsEntryCard(goals, onOpenGoals) }
    }
}

/** 总览：一共记了几次、和上一段比、有记录的天数、做得最多的事 */
@Composable
private fun OverviewCard(stats: PeriodStats, previous: PeriodStats, range: StatsRange, isCurrent: Boolean, today: LocalDate) {
    val unit = range.unit
    val name = if (isCurrent) "本$unit" else "这$unit"
    val prevName = if (isCurrent) "上$unit" else "前一$unit"
    val diff = stats.logs.size - previous.logs.size
    val top = stats.byType.maxByOrNull { it.value.size }
    val onCard = MaterialTheme.colorScheme.onSurface

    PawCard(Modifier.fillMaxWidth(), color = Pastel.YELLOW.container, ledgeColor = Pastel.YELLOW.ledge) {
      Box(Modifier.fillMaxWidth().padding(18.dp)) {
        Text("📊", fontSize = 40.sp, modifier = Modifier.align(Alignment.TopEnd).alpha(0.5f))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${name}一共打卡", style = MaterialTheme.typography.labelLarge, color = onCard.copy(alpha = 0.8f))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${stats.logs.size}", fontSize = 48.sp, fontWeight = FontWeight.Black, lineHeight = 52.sp, color = onCard)
                Text(" 次", style = MaterialTheme.typography.titleMedium, color = onCard, modifier = Modifier.padding(bottom = 6.dp))
            }
            Text(
                when {
                    previous.logs.isEmpty() -> "${prevName}未记录"
                    diff > 0 -> "比${prevName}多 $diff 次 📈"
                    diff < 0 -> "比${prevName}少 ${-diff} 次"
                    else -> "和${prevName}一样多"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = onCard,
            )
            Text(
                "${name}记录：${stats.byDay.size} / ${stats.elapsedDays(today)} 天" +
                    (top?.let { " · 最常做：${it.key.emoji}${it.key.label} ${it.value.size} 次" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = onCard.copy(alpha = 0.8f),
            )
        }
      }
    }
}

/** 每天记了多少，按事项颜色叠起来的柱状图 */
@Composable
private fun ChartCard(stats: PeriodStats, range: StatsRange, today: LocalDate) {
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val todayStyle = labelStyle.copy(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    val track = MaterialTheme.colorScheme.surfaceVariant
    val weekly = range == StatsRange.WEEK

    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            SectionTitle("每天的记录")
            Spacer(Modifier.height(12.dp))
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                val days = stats.days
                val maxTotal = days.maxOf { stats.byDay[it]?.size ?: 0 }.coerceAtLeast(1)
                val top = 14.dp.toPx()
                val bottom = size.height - 18.dp.toPx()
                val slot = size.width / days.size
                val barWidth = minOf(slot * 0.62f, 24.dp.toPx())
                val radius = CornerRadius(minOf(barWidth / 2, 5.dp.toPx()))
                days.forEachIndexed { i, day ->
                    val x = slot * i + (slot - barWidth) / 2
                    val dayLogs = stats.byDay[day].orEmpty()
                    if (dayLogs.isEmpty()) {
                        drawRoundRect(track, Offset(x, bottom - 3.dp.toPx()), Size(barWidth, 3.dp.toPx()), radius)
                    } else {
                        val height = (bottom - top) * dayLogs.size / maxTotal
                        val bar = Path().apply { addRoundRect(RoundRect(x, bottom - height, x + barWidth, bottom, radius)) }
                        clipPath(bar) {
                            var y = bottom
                            DailyType.entries.forEach { type ->
                                val c = dayLogs.count { it.type == type }
                                if (c > 0) {
                                    val h = height * c / dayLogs.size
                                    drawRect(type.color, Offset(x, y - h), Size(barWidth, h))
                                    y -= h
                                }
                            }
                        }
                        if (weekly) {
                            val m = measurer.measure("${dayLogs.size}", labelStyle)
                            drawText(m, topLeft = Offset(x + barWidth / 2 - m.size.width / 2, bottom - height - m.size.height - 1.dp.toPx()))
                        }
                    }
                    // 横轴：按周每天都标，按月标 1、5、10、15…
                    val label = when {
                        weekly -> listOf("一", "二", "三", "四", "五", "六", "日")[i]
                        day.dayOfMonth == 1 || day.dayOfMonth % 5 == 0 -> "${day.dayOfMonth}"
                        else -> null
                    }
                    if (label != null) {
                        val m = measurer.measure(label, if (day == today) todayStyle else labelStyle)
                        drawText(m, topLeft = Offset(x + barWidth / 2 - m.size.width / 2, bottom + 4.dp.toPx()))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Legend(stats.byType.keys.sorted())
        }
    }
}

@Composable
private fun Legend(types: List<DailyType>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        types.forEach { type ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(type.color)
                )
                Text(" ${type.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** 本周打卡表：每种事项一行，七天里哪天做了一目了然 */
@Composable
private fun HabitGridCard(stats: PeriodStats, goals: List<DailyGoal>, today: LocalDate) {
    val goalTypes = goals.map { it.type }.toSet()
    val types = DailyType.entries.filter { stats.count(it) > 0 || it in goalTypes }
    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("本周打卡表")
            Row {
                Spacer(Modifier.width(72.dp))
                listOf("一", "二", "三", "四", "五", "六", "日").forEachIndexed { i, d ->
                    Text(
                        d,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        color = if (stats.days[i] == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (stats.days[i] == today) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            types.forEach { type ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${type.emoji} ${type.label}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(72.dp), maxLines = 1)
                    stats.days.forEach { day ->
                        val c = stats.count(type, day)
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (c > 0) {
                                Box(
                                    Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(type.color),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(if (c > 1) "$c" else "✓", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Box(
                                    Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (day.isAfter(today)) 0.4f else 1f))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 各项统计：次数条形 + 和上一段比 + 频率目标完成情况 */
@Composable
private fun TypeBreakdownCard(
    stats: PeriodStats,
    previous: PeriodStats,
    goals: List<DailyGoal>,
    range: StatsRange,
    allLogs: List<DailyLog>,
    today: LocalDate,
) {
    val types = DailyType.entries
        .filter { stats.count(it) > 0 || previous.count(it) > 0 || goals.any { g -> g.type == it } }
        .sortedByDescending { stats.count(it) }
    val max = types.maxOfOrNull { stats.count(it) }?.coerceAtLeast(1) ?: 1
    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle("各项统计")
            if (types.isEmpty()) {
                Text("暂无记录", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            types.forEach { type ->
                val count = stats.count(type)
                val diff = count - previous.count(type)
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${type.emoji} ${type.label}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(76.dp))
                        Box(
                            Modifier
                                .weight(1f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(count.toFloat() / max)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(type.color)
                            )
                        }
                        Text(
                            "$count 次",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(52.dp),
                        )
                        Text(
                            when {
                                diff > 0 -> "↑$diff"
                                diff < 0 -> "↓${-diff}"
                                else -> "–"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                diff > 0 -> MaterialTheme.colorScheme.tertiary
                                diff < 0 -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(34.dp),
                        )
                    }
                    goals.firstOrNull { it.type == type }?.let { goal ->
                        Text(
                            goalAchievement(goal, stats, range, allLogs, today),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 76.dp, top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 这段时间里频率目标完成得怎么样 */
private fun goalAchievement(goal: DailyGoal, stats: PeriodStats, range: StatsRange, allLogs: List<DailyLog>, today: LocalDate): String {
    val count = stats.count(goal.type)
    val target = "目标${goal.describe()}"
    return when (goal.period) {
        GoalPeriod.DAY -> {
            val passed = stats.days.filter { !it.isAfter(today) }
            val ok = passed.count { stats.count(goal.type, it) >= goal.amount }
            "$target · 达标 $ok / ${passed.size} 天"
        }
        GoalPeriod.WEEK -> if (range == StatsRange.WEEK) "$target · 完成 $count / ${goal.amount}" + if (count >= goal.amount) " ✓" else "" else target
        GoalPeriod.MONTH -> if (range == StatsRange.MONTH) "$target · 完成 $count / ${goal.amount}" + if (count >= goal.amount) " ✓" else "" else target
        GoalPeriod.INTERVAL -> {
            // 最近几次之间平均隔了几天
            val dates = allLogs.filter { it.type == goal.type }.map { it.time.toLocalDate() }.distinct().sortedDescending().take(6)
            if (dates.size < 2) target
            else "$target · 最近平均 ${formatNumber(daysBetween(dates.last(), dates.first()).toDouble() / (dates.size - 1))} 天一次"
        }
    }
}

/** 对比：本周和上周、本月和上个月，每项各做了几次 */
@Composable
private fun CompareCard(logs: List<DailyLog>, today: LocalDate) {
    val week = StatsRange.WEEK.window(today)
    val month = StatsRange.MONTH.window(today)
    val columns = listOf(
        "本周" to PeriodStats(week, logs),
        "上周" to PeriodStats(StatsRange.WEEK.window(today.minusWeeks(1)), logs),
        "本月" to PeriodStats(month, logs),
        "上月" to PeriodStats(StatsRange.MONTH.window(today.minusMonths(1)), logs),
    )
    val types = DailyType.entries.filter { t -> columns.any { it.second.count(t) > 0 } }
    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("对比")
            Row {
                Spacer(Modifier.width(76.dp))
                columns.forEach { (label, _) ->
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (types.isEmpty()) {
                Text("暂无记录", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            (types.map { t -> "${t.emoji} ${t.label}" to columns.map { it.second.count(t) } } +
                listOf("合计" to columns.map { it.second.logs.size }))
                .forEach { (label, counts) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (label == "合计") FontWeight.Bold else FontWeight.Normal, modifier = Modifier.width(76.dp))
                        counts.forEachIndexed { i, c ->
                            // 本周、本月和前一列比：多了绿色，少了红色
                            val compareTo = if (i % 2 == 0) counts[i + 1] else null
                            Text(
                                "$c",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (i % 2 == 0) FontWeight.ExtraBold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                                color = when {
                                    compareTo == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                    c > compareTo -> MaterialTheme.colorScheme.tertiary
                                    c < compareTo -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
        }
    }
}

/** 遛狗详情：总时长、距离、一般什么时候遛 */
@Composable
private fun WalkCard(walks: List<DailyLog>) {
    val minutes = walks.sumOf { it.durationMin ?: 0 }
    val km = walks.sumOf { it.distanceKm ?: 0.0 }
    val timed = walks.filter { it.durationMin != null }
    val buckets = walks.groupingBy { timeOfDay(it.time.hour) }.eachCount().entries.sortedByDescending { it.value }
    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("遛狗详情 🦮")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStat("次数", "${walks.size} 次", Modifier.weight(1f))
                MiniStat("总时长", if (minutes > 0) durationText(minutes) else "—", Modifier.weight(1f))
                MiniStat("总距离", if (km > 0) "${formatNumber(km)} 公里" else "—", Modifier.weight(1f))
            }
            val lines = buildList {
                if (timed.isNotEmpty()) {
                    add("平均每次 ${timed.sumOf { it.durationMin ?: 0 } / timed.size} 分钟，最长一次 ${timed.maxOf { it.durationMin ?: 0 }} 分钟")
                }
                add("常在：" + buckets.joinToString("、") { "${it.key} ${it.value} 次" })
            }
            lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

private fun timeOfDay(hour: Int): String = when (hour) {
    in 5..10 -> "早上"
    in 11..13 -> "中午"
    in 14..17 -> "下午"
    in 18..22 -> "晚上"
    else -> "深夜"
}

private fun durationText(minutes: Int): String =
    if (minutes < 60) "$minutes 分钟" else "${minutes / 60} 小时" + if (minutes % 60 > 0) " ${minutes % 60} 分" else ""

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** 频率目标入口 */
@Composable
private fun GoalsEntryCard(goals: List<DailyGoal>, onOpenGoals: () -> Unit) {
    PawCard(Modifier.fillMaxWidth(), onClick = onOpenGoals) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 12.dp)) {
            SectionTitle("频率目标") {
                TextButton(onClick = onOpenGoals) { Text(if (goals.isEmpty()) "去设置" else "修改") }
            }
            if (goals.isNotEmpty()) Text(
                goals.sortedBy { it.type }.joinToString("\n") { "${it.type.emoji} ${it.type.label}：${it.describe()}" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp),
            )
        }
    }
}
