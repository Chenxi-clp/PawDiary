package com.pawdiary.app.ui.common

import java.text.DecimalFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Period
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private val TIME = DateTimeFormatter.ofPattern("HH:mm")
private val WEEKDAYS = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

fun formatDate(date: LocalDate): String = date.format(DATE)
fun formatTime(time: LocalTime): String = time.format(TIME)
fun formatTime(time: LocalDateTime): String = time.format(TIME)

/** 周一 … 周日 */
fun weekdayName(date: LocalDate): String = WEEKDAYS[date.dayOfWeek.value - 1]

/** 11月22日（不是今年的带上年份） */
fun monthDay(date: LocalDate, today: LocalDate = LocalDate.now()): String =
    if (date.year == today.year) "${date.monthValue}月${date.dayOfMonth}日" else "${date.year}年${date.monthValue}月${date.dayOfMonth}日"

/** 今天 / 昨天 / 3 天前 */
fun daysAgoText(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (val d = daysBetween(date, today)) {
    0L -> "今天"
    1L -> "昨天"
    else -> "$d 天前"
}

/** 今天 / 昨天 / 11月22日 周六 / 2025年3月1日 周六 */
fun friendlyDate(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "今天"
    today.minusDays(1) -> "昨天"
    else -> {
        val day = if (date.year == today.year) "${date.monthValue}月${date.dayOfMonth}日"
        else "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
        "$day ${WEEKDAYS[date.dayOfWeek.value - 1]}"
    }
}

fun daysBetween(from: LocalDate, to: LocalDate): Long = ChronoUnit.DAYS.between(from, to)

/** 2岁3个月 / 5个月 / 20天 */
fun ageText(birthday: LocalDate, today: LocalDate = LocalDate.now()): String {
    if (birthday.isAfter(today)) return "还没出生"
    val p = Period.between(birthday, today)
    return when {
        p.years > 0 -> if (p.months > 0) "${p.years}岁${p.months}个月" else "${p.years}岁"
        p.months > 0 -> "${p.months}个月"
        else -> "${p.days}天"
    }
}

/** 从 [from] 到今天过了多久：1 年 5 个月 / 3 个月 / 12 天 */
fun sinceText(from: LocalDate, today: LocalDate = LocalDate.now()): String {
    if (from.isAfter(today)) return "还没到"
    val p = Period.between(from, today)
    return when {
        p.years > 0 -> if (p.months > 0) "${p.years} 年 ${p.months} 个月" else "${p.years} 年"
        p.months > 0 -> "${p.months} 个月"
        else -> "${p.days} 天"
    }
}

fun birthdayCountdown(birthday: LocalDate, today: LocalDate = LocalDate.now()): String {
    var next = birthday.withYear(today.year)
    if (next.isBefore(today)) next = birthday.withYear(today.year + 1)
    val days = daysBetween(today, next)
    val age = next.year - birthday.year
    return if (days == 0L) "今天是 ${age} 岁生日 🎂" else "距离 ${age} 岁生日还有 $days 天"
}

/** 今天 / 明天 / 还有 3 天 / 已过期 2 天 */
fun dueText(due: LocalDate, today: LocalDate = LocalDate.now()): String {
    val d = daysBetween(today, due)
    return when {
        d == 0L -> "今天"
        d == 1L -> "明天"
        d > 0 -> "还有 $d 天"
        else -> "已过期 ${-d} 天"
    }
}

fun formatNumber(value: Double): String = DecimalFormat("0.##").format(value)
fun formatMoney(value: Double): String = "¥" + DecimalFormat("#,##0.##").format(value)

// Material 日期选择器用的是 UTC 毫秒
fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
fun Long.utcMillisToDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
