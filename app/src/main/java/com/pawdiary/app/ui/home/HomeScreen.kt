package com.pawdiary.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pawdiary.app.PawApp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.OutlinedTextField
import com.pawdiary.app.ui.theme.ledge
import com.pawdiary.app.ui.theme.container
import com.pawdiary.app.ui.theme.Pastel
import com.pawdiary.app.ui.common.EditorDialog
import com.pawdiary.app.data.Setting
import com.pawdiary.app.data.DailyLog
import com.pawdiary.app.data.DailyType
import com.pawdiary.app.data.Dog
import com.pawdiary.app.data.GoalStatus
import com.pawdiary.app.data.eatenFoods
import com.pawdiary.app.ui.food.FoodSearchEntry
import com.pawdiary.app.data.SETTING_MONTHLY_BUDGET
import com.pawdiary.app.data.NeuterStatus
import com.pawdiary.app.data.Reminder
import com.pawdiary.app.data.completeReminder
import com.pawdiary.app.data.goalStatus
import com.pawdiary.app.ui.common.DogAvatar
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawDivider
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.SectionTitle
import com.pawdiary.app.ui.common.ageText
import com.pawdiary.app.ui.common.birthdayCountdown
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.daysBetween
import com.pawdiary.app.ui.common.forDog
import com.pawdiary.app.ui.common.formatMoney
import com.pawdiary.app.ui.common.formatNumber
import com.pawdiary.app.ui.common.listPadding
import com.pawdiary.app.ui.common.monthDay
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.toState
import com.pawdiary.app.ui.common.weekdayName
import com.pawdiary.app.ui.daily.DailyLogEditor
import com.pawdiary.app.ui.daily.DailyLogRow
import com.pawdiary.app.ui.daily.GoalStatusRow
import com.pawdiary.app.ui.daily.color
import com.pawdiary.app.ui.reminders.ReminderRow
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class HomeViewModel(private val app: PawApp) : ViewModel() {
    private val db = app.db
    private val dog = app.currentDog()
    private val today = LocalDate.now()
    private val monthStart = today.withDayOfMonth(1)

    val todayLogs = dog.forDog(emptyList()) {
        db.dailyDao().observeBetween(it, today.atStartOfDay(), today.plusDays(1).atStartOfDay())
    }.toState(viewModelScope, emptyList())
    val reminders = dog.forDog(emptyList()) { db.reminderDao().observePending(it) }.toState(viewModelScope, emptyList())
    val latestWeight = dog.forDog(null) { db.weightDao().observeLatest(it) }.toState(viewModelScope, null)
    val monthExpense = dog.forDog(0.0) { db.expenseDao().observeSum(it, monthStart, monthStart.plusMonths(1)) }.toState(viewModelScope, 0.0)
    /** 首页名片上的「注意」：我家不能吃的 + 误食过的 */
    val attention = dog.forDog(emptyList()) { id ->
        combine(db.foodDao().observe(), db.healthDao().observe(id)) { foods, health ->
            val eaten = eatenFoods(foods, health)
            foods.filter { it.mine }.map { f -> f.name + if (f.myNote.isNotBlank()) "（${f.myNote}）" else "" } +
                eaten.keys.filter { !it.mine }.map { "吃过${it.name}" }
        }
    }.toState(viewModelScope, emptyList())
    // 「最近」用
    val allLogs = dog.forDog(emptyList()) { db.dailyDao().observe(it) }.toState(viewModelScope, emptyList())
    val health = dog.forDog(emptyList()) { db.healthDao().observe(it) }.toState(viewModelScope, emptyList())
    val weights = dog.forDog(emptyList()) { db.weightDao().observe(it) }.toState(viewModelScope, emptyList())
    val album = dog.forDog(emptyList()) { db.albumDao().observe(it) }.toState(viewModelScope, emptyList())
    val expenses = dog.forDog(emptyList()) { db.expenseDao().observeAll(it) }.toState(viewModelScope, emptyList())
    val categories = db.categoryDao().observe().toState(viewModelScope, emptyList())
    val customGreetings = db.settingDao().observe(SETTING_CUSTOM_GREETINGS)
        .map { it?.lines()?.map(String::trim)?.filter(String::isNotEmpty).orEmpty() }
        .toState(viewModelScope, emptyList())

    fun saveGreetings(lines: List<String>) = viewModelScope.launch {
        if (lines.isEmpty()) db.settingDao().delete(SETTING_CUSTOM_GREETINGS)
        else db.settingDao().upsert(Setting(SETTING_CUSTOM_GREETINGS, lines.joinToString("\n")))
    }

    val budget = db.settingDao().observe(SETTING_MONTHLY_BUDGET).map { it?.toDoubleOrNull() }.toState(viewModelScope, null)
    val albumCount = dog.forDog(0) { db.albumDao().observeCount(it) }.toState(viewModelScope, 0)

    /** 频率目标的进度，最需要处理的排前面 */
    val goalStatuses = dog.forDog(emptyList()) { id ->
        combine(db.goalDao().observe(id), db.dailyDao().observe(id)) { goals, logs ->
            val now = LocalDate.now()
            goals.map { goalStatus(it, logs, now) }.sortedWith(compareBy({ it.urgency }, { it.goal.type }))
        }
    }.toState(viewModelScope, emptyList())

    fun saveLog(log: DailyLog) = viewModelScope.launch { db.dailyDao().upsert(log) }
    fun deleteLog(log: DailyLog) = viewModelScope.launch { db.dailyDao().delete(log) }
    fun complete(reminder: Reminder) = viewModelScope.launch { db.completeReminder(reminder) }
}

@Composable
fun HomeScreen(
    dog: Dog,
    onEditProfile: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExpense: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenHealth: () -> Unit,
    onOpenAlbum: () -> Unit,
    onOpenFoodSearch: () -> Unit,
    onOpenFoods: () -> Unit,
    onOpenDaily: () -> Unit,
) {
    val vm = pawViewModel { HomeViewModel(it) }
    val todayLogs by vm.todayLogs.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val latestWeight by vm.latestWeight.collectAsStateWithLifecycle()
    val monthExpense by vm.monthExpense.collectAsStateWithLifecycle()
    val budget by vm.budget.collectAsStateWithLifecycle()
    val attention by vm.attention.collectAsStateWithLifecycle()
    val allLogs by vm.allLogs.collectAsStateWithLifecycle()
    val health by vm.health.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val album by vm.album.collectAsStateWithLifecycle()
    val expenses by vm.expenses.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val customGreetings by vm.customGreetings.collectAsStateWithLifecycle()
    var greetingOffset by rememberSaveable { mutableIntStateOf(0) }
    var editingGreetings by remember { mutableStateOf(false) }
    val albumCount by vm.albumCount.collectAsStateWithLifecycle()
    val goalStatuses by vm.goalStatuses.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<DailyLog?>(null) }

    val today = LocalDate.now()
    val urgentCount = reminders.count { daysBetween(today, it.dueDate) <= 1 }

    PawScaffold(
        title = "汪汪日记",
        subtitle = "${monthDay(today)} ${weekdayName(today)}",
        actions = {
            IconButton(onClick = onOpenReminders) {
                BadgedBox(badge = { if (urgentCount > 0) Badge { Text("$urgentCount") } }) {
                    Icon(Icons.Filled.Notifications, contentDescription = "待办提醒")
                }
            }
            IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "设置") }
        },
    ) { padding ->
        LazyColumn(contentPadding = listPadding(padding, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { DogCard(dog, attention, onEditProfile, onOpenFoods) }
            item {
                GreetingCard(
                    text = greetingFor(dog, LocalDate.now(), customGreetings, greetingOffset),
                    onNext = { greetingOffset++ },
                    onEdit = { editingGreetings = true },
                )
            }
            item { FoodSearchEntry(onOpenFoodSearch) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("最新体重", latestWeight?.let { "${formatNumber(it.weightKg)} kg" } ?: "—", Modifier.weight(1f), onOpenHealth)
                    StatCard(
                        "本月花费",
                        formatMoney(monthExpense),
                        Modifier.weight(1f),
                        onOpenExpense,
                        // 设了预算就在下面写还剩多少，超了标红
                        note = budget?.let { b -> if (monthExpense > b + 0.005) "超预算 ${formatMoney(monthExpense - b)}" else "还剩 ${formatMoney(b - monthExpense)}" },
                        noteIsWarning = budget?.let { monthExpense > it + 0.005 } ?: false,
                    )
                    StatCard("相册", "$albumCount 个", Modifier.weight(1f), onOpenAlbum)
                }
            }
            item {
                RecentCard(
                    logs = allLogs,
                    health = health,
                    weights = weights,
                    album = album,
                    expenses = expenses,
                    categories = categories,
                    onOpenDaily = onOpenDaily,
                    onOpenHealth = onOpenHealth,
                    onOpenAlbum = onOpenAlbum,
                    onOpenExpense = onOpenExpense,
                )
            }
            item {
                GoalCard(
                    goalStatuses,
                    onAdd = { type -> editing = DailyLog(dogId = dog.id, type = type, time = LocalDateTime.now().withSecond(0).withNano(0)) },
                    onOpenGoals = onOpenGoals,
                )
            }
            item { TodayCard(todayLogs, onLogClick = { editing = it }) }
            item { ReminderCard(reminders.take(3), onDone = vm::complete, onSeeAll = onOpenReminders) }
        }
    }

    if (editingGreetings) {
        GreetingsEditor(customGreetings, onDismiss = { editingGreetings = false }, onSave = { vm.saveGreetings(it); editingGreetings = false })
    }
    editing?.let { log ->
        DailyLogEditor(
            initial = log,
            onDismiss = { editing = null },
            onSave = { vm.saveLog(it); editing = null },
            onDelete = if (log.id != 0L) ({ vm.deleteLog(log); editing = null }) else null,
        )
    }
}

@Composable
private fun DogCard(dog: Dog, attention: List<String>, onEdit: () -> Unit, onOpenFoods: () -> Unit) {
    val today = LocalDate.now()
    PawCard(Modifier.fillMaxWidth(), onClick = onEdit) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DogAvatar(dog, 72.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(dog.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (dog.gender.symbol.isNotEmpty()) {
                            Text(
                                " ${dog.gender.symbol}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    val info = listOfNotNull(
                        dog.breed.takeIf { it.isNotBlank() },
                        dog.birthday?.let { ageText(it, today) },
                        NeuterStatus.YES.label.takeIf { dog.neutered == NeuterStatus.YES },
                    )
                    if (info.isNotEmpty()) {
                        Text(info.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    dog.adoptDate?.let {
                        Text(
                            "陪伴你的第 ${daysBetween(it, today) + 1} 天",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Icon(Icons.Filled.Edit, contentDescription = "编辑档案", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            dog.birthday?.let {
                Spacer(Modifier.height(12.dp))
                Text(
                    "🎂 ${birthdayCountdown(it, today)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            if (attention.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "⚠️ 注意：" + attention.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .clickable(onClick = onOpenFoods)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    note: String? = null,
    noteIsWarning: Boolean = false,
) {
    PawCard(modifier, onClick = onClick) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 14.dp)) {
            Text("$label ›", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 1)
            // 没有小字的卡片也空一行，三张卡片一样高
            Text(
                note ?: " ",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (noteIsWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TodayCard(logs: List<DailyLog>, onLogClick: (DailyLog) -> Unit) {
    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 12.dp)) {
            SectionTitle(if (logs.isEmpty()) "今天" else "今天 · ${logs.size} 条", Modifier.padding(horizontal = 16.dp))
            if (logs.isEmpty()) {
                Text(
                    "还没有记录",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            } else {
                logs.forEachIndexed { index, log ->
                    DailyLogRow(log, onClick = { onLogClick(log) })
                    if (index < logs.lastIndex) PawDivider(Modifier.padding(start = 64.dp, end = 16.dp))
                }
            }
        }
    }
}

/** 坚持打卡：频率目标的进度（只在这里提醒，不发手机通知） */
@Composable
private fun GoalCard(statuses: List<GoalStatus>, onAdd: (DailyType) -> Unit, onOpenGoals: () -> Unit) {
    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            SectionTitle("坚持打卡", Modifier.padding(start = 16.dp, end = 4.dp)) {
                TextButton(onClick = onOpenGoals) { Text(if (statuses.isEmpty()) "去设置" else "设置") }
            }
            statuses.forEach { status -> GoalStatusRow(status, onAdd = { onAdd(status.goal.type) }) }
        }
    }
}

@Composable
private fun ReminderCard(reminders: List<Reminder>, onDone: (Reminder) -> Unit, onSeeAll: () -> Unit) {
    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            SectionTitle("待办提醒", Modifier.padding(start = 16.dp, end = 4.dp)) {
                TextButton(onClick = onSeeAll) { Text("全部") }
            }
            if (reminders.isEmpty()) {
                Text(
                    "暂无待办，一切安好 ✨",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            } else {
                reminders.forEach { r -> ReminderRow(r, onToggle = { onDone(r) }) }
            }
        }
    }
}

/** 每天一句 */
@Composable
private fun GreetingCard(text: String, onNext: () -> Unit, onEdit: () -> Unit) {
    PawCard(Modifier.fillMaxWidth(), color = Pastel.PEACH.container, ledgeColor = Pastel.PEACH.ledge) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 4.dp)) {
            Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onEdit) { Text("✏️ 自己写") }
                TextButton(onClick = onNext) { Text("🔄 换一句") }
            }
        }
    }
}

/** 自己写的祝福，一行一句，和自带的一起每天轮换 */
@Composable
private fun GreetingsEditor(current: List<String>, onDismiss: () -> Unit, onSave: (List<String>) -> Unit) {
    var text by remember { mutableStateOf(current.joinToString("\n")) }
    EditorDialog(
        title = "自己写的祝福",
        onDismiss = onDismiss,
        onSave = { onSave(text.lines().map(String::trim).filter(String::isNotEmpty)) },
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("一行一句") },
            minLines = 6,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
