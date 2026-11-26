package com.pawdiary.app.ui.expense

import com.pawdiary.app.data.Expense
import com.pawdiary.app.ui.common.daysBetween
import com.pawdiary.app.ui.common.formatMoney
import com.pawdiary.app.ui.common.monthDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.roundToInt

/** 按什么时间段看 */
enum class PeriodKind(val label: String) {
    WEEK("周"),
    MONTH("月"),
    YEAR("年"),
    CUSTOM("自选"),
}

/** 一段时间（开始、结束两天都算） */
data class Span(val start: LocalDate, val end: LocalDate) {
    val days: Long get() = daysBetween(start, end) + 1
    operator fun contains(date: LocalDate) = !date.isBefore(start) && !date.isAfter(end)
}

/** [anchor] 所在的那一周 / 月 / 年 */
fun PeriodKind.span(anchor: LocalDate, custom: Span): Span = when (this) {
    PeriodKind.WEEK -> anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { Span(it, it.plusDays(6)) }
    PeriodKind.MONTH -> Span(anchor.withDayOfMonth(1), anchor.with(TemporalAdjusters.lastDayOfMonth()))
    PeriodKind.YEAR -> Span(anchor.withDayOfYear(1), anchor.with(TemporalAdjusters.lastDayOfYear()))
    PeriodKind.CUSTOM -> custom
}

/** 往前 / 往后翻一个周期 */
fun PeriodKind.shift(anchor: LocalDate, by: Long): LocalDate = when (this) {
    PeriodKind.WEEK -> anchor.plusWeeks(by)
    PeriodKind.MONTH -> anchor.plusMonths(by)
    PeriodKind.YEAR -> anchor.plusYears(by)
    PeriodKind.CUSTOM -> anchor
}

/** 用来对比的「上一段」：上周 / 上个月 / 去年 / 自选的话是紧挨着的前面同样长的一段 */
fun PeriodKind.previous(span: Span): Span = when (this) {
    PeriodKind.WEEK -> Span(span.start.minusWeeks(1), span.end.minusWeeks(1))
    PeriodKind.MONTH -> span.start.minusMonths(1).let { Span(it, it.with(TemporalAdjusters.lastDayOfMonth())) }
    PeriodKind.YEAR -> Span(span.start.minusYears(1), span.end.minusYears(1))
    PeriodKind.CUSTOM -> Span(span.start.minusDays(span.days), span.start.minusDays(1))
}

/** 「本月 / 这个月」「上个月 / 前一个月」这类叫法 */
fun PeriodKind.names(isCurrent: Boolean): Pair<String, String> = when (this) {
    PeriodKind.WEEK -> if (isCurrent) "本周" to "上周" else "这周" to "前一周"
    PeriodKind.MONTH -> if (isCurrent) "本月" to "上个月" else "这个月" to "前一个月"
    PeriodKind.YEAR -> if (isCurrent) "今年" to "去年" else "这一年" to "前一年"
    PeriodKind.CUSTOM -> "这段时间" to "前一段"
}

fun PeriodKind.title(span: Span, today: LocalDate): String = when (this) {
    PeriodKind.MONTH -> "${span.start.year}年${span.start.monthValue}月"
    PeriodKind.YEAR -> "${span.start.year}年"
    else -> "${monthDay(span.start, today)} – ${monthDay(span.end, today)}"
}

/** 一段时间里的花费，算好总数和各分类 */
class SpendStats(val span: Span, all: List<Expense>, book: CategoryBook) {
    val items = all.filter { it.date in span }
    val total = items.sumOf { it.amount }
    /** 分类 id → 花了多少，从多到少 */
    val byCategory: List<Pair<String, Double>> = items.groupBy { book.resolve(it.category) }
        .mapValues { (_, list) -> list.sumOf { it.amount } }
        .toList()
        .sortedByDescending { it.second }

    fun amountOf(categoryId: String) = byCategory.firstOrNull { it.first == categoryId }?.second ?: 0.0

    /** 到今天为止过了几天（整段都在过去就是全部天数），算日均用 */
    fun elapsedDays(today: LocalDate): Long = when {
        today.isBefore(span.start) -> 0
        today.isAfter(span.end) -> span.days
        else -> daysBetween(span.start, today) + 1
    }
}

/** 走势图上的一个点：一天或一个月 */
data class ChartPoint(val start: LocalDate, val label: String, val amount: Double, val future: Boolean)

/** 两个月以内按天，再长按月 */
fun chartPoints(span: Span, items: List<Expense>, today: LocalDate): List<ChartPoint> =
    if (span.days <= 62) {
        val byDay = items.groupBy { it.date }
        generateSequence(span.start) { it.plusDays(1) }.takeWhile { !it.isAfter(span.end) }
            .map { d -> ChartPoint(d, "${d.monthValue}月${d.dayOfMonth}日", byDay[d].orEmpty().sumOf { it.amount }, d.isAfter(today)) }
            .toList()
    } else {
        val byMonth = items.groupBy { YearMonth.from(it.date) }
        generateSequence(YearMonth.from(span.start)) { it.plusMonths(1) }.takeWhile { !it.isAfter(YearMonth.from(span.end)) }
            .map { m -> ChartPoint(m.atDay(1), "${m.year}年${m.monthValue}月", byMonth[m].orEmpty().sumOf { it.amount }, m.atDay(1).isAfter(today)) }
            .toList()
    }

/** 「花费分析」里的几句话：花在哪、和上一段比、最大一笔、日均 */
fun spendInsights(
    current: SpendStats,
    previous: SpendStats,
    names: Pair<String, String>,
    book: CategoryBook,
    today: LocalDate,
): List<String> {
    if (current.items.isEmpty()) {
        return listOf(if (previous.total > 0) "${names.first}还没有花费，${names.second}花了 ${formatMoney(previous.total)}" else "${names.first}还没有花费记录")
    }
    val (now, before) = names
    val lines = mutableListOf<String>()

    current.byCategory.firstOrNull()?.let { (id, amount) ->
        val c = book.of(id)
        val share = (amount / current.total * 100).roundToInt()
        lines += if (current.byCategory.size == 1) "全部花在了 ${c.emoji}${c.name}" else "花得最多的是 ${c.emoji}${c.name}：${formatMoney(amount)}，占 $share%"
    }

    val diff = current.total - previous.total
    if (previous.total > 0) {
        val pct = (abs(diff) / previous.total * 100).roundToInt()
        val main = (current.byCategory.map { it.first } + previous.byCategory.map { it.first }).distinct()
            .map { it to current.amountOf(it) - previous.amountOf(it) }
            .maxByOrNull { if (diff >= 0) it.second else -it.second }
        lines += when {
            abs(diff) < 0.005 -> "和${before}花得一样多"
            diff > 0 -> "比${before}多花了 ${formatMoney(diff)}（+$pct%）" +
                (main?.takeIf { it.second > 0 }?.let { "，主要多在 ${book.of(it.first).name}（+${formatMoney(it.second)}）" } ?: "")
            else -> "比${before}少花了 ${formatMoney(-diff)}（-$pct%）" +
                (main?.takeIf { it.second < 0 }?.let { "，主要省在 ${book.of(it.first).name}（-${formatMoney(-it.second)}）" } ?: "") + " 👍"
        }
    } else {
        lines += "${before}没有花费记录，没法对比"
    }

    current.items.maxByOrNull { it.amount }?.let { e ->
        val c = book.of(e.category)
        lines += "最大一笔：${monthDay(e.date, today)} ${c.name} ${formatMoney(e.amount)}" + (e.note.takeIf { it.isNotBlank() }?.let { "（$it）" } ?: "")
    }

    val days = current.elapsedDays(today)
    if (days > 1) lines += "${now}平均每天 ${formatMoney(current.total / days)}，一共记了 ${current.items.size} 笔"
    return lines
}
