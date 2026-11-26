package com.pawdiary.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** 一个频率目标现在完成得怎么样 */
data class GoalStatus(
    val goal: DailyGoal,
    /** 这个周期里已经做了几次（「每隔几天」的目标不看这个） */
    val done: Int,
    /** 上次做是哪天 */
    val lastDate: LocalDate?,
    /**
     * 每天 / 每周 / 每月：这个周期还剩几天（含今天）。
     * 每隔几天：离下次该做还有几天，0 是今天该做，负数是已经超了几天；从没做过是 null。
     */
    val daysLeft: Long?,
) {
    val finished: Boolean
        get() = when (goal.period) {
            GoalPeriod.INTERVAL -> daysLeft != null && daysLeft > 0
            else -> done >= goal.amount
        }

    /** 次数目标的进度 0～1，画进度条用（「每隔几天」的目标不画进度条） */
    val progress: Float
        get() = if (goal.period == GoalPeriod.INTERVAL) 0f else (done.toFloat() / goal.amount).coerceIn(0f, 1f)

    /** 越需要马上处理，数字越小（首页按这个排序） */
    val urgency: Int
        get() = when {
            goal.period == GoalPeriod.INTERVAL -> when {
                daysLeft == null || daysLeft <= 0 -> 0
                daysLeft <= 2 -> 2
                else -> 5
            }
            finished -> 5
            goal.period == GoalPeriod.DAY -> 1
            // 剩下的天数快不够做完了
            goal.amount - done >= (daysLeft ?: 0) -> 1
            else -> 3
        }
}

fun DailyGoal.describe(): String = when (period) {
    GoalPeriod.INTERVAL -> "每 $amount 天一次"
    else -> "${period.label} $amount 次"
}

/** 今天所在的周期（开始、结束两天都算在内）：今天 / 本周一到周日 / 本月 1 号到月底 */
fun GoalPeriod.window(today: LocalDate): Pair<LocalDate, LocalDate> = when (this) {
    GoalPeriod.DAY, GoalPeriod.INTERVAL -> today to today
    GoalPeriod.WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { it to it.plusDays(6) }
    GoalPeriod.MONTH -> today.withDayOfMonth(1) to today.with(TemporalAdjusters.lastDayOfMonth())
}

/** [logs] 可以是所有日常记录，这里会自己挑出对应事项的 */
fun goalStatus(goal: DailyGoal, logs: List<DailyLog>, today: LocalDate = LocalDate.now()): GoalStatus {
    val dates = logs.asSequence().filter { it.type == goal.type }.map { it.time.toLocalDate() }.filter { !it.isAfter(today) }.toList()
    val last = dates.maxOrNull()
    return if (goal.period == GoalPeriod.INTERVAL) {
        GoalStatus(goal, 0, last, last?.let { ChronoUnit.DAYS.between(today, it.plusDays(goal.amount.toLong())) })
    } else {
        val (start, end) = goal.period.window(today)
        GoalStatus(goal, dates.count { !it.isBefore(start) }, last, ChronoUnit.DAYS.between(today, end) + 1)
    }
}

/** 设目标时默认填的频率 */
fun DailyType.defaultGoal(dogId: Long): DailyGoal = when (this) {
    DailyType.FEED, DailyType.WALK, DailyType.POOP -> DailyGoal(dogId, this, GoalPeriod.DAY, 2)
    DailyType.PLAY, DailyType.MEDICINE -> DailyGoal(dogId, this, GoalPeriod.DAY, 1)
    DailyType.BATH -> DailyGoal(dogId, this, GoalPeriod.INTERVAL, 14)
    DailyType.GROOM -> DailyGoal(dogId, this, GoalPeriod.INTERVAL, 30)
    DailyType.OTHER -> DailyGoal(dogId, this, GoalPeriod.WEEK, 1)
}
