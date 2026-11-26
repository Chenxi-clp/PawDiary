package com.pawdiary.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.BodySize
import com.pawdiary.app.data.DailyLog
import com.pawdiary.app.data.DailyType
import com.pawdiary.app.data.Expense
import com.pawdiary.app.data.ExpenseCategory
import com.pawdiary.app.data.BuiltinCategory
import com.pawdiary.app.data.HealthRecord
import com.pawdiary.app.data.HealthType
import com.pawdiary.app.data.MILESTONE_PRESETS
import com.pawdiary.app.data.Milestone
import com.pawdiary.app.data.WeightRecord
import com.pawdiary.app.data.saveHealthRecord
import com.pawdiary.app.data.saveMeasurements
import com.pawdiary.app.data.saveMilestone
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.currentDogState
import com.pawdiary.app.ui.common.forDog
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.toState
import com.pawdiary.app.ui.daily.DailyLogEditor
import com.pawdiary.app.ui.daily.color
import com.pawdiary.app.ui.expense.ExpenseEditor
import com.pawdiary.app.ui.health.HealthRecordEditor
import com.pawdiary.app.ui.health.MeasureEditor
import com.pawdiary.app.ui.milestone.MilestoneEditor
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** 「记一笔」里点了「体重尺寸」：还没填任何东西，只知道是哪只狗 */
private data class NewMeasure(val dogId: Long)

/** 「记一笔」面板里除了日常打卡之外的几项 */
internal enum class QuickItem(val emoji: String, val label: String, val color: Color) {
    MEASURE("⚖️", "体重尺寸", Color(0xFF4FC3F7)),
    HEALTH("💉", "健康", Color(0xFFE57373)),
    EXPENSE("💰", "花费", Color(0xFFFFB74D)),
    MILESTONE("🎉", "第一次", Color(0xFFBA68C8)),
}

class QuickAddViewModel(private val app: PawApp) : ViewModel() {
    private val dog = app.currentDogState(viewModelScope)

    val dogName get() = dog.value?.name ?: "狗狗"

    /** 今天每种事项记了几次，按钮上显示角标 */
    val todayCounts = app.currentDog().forDog(emptyList()) {
        val today = LocalDate.now()
        app.db.dailyDao().observeBetween(it, today.atStartOfDay(), today.plusDays(1).atStartOfDay())
    }.map { logs -> logs.groupingBy { it.type }.eachCount() }.toState(viewModelScope, emptyMap())

    /** 还没记过的「第一次」，编辑框里给出这些建议 */
    val milestonePresets = app.currentDog().forDog(emptyList()) { app.db.milestoneDao().observe(it) }
        .map { done -> MILESTONE_PRESETS.filter { (_, title) -> done.none { it.title == title } } }
        .toState(viewModelScope, MILESTONE_PRESETS)

    val categories = app.db.categoryDao().observe().toState(viewModelScope, emptyList())

    private fun now() = LocalDateTime.now().withSecond(0).withNano(0)

    fun newLog(type: DailyType) = dog.value?.let { DailyLog(dogId = it.id, type = type, time = now()) }

    internal fun newItem(item: QuickItem): Any? {
        val id = dog.value?.id ?: return null
        val today = LocalDate.now()
        return when (item) {
            QuickItem.MEASURE -> NewMeasure(id)
            QuickItem.HEALTH -> HealthRecord(dogId = id, type = HealthType.VACCINE, title = "", date = today)
            QuickItem.EXPENSE -> Expense(dogId = id, category = BuiltinCategory.FOOD.name, amount = 0.0, date = today)
            QuickItem.MILESTONE -> Milestone(dogId = id, emoji = "⭐", title = "", date = today)
        }
    }

    fun saveLog(log: DailyLog) = viewModelScope.launch { app.db.dailyDao().upsert(log) }
    fun saveMeasurements(weight: WeightRecord?, size: BodySize?) = viewModelScope.launch { app.db.saveMeasurements(weight, size) }
    fun saveHealth(record: HealthRecord, cost: Double?) = viewModelScope.launch { app.db.saveHealthRecord(record, cost) }
    fun saveExpense(expense: Expense) = viewModelScope.launch { app.db.expenseDao().upsert(expense) }
    fun saveCategory(category: ExpenseCategory) = viewModelScope.launch { app.db.categoryDao().upsert(category) }
    fun saveMilestone(milestone: Milestone, photo: android.net.Uri?, removePhoto: Boolean) =
        viewModelScope.launch { app.saveMilestone(milestone, photo, removePhoto) }
}

/**
 * 点底部「记一笔」弹出的面板：先选记什么，再弹出对应的填写框。
 * 填写框在面板收起后才出现，所以放在面板外面。
 */
@Composable
fun QuickAdd(sheetOpen: Boolean, onSheetClose: () -> Unit) {
    val vm = pawViewModel { QuickAddViewModel(it) }
    val counts by vm.todayCounts.collectAsStateWithLifecycle()
    val presets by vm.milestonePresets.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editing by remember { mutableStateOf<Any?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    fun pick(target: Any?) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onSheetClose()
            editing = target
        }
    }

    fun saved() {
        editing = null
        Toast.makeText(context, "记好啦 🐾", Toast.LENGTH_SHORT).show()
    }

    if (sheetOpen) {
        ModalBottomSheet(onDismissRequest = onSheetClose, sheetState = sheetState) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 28.dp)) {
                Text("记一笔", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
                Text(
                    "给 ${vm.dogName} 记点什么？",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
                SheetLabel("日常打卡")
                DailyType.entries.chunked(4).forEach { row ->
                    Row {
                        row.forEach { type ->
                            QuickTile(type.emoji, type.label, type.color, counts[type] ?: 0, Modifier.weight(1f)) { pick(vm.newLog(type)) }
                        }
                    }
                }
                SheetLabel("其他")
                Row {
                    QuickItem.entries.forEach { item ->
                        QuickTile(item.emoji, item.label, item.color, 0, Modifier.weight(1f)) { pick(vm.newItem(item)) }
                    }
                }
            }
        }
    }

    when (val e = editing) {
        is DailyLog -> DailyLogEditor(e, onDismiss = { editing = null }, onSave = { vm.saveLog(it); saved() }, onDelete = null)
        is NewMeasure -> MeasureEditor(e.dogId, onDismiss = { editing = null }, onSave = { w, s -> vm.saveMeasurements(w, s); saved() })
        is HealthRecord -> HealthRecordEditor(
            e,
            onDismiss = { editing = null },
            onSave = { r, cost -> vm.saveHealth(r, cost); saved() },
            onDelete = null,
        )
        is Expense -> ExpenseEditor(
            e,
            categories = categories,
            onDismiss = { editing = null },
            onSave = { vm.saveExpense(it); saved() },
            onDelete = null,
            onSaveCategory = vm::saveCategory,
        )
        is Milestone -> MilestoneEditor(
            e,
            presets = presets,
            onDismiss = { editing = null },
            onSave = { m, photo, remove -> vm.saveMilestone(m, photo, remove); saved() },
            onDelete = null,
        )
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 6.dp),
    )
}

@Composable
private fun QuickTile(emoji: String, label: String, color: Color, count: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(color.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(emoji, fontSize = 24.sp)
            }
            if (count > 0) Badge(Modifier.align(Alignment.TopEnd)) { Text("$count") }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}
