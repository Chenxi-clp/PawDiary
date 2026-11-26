package com.pawdiary.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.AlbumItem
import com.pawdiary.app.data.AlbumItemType
import com.pawdiary.app.data.DailyLog
import com.pawdiary.app.data.DailyType
import com.pawdiary.app.data.Expense
import com.pawdiary.app.data.ExpenseCategory
import com.pawdiary.app.data.HealthRecord
import com.pawdiary.app.data.WeightRecord
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PillSwitcher
import com.pawdiary.app.ui.common.SectionTitle
import com.pawdiary.app.ui.common.formatMoney
import com.pawdiary.app.ui.common.formatNumber
import com.pawdiary.app.ui.common.monthDay
import com.pawdiary.app.ui.daily.color
import com.pawdiary.app.ui.expense.CategoryBook
import com.pawdiary.app.ui.theme.Pastel
import com.pawdiary.app.ui.theme.PawGreen
import com.pawdiary.app.ui.theme.container
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** 「最近」看本周还是本月 */
enum class RecentRange(val label: String, val now: String, val before: String) {
    WEEK("本周", "本周", "上周"),
    MONTH("本月", "本月", "上个月"),
}

private fun RecentRange.span(today: LocalDate): ClosedRange<LocalDate> = when (this) {
    RecentRange.WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { it..it.plusDays(6) }
    RecentRange.MONTH -> today.withDayOfMonth(1)..today.with(TemporalAdjusters.lastDayOfMonth())
}

private fun RecentRange.previous(today: LocalDate): ClosedRange<LocalDate> = when (this) {
    RecentRange.WEEK -> span(today).let { it.start.minusWeeks(1)..it.endInclusive.minusWeeks(1) }
    RecentRange.MONTH -> today.minusMonths(1).let { it.withDayOfMonth(1)..it.with(TemporalAdjusters.lastDayOfMonth()) }
}

/** 和上一段比的小字：比上周多 3 次 / 少 ¥120 / 一样 */
private fun compareText(now: Double, before: Double, beforeName: String, unit: (Double) -> String): String = when {
    before <= 0 -> "${beforeName}未记录"
    now > before + 0.005 -> "比${beforeName}多 ${unit(now - before)}"
    now < before - 0.005 -> "比${beforeName}少 ${unit(before - now)}"
    else -> "和${beforeName}一样"
}

/**
 * 首页「最近」：本周 / 本月的日常、健康、相册、花费，各一块小卡片，点了跳到对应页面。
 */
@Composable
fun RecentCard(
    logs: List<DailyLog>,
    health: List<HealthRecord>,
    weights: List<WeightRecord>,
    album: List<AlbumItem>,
    expenses: List<Expense>,
    categories: List<ExpenseCategory>,
    onOpenDaily: () -> Unit,
    onOpenHealth: () -> Unit,
    onOpenAlbum: () -> Unit,
    onOpenExpense: () -> Unit,
) {
    var range by rememberSaveable { mutableStateOf(RecentRange.WEEK) }
    val today = LocalDate.now()
    val span = range.span(today)
    val prev = range.previous(today)

    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row {
                SectionTitle("最近", Modifier.weight(1f))
                PillSwitcher(RecentRange.entries, range, { it.label }, { range = it }, fillWidth = false)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DailyTile(logs, span, prev, range, today, Modifier.weight(1f), onOpenDaily)
                SpendTile(expenses, categories, span, prev, range, Modifier.weight(1f), onOpenExpense)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HealthTile(health, weights, span, range, today, Modifier.weight(1f), onOpenHealth)
                AlbumTile(album, span, range, Modifier.weight(1f), onOpenAlbum)
            }
        }
    }
}

@Composable
private fun Tile(title: String, pastel: Pastel, modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(pastel.container)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text("$title ›", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun BigNumber(value: String, unit: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, fontSize = 26.sp, fontWeight = FontWeight.Black, lineHeight = 28.sp, maxLines = 1)
        Text(unit, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 2.dp, bottom = 3.dp))
    }
}

@Composable
private fun SmallLine(text: String, good: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = if (good) PawGreen else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

/** 日常：打卡次数 + 每天的小柱子 + 遛狗次数 */
@Composable
private fun DailyTile(
    logs: List<DailyLog>,
    span: ClosedRange<LocalDate>,
    prev: ClosedRange<LocalDate>,
    range: RecentRange,
    today: LocalDate,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val now = remember(logs, span) { logs.filter { it.time.toLocalDate() in span } }
    val before = remember(logs, prev) { logs.count { it.time.toLocalDate() in prev } }
    val walks = now.filter { it.type == DailyType.WALK }
    val days = remember(span) { generateSequence(span.start) { it.plusDays(1) }.takeWhile { it <= span.endInclusive }.toList() }
    val perDay = remember(now, days) { now.groupingBy { it.time.toLocalDate() }.eachCount() }
    val barColor = DailyType.WALK.color
    val track = MaterialTheme.colorScheme.surfaceContainerLowest
    Tile("日常", Pastel.MINT, modifier, onClick) {
        BigNumber("${now.size}", " 次打卡")
        SmallLine(compareText(now.size.toDouble(), before.toDouble(), range.before) { "${it.toInt()} 次" }, good = now.size > before)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(26.dp)
                .padding(top = 4.dp)
        ) {
            val max = (perDay.values.maxOrNull() ?: 0).coerceAtLeast(1)
            val slot = size.width / days.size
            val w = (slot * 0.6f).coerceAtMost(10.dp.toPx())
            days.forEachIndexed { i, d ->
                val c = perDay[d] ?: 0
                val h = if (c == 0) 2.dp.toPx() else size.height * c / max
                drawRoundRect(
                    if (c == 0 || d.isAfter(today)) track else barColor,
                    Offset(slot * i + (slot - w) / 2, size.height - h),
                    Size(w, h),
                    CornerRadius(w / 2),
                )
            }
        }
        SmallLine(
            if (walks.isEmpty()) "${range.now}没遛狗"
            else "遛狗 ${walks.size} 次" + walks.sumOf { it.durationMin ?: 0 }.takeIf { it > 0 }?.let { " · $it 分钟" }.orEmpty()
        )
    }
}

/** 花费：花了多少、和上一段比、花得最多的分类 */
@Composable
private fun SpendTile(
    expenses: List<Expense>,
    categories: List<ExpenseCategory>,
    span: ClosedRange<LocalDate>,
    prev: ClosedRange<LocalDate>,
    range: RecentRange,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val book = remember(categories) { CategoryBook(categories) }
    val now = remember(expenses, span) { expenses.filter { it.date in span } }
    val total = now.sumOf { it.amount }
    val before = remember(expenses, prev) { expenses.filter { it.date in prev }.sumOf { it.amount } }
    val top = now.groupBy { book.resolve(it.category) }.mapValues { (_, l) -> l.sumOf { it.amount } }.maxByOrNull { it.value }
    Tile("花费", Pastel.YELLOW, modifier, onClick) {
        Text(formatMoney(total), fontSize = 26.sp, fontWeight = FontWeight.Black, lineHeight = 28.sp, maxLines = 1)
        SmallLine(compareText(total, before, range.before, ::formatMoney), good = total < before - 0.005)
        Spacer(Modifier.height(4.dp))
        SmallLine(top?.let { (id, amount) -> book.of(id).let { "${it.emoji} 最多：${it.name} ${formatMoney(amount)}" } } ?: "${range.now}没花钱")
        SmallLine("共 ${now.size} 笔")
    }
}

/** 健康：体重变化 + 这段时间的健康记录 */
@Composable
private fun HealthTile(
    health: List<HealthRecord>,
    weights: List<WeightRecord>,
    span: ClosedRange<LocalDate>,
    range: RecentRange,
    today: LocalDate,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val latest = weights.lastOrNull()
    // 和这段时间开始前最后一次称的比
    val before = weights.lastOrNull { it.date.isBefore(span.start) }
    val records = health.filter { it.date in span }
    val next = health.mapNotNull { it.nextDate }.filter { !it.isBefore(today) }.minOrNull()
    Tile("健康", Pastel.BLUE, modifier, onClick) {
        if (latest == null) {
            BigNumber("—", " kg")
            SmallLine("还没称过体重")
        } else {
            BigNumber(formatNumber(latest.weightKg), " kg")
            val diff = before?.let { latest.weightKg - it.weightKg }
            SmallLine(
                when {
                    diff == null -> "${monthDay(latest.date)} 称的"
                    diff > 0.005 -> "比${range.before}前 +${formatNumber(diff)} kg"
                    diff < -0.005 -> "比${range.before}前 ${formatNumber(diff)} kg"
                    else -> "体重没变"
                }
            )
        }
        Spacer(Modifier.height(4.dp))
        SmallLine(if (records.isEmpty()) "${range.now}无健康记录" else "${range.now} ${records.size} 条：" + records.joinToString("、") { it.type.label })
        SmallLine(next?.let { "下次到期：${monthDay(it)}" } ?: "暂无到期事项")
    }
}

/** 相册：这段时间新放了几张，配几张小图 */
@Composable
private fun AlbumTile(album: List<AlbumItem>, span: ClosedRange<LocalDate>, range: RecentRange, modifier: Modifier, onClick: () -> Unit) {
    val app = LocalContext.current.applicationContext as PawApp
    val now = remember(album, span) { album.filter { it.takenAt.toLocalDate() in span } }
    // 这段没有新照片就显示最近的几张
    val shown = (now.ifEmpty { album }).take(4)
    Tile("相册", Pastel.PINK, modifier, onClick) {
        BigNumber("${now.size}", " 个新瞬间")
        SmallLine(
            if (now.isEmpty()) "${range.now}还没有"
            else listOfNotNull(
                now.count { it.type == AlbumItemType.PHOTO }.takeIf { it > 0 }?.let { "照片 $it" },
                now.count { it.type == AlbumItemType.LIVE }.takeIf { it > 0 }?.let { "实况 $it" },
                now.count { it.type == AlbumItemType.VIDEO }.takeIf { it > 0 }?.let { "视频 $it" },
            ).joinToString(" · ")
        )
        if (shown.isNotEmpty()) {
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                shown.forEach { item ->
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    ) {
                        AsyncImage(
                            model = remember(item.file) { app.photos.file(item.file) },
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                repeat(4 - shown.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
