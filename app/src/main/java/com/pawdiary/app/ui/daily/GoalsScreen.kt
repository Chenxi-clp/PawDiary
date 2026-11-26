package com.pawdiary.app.ui.daily

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.DailyGoal
import com.pawdiary.app.data.DailyType
import com.pawdiary.app.data.GoalPeriod
import com.pawdiary.app.data.GoalStatus
import com.pawdiary.app.data.defaultGoal
import com.pawdiary.app.data.describe
import com.pawdiary.app.data.goalStatus
import com.pawdiary.app.ui.common.ChipSelector
import com.pawdiary.app.ui.common.EditorDialog
import com.pawdiary.app.ui.common.NumberField
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.currentDogState
import com.pawdiary.app.ui.common.daysAgoText
import com.pawdiary.app.ui.common.forDog
import com.pawdiary.app.ui.common.listPadding
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.toState
import kotlinx.coroutines.launch

class GoalsViewModel(private val app: PawApp) : ViewModel() {
    private val dog = app.currentDogState(viewModelScope)
    val goals = app.currentDog().forDog(emptyList()) { app.db.goalDao().observe(it) }.toState(viewModelScope, emptyList())
    val logs = app.currentDog().forDog(emptyList()) { app.db.dailyDao().observe(it) }.toState(viewModelScope, emptyList())

    fun newGoal(type: DailyType): DailyGoal? = dog.value?.let { type.defaultGoal(it.id) }
    fun save(goal: DailyGoal) = viewModelScope.launch { app.db.goalDao().upsert(goal) }
    fun delete(goal: DailyGoal) = viewModelScope.launch { app.db.goalDao().delete(goal) }
}

/** 频率目标设置页：每种日常事项一行，点开设频率 */
@Composable
fun GoalsScreen(onBack: () -> Unit) {
    val vm = pawViewModel { GoalsViewModel(it) }
    val goals by vm.goals.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Pair<DailyGoal, Boolean>?>(null) }

    PawScaffold(title = "频率目标", onBack = onBack) { padding ->
        LazyColumn(contentPadding = listPadding(padding, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text(
                    "给日常事项定个频率，首页的「坚持打卡」会显示进度，快到时间或者超时了会标出来。只在 App 里提醒，不会发手机通知。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
            items(DailyType.entries) { type ->
                val goal = goals.firstOrNull { it.type == type }
                PawCard(
                    Modifier.fillMaxWidth(),
                    onClick = { (goal?.let { it to false } ?: vm.newGoal(type)?.let { it to true })?.let { editing = it } },
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        DailyTypeIcon(type)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(type.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                goal?.let { "${it.describe()} · ${goalStatus(it, logs).text()}" } ?: "未设置",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (goal != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    editing?.let { (goal, isNew) ->
        GoalEditor(
            initial = goal,
            onDismiss = { editing = null },
            onSave = { vm.save(it); editing = null },
            onDelete = if (!isNew) ({ vm.delete(goal); editing = null }) else null,
        )
    }
}

@Composable
private fun GoalEditor(initial: DailyGoal, onDismiss: () -> Unit, onSave: (DailyGoal) -> Unit, onDelete: (() -> Unit)?) {
    var period by remember { mutableStateOf(initial.period) }
    var amount by remember { mutableStateOf(initial.amount.toString()) }
    val value = amount.toIntOrNull()?.takeIf { it in 1..365 }
    val interval = period == GoalPeriod.INTERVAL

    EditorDialog(
        title = "${initial.type.emoji} ${initial.type.label}的频率",
        onDismiss = onDismiss,
        onDelete = onDelete,
        saveEnabled = value != null,
        onSave = { value?.let { onSave(initial.copy(period = period, amount = it)) } },
    ) {
        ChipSelector(GoalPeriod.entries, period, { it.label }, { period = it })
        NumberField(
            if (interval) "隔几天一次" else "${period.label}几次",
            amount,
            { amount = it },
            suffix = if (interval) "天" else "次",
            decimal = false,
        )
        Text(
            value?.let { "即：" + initial.copy(period = period, amount = it).describe() } ?: "请填 1～365 之间的数字",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        if (onDelete != null) {
            Text(
                "不想要这个目标了，点左下角「删除」。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 进度说明：今天 1/2 次 / 本周已完成 / 还有 3 天 / 该洗澡啦 */
fun GoalStatus.text(): String {
    val label = goal.type.label
    return when (goal.period) {
        GoalPeriod.DAY -> if (finished) "今天已完成 ✓" else "今天 $done/${goal.amount} 次，还差 ${goal.amount - done} 次"
        GoalPeriod.WEEK, GoalPeriod.MONTH -> {
            val name = if (goal.period == GoalPeriod.WEEK) "本周" else "本月"
            if (finished) "${name}已完成 ✓（$done 次）" else "$name $done/${goal.amount} 次 · 还剩 $daysLeft 天"
        }
        GoalPeriod.INTERVAL -> {
            val left = daysLeft
            val last = lastDate?.let { "上次$label：${daysAgoText(it)}" }
            when {
                last == null || left == null -> "还没记录过$label"
                left > 1 -> "$last · 还有 $left 天"
                left == 1L -> "$last · 明天该${label}了"
                left == 0L -> "今天该${label}啦"
                else -> "该${label}啦，已经超了 ${-left} 天"
            }
        }
    }
}

/** 首页「坚持打卡」里的一行：事项、进度条、说明，右边一个「记一笔」 */
@Composable
fun GoalStatusRow(status: GoalStatus, onAdd: () -> Unit) {
    val type = status.goal.type
    val color = when {
        status.finished -> MaterialTheme.colorScheme.tertiary
        status.urgency == 0 -> MaterialTheme.colorScheme.error
        status.urgency <= 2 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        DailyTypeIcon(type)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(type.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "  ${status.goal.describe()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // 「每隔几天」的目标不画进度条，只看还剩几天
            if (status.goal.period != GoalPeriod.INTERVAL) {
                LinearProgressIndicator(
                    progress = { status.progress },
                    color = if (status.finished) MaterialTheme.colorScheme.tertiary else type.color,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                )
            }
            Text(status.text(), style = MaterialTheme.typography.bodySmall, color = color)
        }
        Spacer(Modifier.width(8.dp))
        if (status.finished && status.goal.period != GoalPeriod.INTERVAL) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = "已完成",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier
                    .padding(8.dp)
                    .size(24.dp),
            )
        } else {
            FilledTonalIconButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = "记一笔${type.label}")
            }
        }
    }
}
