package com.pawdiary.app.ui.reminders

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.Reminder
import com.pawdiary.app.data.RepeatRule
import com.pawdiary.app.data.completeReminder
import com.pawdiary.app.data.uncompleteReminder
import com.pawdiary.app.reminder.Notifications
import com.pawdiary.app.reminder.ReminderWorker
import com.pawdiary.app.ui.common.AddFab
import com.pawdiary.app.ui.common.ChipSelector
import com.pawdiary.app.ui.common.DateField
import com.pawdiary.app.ui.common.EditorDialog
import com.pawdiary.app.ui.common.EmptyState
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.SectionTitle
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.currentDogState
import com.pawdiary.app.ui.common.daysBetween
import com.pawdiary.app.ui.common.dueText
import com.pawdiary.app.ui.common.forDog
import com.pawdiary.app.ui.common.formatDate
import com.pawdiary.app.ui.common.listPadding
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.toState
import kotlinx.coroutines.launch
import java.time.LocalDate

class RemindersViewModel(private val app: PawApp) : ViewModel() {
    private val dog = app.currentDogState(viewModelScope)
    val reminders = app.currentDog().forDog(emptyList()) { app.db.reminderDao().observe(it) }.toState(viewModelScope, emptyList())

    fun newReminder(): Reminder? = dog.value?.let { Reminder(dogId = it.id, title = "", dueDate = LocalDate.now().plusDays(1)) }

    fun toggle(reminder: Reminder) = viewModelScope.launch {
        if (reminder.done) app.db.uncompleteReminder(reminder)
        else app.db.completeReminder(reminder)
    }

    fun save(reminder: Reminder) = viewModelScope.launch { app.db.reminderDao().upsert(reminder) }
    fun delete(reminder: Reminder) = viewModelScope.launch { app.db.reminderDao().delete(reminder) }
}

@Composable
fun RemindersScreen(onBack: () -> Unit) {
    val vm = pawViewModel { RemindersViewModel(it) }
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Reminder?>(null) }
    val pending = reminders.filter { !it.done }
    val done = reminders.filter { it.done }
    val context = LocalContext.current

    PawScaffold(
        title = "待办提醒",
        onBack = onBack,
        floatingActionButton = { AddFab("添加提醒") { editing = vm.newReminder() } },
    ) { padding ->
        LazyColumn(contentPadding = listPadding(padding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                    Text(
                        "每天上午 9 点左右会推送今天和明天的待办。部分手机（小米、华为、OPPO、vivo 等）需要在系统设置里允许「汪汪日记」通知和后台运行，才能准时收到。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = {
                            if (Notifications.canNotify(context)) {
                                ReminderWorker.testNow(context)
                                Toast.makeText(context, "已发送，请下拉通知栏查看", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "请先允许「汪汪日记」发送通知", Toast.LENGTH_LONG).show()
                                Notifications.openSettings(context)
                            }
                        },
                        contentPadding = PaddingValues(0.dp),
                    ) { Text("发一条测试通知") }
                }
            }
            if (reminders.isEmpty()) {
                item { EmptyState("⏰", "还没有提醒\n记录疫苗、驱虫时填写「下次时间」\n会自动生成提醒") }
            }
            items(pending, key = { it.id }) { r ->
                PawCard(Modifier.fillMaxWidth(), onClick = { editing = r }) { ReminderRow(r, onToggle = { vm.toggle(r) }) }
            }
            if (done.isNotEmpty()) {
                item { SectionTitle("已完成（${done.size}）", Modifier.padding(top = 12.dp, start = 4.dp)) }
                items(done, key = { it.id }) { r ->
                    PawCard(Modifier.fillMaxWidth(), onClick = { editing = r }) { ReminderRow(r, onToggle = { vm.toggle(r) }) }
                }
            }
        }
    }

    editing?.let { reminder ->
        ReminderEditor(
            initial = reminder,
            onDismiss = { editing = null },
            onSave = { vm.save(it); editing = null },
            onDelete = if (reminder.id != 0L) ({ vm.delete(reminder); editing = null }) else null,
        )
    }
}

/** 一条提醒：勾选框 + 标题 + 还剩几天 */
@Composable
fun ReminderRow(reminder: Reminder, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val today = LocalDate.now()
    val days = daysBetween(today, reminder.dueDate)
    val dueColor = when {
        reminder.done -> MaterialTheme.colorScheme.onSurfaceVariant
        days < 0 -> MaterialTheme.colorScheme.error
        days <= 1 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier
            .fillMaxWidth()
            .alpha(if (reminder.done) 0.6f else 1f)
            .padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = reminder.done, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f)) {
            Text(
                reminder.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                textDecoration = if (reminder.done) TextDecoration.LineThrough else null,
            )
            val sub = buildString {
                append(formatDate(reminder.dueDate))
                if (reminder.repeat != RepeatRule.NONE) append(" · ${reminder.repeat.label}")
            }
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!reminder.done) {
            Text(dueText(reminder.dueDate, today), style = MaterialTheme.typography.labelLarge, color = dueColor)
        }
    }
}

@Composable
private fun ReminderEditor(
    initial: Reminder,
    onDismiss: () -> Unit,
    onSave: (Reminder) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var title by remember { mutableStateOf(initial.title) }
    var dueDate by remember { mutableStateOf(initial.dueDate) }
    var repeat by remember { mutableStateOf(initial.repeat) }
    var note by remember { mutableStateOf(initial.note) }

    EditorDialog(
        title = if (initial.id == 0L) "添加提醒" else "编辑提醒",
        onDismiss = onDismiss,
        onDelete = onDelete,
        saveEnabled = title.isNotBlank(),
        onSave = { onSave(initial.copy(title = title.trim(), dueDate = dueDate, repeat = repeat, note = note.trim())) },
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("提醒什么") },
            placeholder = { Text("如：体外驱虫、买狗粮、洗澡") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        DateField("日期", dueDate, { it?.let { d -> dueDate = d } })
        Text("重复", style = MaterialTheme.typography.labelLarge)
        ChipSelector(RepeatRule.entries, repeat, { it.label }, { repeat = it })
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("备注") },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
