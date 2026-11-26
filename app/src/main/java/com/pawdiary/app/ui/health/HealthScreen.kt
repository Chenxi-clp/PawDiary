package com.pawdiary.app.ui.health

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.BodySize
import com.pawdiary.app.data.HealthRecord
import com.pawdiary.app.data.HealthType
import com.pawdiary.app.data.WeightRecord
import com.pawdiary.app.data.saveHealthRecord
import com.pawdiary.app.ui.common.AddFab
import com.pawdiary.app.ui.common.ChipSelector
import com.pawdiary.app.ui.common.DateField
import com.pawdiary.app.ui.common.EditorDialog
import com.pawdiary.app.ui.common.EmojiBadge
import com.pawdiary.app.ui.common.EmptyState
import com.pawdiary.app.ui.common.NumberField
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.SectionTitle
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.currentDogState
import com.pawdiary.app.ui.common.daysBetween
import com.pawdiary.app.ui.common.dueText
import com.pawdiary.app.ui.common.forDog
import com.pawdiary.app.ui.common.formatDate
import com.pawdiary.app.ui.common.formatNumber
import com.pawdiary.app.ui.common.friendlyDate
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.toState
import kotlinx.coroutines.launch
import java.time.LocalDate

class HealthViewModel(private val app: PawApp) : ViewModel() {
    private val dog = app.currentDogState(viewModelScope)
    val records = app.currentDog().forDog(emptyList()) { app.db.healthDao().observe(it) }.toState(viewModelScope, emptyList())
    val weights = app.currentDog().forDog(emptyList()) { app.db.weightDao().observe(it) }.toState(viewModelScope, emptyList())
    val sizes = app.currentDog().forDog(emptyList()) { app.db.bodySizeDao().observe(it) }.toState(viewModelScope, emptyList())

    fun newRecord(): HealthRecord? =
        dog.value?.let { HealthRecord(dogId = it.id, type = HealthType.VACCINE, title = "", date = LocalDate.now()) }

    fun newWeight(): WeightRecord? = dog.value?.let { WeightRecord(dogId = it.id, date = LocalDate.now(), weightKg = 0.0) }
    fun newSize(): BodySize? = dog.value?.let { BodySize(dogId = it.id, date = LocalDate.now()) }

    fun saveRecord(record: HealthRecord, cost: Double?) = viewModelScope.launch { app.db.saveHealthRecord(record, cost) }
    fun deleteRecord(record: HealthRecord) = viewModelScope.launch { app.db.healthDao().delete(record) }
    fun saveWeight(record: WeightRecord) = viewModelScope.launch { app.db.weightDao().upsert(record) }
    fun deleteWeight(record: WeightRecord) = viewModelScope.launch { app.db.weightDao().delete(record) }
    fun saveSize(size: BodySize) = viewModelScope.launch { app.db.bodySizeDao().upsert(size) }
    fun deleteSize(size: BodySize) = viewModelScope.launch { app.db.bodySizeDao().delete(size) }
}

@Composable
fun HealthScreen(onOpenVetSummary: () -> Unit) {
    val vm = pawViewModel { HealthViewModel(it) }
    val records by vm.records.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val sizes by vm.sizes.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editingRecord by remember { mutableStateOf<HealthRecord?>(null) }
    var editingWeight by remember { mutableStateOf<WeightRecord?>(null) }
    var editingSize by remember { mutableStateOf<BodySize?>(null) }

    PawScaffold(
        title = "健康",
        actions = { TextButton(onClick = onOpenVetSummary) { Text("📋 就医摘要") } },
        floatingActionButton = {
            when (tab) {
                0 -> AddFab("添加记录") { editingRecord = vm.newRecord() }
                1 -> AddFab("记体重") { editingWeight = vm.newWeight() }
                else -> AddFab("记尺寸") { editingSize = vm.newSize() }
            }
        },
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                val unselected = MaterialTheme.colorScheme.onSurfaceVariant
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("健康记录") }, unselectedContentColor = unselected)
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("体重") }, unselectedContentColor = unselected)
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("尺寸") }, unselectedContentColor = unselected)
            }
            when (tab) {
                0 -> RecordList(records, onClick = { editingRecord = it })
                1 -> WeightList(weights, onClick = { editingWeight = it })
                else -> BodySizeList(sizes, onClick = { editingSize = it })
            }
        }
    }

    editingRecord?.let { record ->
        HealthRecordEditor(
            initial = record,
            onDismiss = { editingRecord = null },
            onSave = { r, cost -> vm.saveRecord(r, cost); editingRecord = null },
            onDelete = if (record.id != 0L) ({ vm.deleteRecord(record); editingRecord = null }) else null,
        )
    }
    editingWeight?.let { record ->
        WeightEditor(
            initial = record,
            onDismiss = { editingWeight = null },
            onSave = { vm.saveWeight(it); editingWeight = null },
            onDelete = if (record.id != 0L) ({ vm.deleteWeight(record); editingWeight = null }) else null,
        )
    }
    editingSize?.let { size ->
        BodySizeEditor(
            initial = size,
            onDismiss = { editingSize = null },
            onSave = { vm.saveSize(it); editingSize = null },
            onDelete = if (size.id != 0L) ({ vm.deleteSize(size); editingSize = null }) else null,
        )
    }
}

// ---------------- 健康记录 ----------------

@Composable
private fun RecordList(records: List<HealthRecord>, onClick: (HealthRecord) -> Unit) {
    if (records.isEmpty()) {
        EmptyState("💉", "还没有健康记录\n疫苗、驱虫、体检、看病都可以记在这里\n填了「下次时间」会自动提醒你")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { LastTimeCard(records) }
        items(records, key = { it.id }) { record -> RecordCard(record, onClick = { onClick(record) }) }
    }
}

/** 一眼看到上次疫苗 / 驱虫是什么时候 */
@Composable
private fun LastTimeCard(records: List<HealthRecord>) {
    val today = LocalDate.now()
    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle("最近一次")
            listOf(HealthType.VACCINE, HealthType.DEWORM_IN, HealthType.DEWORM_OUT).forEach { type ->
                val last = records.firstOrNull { it.type == type }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${type.emoji} ${type.label}", modifier = Modifier.width(110.dp))
                    Text(
                        when {
                            last == null -> "暂无记录"
                            last.date == today -> "${formatDate(last.date)}（今天）"
                            else -> "${formatDate(last.date)}（${daysBetween(last.date, today)} 天前）"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordCard(record: HealthRecord, onClick: () -> Unit) {
    PawCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            EmojiBadge(record.type.emoji)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(record.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "${record.type.label} · ${formatDate(record.date)}" + if (record.hospital.isNotBlank()) " · ${record.hospital}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                record.nextDate?.let {
                    Text(
                        "下次：${formatDate(it)}（${dueText(it)}）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (record.note.isNotBlank()) {
                    Text(record.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun HealthRecordEditor(
    initial: HealthRecord,
    onDismiss: () -> Unit,
    onSave: (HealthRecord, Double?) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val isNew = initial.id == 0L
    var type by remember { mutableStateOf(initial.type) }
    var title by remember { mutableStateOf(initial.title) }
    var date by remember { mutableStateOf(initial.date) }
    var nextDate by remember { mutableStateOf(initial.nextDate) }
    var hospital by remember { mutableStateOf(initial.hospital) }
    var cost by remember { mutableStateOf("") }
    var note by remember { mutableStateOf(initial.note) }

    EditorDialog(
        title = if (isNew) "添加健康记录" else "编辑健康记录",
        onDismiss = onDismiss,
        onDelete = onDelete,
        onSave = {
            onSave(
                initial.copy(
                    type = type,
                    title = title.trim().ifEmpty { type.label },
                    date = date,
                    nextDate = nextDate,
                    hospital = hospital.trim(),
                    note = note.trim(),
                ),
                cost.toDoubleOrNull(),
            )
        },
    ) {
        ChipSelector(HealthType.entries, type, { "${it.emoji} ${it.label}" }, { type = it })
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("名称") },
            placeholder = { Text(type.suggestions.firstOrNull() ?: type.label) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (type.suggestions.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                type.suggestions.forEach { s -> SuggestionChip(onClick = { title = s }, label = { Text(s) }) }
            }
        }
        DateField("日期", date, { it?.let { d -> date = d } })
        DateField("下次时间（到期前会提醒）", nextDate, { nextDate = it }, clearable = true)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AssistChip(onClick = { nextDate = date.plusMonths(1) }, label = { Text("+1 个月") })
            AssistChip(onClick = { nextDate = date.plusMonths(3) }, label = { Text("+3 个月") })
            AssistChip(onClick = { nextDate = date.plusYears(1) }, label = { Text("+1 年") })
        }
        OutlinedTextField(
            value = hospital,
            onValueChange = { hospital = it },
            label = { Text("医院 / 地点") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (isNew) NumberField("花费（选填，会自动记入账本）", cost, { cost = it }, suffix = "元")
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("备注") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---------------- 体重 ----------------

@Composable
private fun WeightList(weights: List<WeightRecord>, onClick: (WeightRecord) -> Unit) {
    if (weights.isEmpty()) {
        EmptyState("⚖️", "还没有体重记录\n定期称一称，关注狗狗的成长")
        return
    }
    val latest = weights.last()
    val previous = weights.getOrNull(weights.size - 2)
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            PawCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("最新体重", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(formatNumber(latest.weightKg), fontSize = 36.sp, fontWeight = FontWeight.Bold)
                        Text(" kg", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 6.dp))
                        Spacer(Modifier.weight(1f))
                        if (previous != null) {
                            val diff = latest.weightKg - previous.weightKg
                            Text(
                                when {
                                    diff > 0.005 -> "比上次 +${formatNumber(diff)} kg"
                                    diff < -0.005 -> "比上次 ${formatNumber(diff)} kg"
                                    else -> "和上次一样"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (weights.size >= 2) {
                        WeightChart(weights.takeLast(30))
                    } else {
                        Text(
                            "再记录一次，就能看到体重变化曲线啦",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item { SectionTitle("历史记录", Modifier.padding(top = 8.dp, start = 4.dp)) }
        items(weights.reversed(), key = { it.id }) { w ->
            PawCard(Modifier.fillMaxWidth(), onClick = { onClick(w) }) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(friendlyDate(w.date), modifier = Modifier.weight(1f))
                    Text("${formatNumber(w.weightKg)} kg", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** 体重折线图（横轴按日期比例排布） */
@Composable
private fun WeightChart(points: List<WeightRecord>) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelStyle = TextStyle(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(180.dp)
    ) {
        val minW = points.minOf { it.weightKg }
        val maxW = points.maxOf { it.weightKg }
        val pad = maxOf((maxW - minW) * 0.2, 0.5)
        val low = minW - pad
        val high = maxW + pad
        val firstDay = points.first().date.toEpochDay()
        val spanDays = (points.last().date.toEpochDay() - firstDay).coerceAtLeast(1)

        val left = 36.dp.toPx()
        val bottom = size.height - 20.dp.toPx()
        val top = 8.dp.toPx()
        val right = size.width - 8.dp.toPx()

        fun x(p: WeightRecord) = left + (right - left) * (p.date.toEpochDay() - firstDay) / spanDays.toFloat()
        fun y(w: Double) = (bottom - (bottom - top) * ((w - low) / (high - low))).toFloat()

        // 横向网格线 + 刻度
        for (i in 0..2) {
            val w = low + (high - low) * i / 2
            val gy = y(w)
            drawLine(gridColor, Offset(left, gy), Offset(right, gy), strokeWidth = 1.dp.toPx())
            drawText(measurer, formatNumber(w), Offset(0f, gy - 7.dp.toPx()), labelStyle)
        }

        // 折线
        val path = Path()
        points.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(p), y(p.weightKg)) else path.lineTo(x(p), y(p.weightKg)) }
        drawPath(path, lineColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        points.forEach { p -> drawCircle(lineColor, radius = 4.dp.toPx(), center = Offset(x(p), y(p.weightKg))) }

        // 首尾日期
        val firstLabel = measurer.measure("${points.first().date.monthValue}/${points.first().date.dayOfMonth}", labelStyle)
        val lastLabel = measurer.measure("${points.last().date.monthValue}/${points.last().date.dayOfMonth}", labelStyle)
        drawText(firstLabel, topLeft = Offset(left, bottom + 4.dp.toPx()))
        drawText(lastLabel, topLeft = Offset(right - lastLabel.size.width, bottom + 4.dp.toPx()))
    }
}

@Composable
fun WeightEditor(
    initial: WeightRecord,
    onDismiss: () -> Unit,
    onSave: (WeightRecord) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var date by remember { mutableStateOf(initial.date) }
    var weight by remember { mutableStateOf(if (initial.weightKg > 0) formatNumber(initial.weightKg) else "") }
    val kg = weight.toDoubleOrNull()

    EditorDialog(
        title = if (initial.id == 0L) "记体重" else "编辑体重",
        onDismiss = onDismiss,
        onDelete = onDelete,
        saveEnabled = kg != null && kg > 0,
        onSave = { onSave(initial.copy(date = date, weightKg = kg ?: 0.0)) },
    ) {
        DateField("日期", date, { it?.let { d -> date = d } })
        NumberField("体重", weight, { weight = it }, suffix = "kg")
    }
}
