package com.pawdiary.app.ui.health

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.BodySize
import com.pawdiary.app.data.Dog
import com.pawdiary.app.data.HealthRecord
import com.pawdiary.app.data.HealthType
import com.pawdiary.app.data.NeuterStatus
import com.pawdiary.app.data.WeightRecord
import com.pawdiary.app.data.saveHealthRecord
import com.pawdiary.app.data.saveMeasurements
import com.pawdiary.app.data.saveNeuter
import com.pawdiary.app.ui.common.AddFab
import com.pawdiary.app.ui.common.ChipSelector
import com.pawdiary.app.ui.common.DateField
import com.pawdiary.app.ui.common.EditorDialog
import com.pawdiary.app.ui.common.EmojiBadge
import com.pawdiary.app.ui.common.EmptyState
import com.pawdiary.app.ui.common.HeaderAction
import com.pawdiary.app.ui.common.NumberField
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.PillSwitcher
import com.pawdiary.app.ui.common.SectionTitle
import com.pawdiary.app.ui.common.ageText
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.currentDogState
import com.pawdiary.app.ui.common.daysBetween
import com.pawdiary.app.ui.common.dueText
import com.pawdiary.app.ui.common.forDog
import com.pawdiary.app.ui.common.formatDate
import com.pawdiary.app.ui.common.monthDay
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.sinceText
import com.pawdiary.app.ui.common.toState
import com.pawdiary.app.ui.theme.Pastel
import com.pawdiary.app.ui.theme.container
import com.pawdiary.app.ui.theme.ledge
import java.time.LocalDate
import kotlinx.coroutines.launch

/** 健康页的两部分 */
enum class HealthView(val label: String) {
    RECORDS("健康记录"),
    GROWTH("体重尺寸"),
}

/** 每种健康记录的糖果色 */
val HealthType.pastel: Pastel
    get() = when (this) {
        HealthType.VACCINE -> Pastel.BLUE
        HealthType.DEWORM_IN -> Pastel.MINT
        HealthType.DEWORM_OUT -> Pastel.YELLOW
        HealthType.CHECKUP -> Pastel.LAVENDER
        HealthType.ILLNESS -> Pastel.PINK
        HealthType.OTHER -> Pastel.PEACH
        HealthType.ATE_BAD -> Pastel.PINK
    }

class HealthViewModel(private val app: PawApp) : ViewModel() {
    val dog = app.currentDogState(viewModelScope)
    val records = app.currentDog().forDog(emptyList()) { app.db.healthDao().observe(it) }.toState(viewModelScope, emptyList())
    val weights = app.currentDog().forDog(emptyList()) { app.db.weightDao().observe(it) }.toState(viewModelScope, emptyList())
    val sizes = app.currentDog().forDog(emptyList()) { app.db.bodySizeDao().observe(it) }.toState(viewModelScope, emptyList())

    fun newRecord(): HealthRecord? =
        dog.value?.let { HealthRecord(dogId = it.id, type = HealthType.VACCINE, title = "", date = LocalDate.now()) }

    /** 照着上一次再记一次：名称、医院沿用，下次时间按上次的间隔往后推 */
    fun repeatRecord(type: HealthType, last: HealthRecord?): HealthRecord? {
        val today = LocalDate.now()
        val gap = last?.nextDate?.let { daysBetween(last.date, it) }?.takeIf { it > 0 }
        return dog.value?.let {
            HealthRecord(
                dogId = it.id,
                type = type,
                title = last?.title ?: "",
                date = today,
                nextDate = gap?.let { g -> today.plusDays(g) },
                hospital = last?.hospital ?: "",
            )
        }
    }

    fun saveRecord(record: HealthRecord, cost: Double?) = viewModelScope.launch { app.db.saveHealthRecord(record, cost) }
    fun deleteRecord(record: HealthRecord) = viewModelScope.launch { app.db.healthDao().delete(record) }
    fun saveWeight(record: WeightRecord) = viewModelScope.launch { app.db.weightDao().upsert(record) }
    fun deleteWeight(record: WeightRecord) = viewModelScope.launch { app.db.weightDao().delete(record) }
    fun saveSize(size: BodySize) = viewModelScope.launch { app.db.bodySizeDao().upsert(size) }
    fun deleteSize(size: BodySize) = viewModelScope.launch { app.db.bodySizeDao().delete(size) }
    fun saveMeasurements(weight: WeightRecord?, size: BodySize?) = viewModelScope.launch { app.db.saveMeasurements(weight, size) }
    fun saveNeuter(dog: Dog, cost: Double?) = viewModelScope.launch { app.db.saveNeuter(dog, cost) }
}

@Composable
fun HealthScreen(onOpenVetSummary: () -> Unit, onOpenFoods: () -> Unit) {
    val vm = pawViewModel { HealthViewModel(it) }
    val dog by vm.dog.collectAsStateWithLifecycle()
    val records by vm.records.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val sizes by vm.sizes.collectAsStateWithLifecycle()
    var view by rememberSaveable { mutableStateOf(HealthView.RECORDS) }
    var editingRecord by remember { mutableStateOf<HealthRecord?>(null) }
    var editingWeight by remember { mutableStateOf<WeightRecord?>(null) }
    var editingSize by remember { mutableStateOf<BodySize?>(null) }
    var measuring by remember { mutableStateOf(false) }
    var editingNeuter by remember { mutableStateOf(false) }

    PawScaffold(
        title = "健康",
        subtitle = dog?.let { d -> listOfNotNull(d.name, d.birthday?.let { ageText(it) }).joinToString(" · ") },
        actions = {
            HeaderAction("🍽️", "忌口", onOpenFoods)
            HeaderAction("📋", "就医摘要", onOpenVetSummary)
        },
        floatingActionButton = {
            when (view) {
                HealthView.RECORDS -> AddFab("添加记录") { editingRecord = vm.newRecord() }
                HealthView.GROWTH -> AddFab("记体重尺寸") { measuring = true }
            }
        },
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            PillSwitcher(
                HealthView.entries,
                view,
                { it.label },
                { view = it },
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            when (view) {
                HealthView.RECORDS -> RecordsView(
                    dog = dog,
                    records = records,
                    onEdit = { editingRecord = it },
                    onRepeat = { type, last -> editingRecord = vm.repeatRecord(type, last) },
                    onEditNeuter = { editingNeuter = true },
                )
                HealthView.GROWTH -> GrowthView(
                    dog = dog,
                    weights = weights,
                    sizes = sizes,
                    onEditWeight = { editingWeight = it },
                    onEditSize = { editingSize = it },
                )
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
    val d = dog
    if (measuring && d != null) {
        MeasureEditor(
            dogId = d.id,
            onDismiss = { measuring = false },
            onSave = { w, s -> vm.saveMeasurements(w, s); measuring = false },
        )
    }
    if (editingNeuter && d != null) {
        NeuterEditor(
            dog = d,
            onDismiss = { editingNeuter = false },
            onSave = { updated, cost -> vm.saveNeuter(updated, cost); editingNeuter = false },
        )
    }
}

// ---------------- 健康记录 ----------------

@Composable
private fun RecordsView(
    dog: Dog?,
    records: List<HealthRecord>,
    onEdit: (HealthRecord) -> Unit,
    onRepeat: (HealthType, HealthRecord?) -> Unit,
    onEditNeuter: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 这一格一直占着（狗狗信息稍晚才读到），免得读到后把列表往下顶
        item(key = "neuter") { if (dog != null) NeuterCard(dog, onEditNeuter) }
        item(key = "due-title") { SectionTitle("驱虫疫苗", Modifier.padding(top = 6.dp, start = 2.dp)) }
        item(key = "due") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(HealthType.VACCINE, HealthType.DEWORM_IN, HealthType.DEWORM_OUT).forEach { type ->
                    DueRingCard(type, records.firstOrNull { it.type == type }, Modifier.weight(1f), onRepeat)
                }
            }
        }
        item(key = "list-title") { SectionTitle("全部记录", Modifier.padding(top = 6.dp, start = 2.dp)) }
        if (records.isEmpty()) {
            item(key = "empty") { EmptyState("💉", "还没有健康记录\n疫苗、驱虫、体检、看病都可以记在这里\n填了「下次时间」会自动提醒你") }
        }
        items(records, key = { it.id }) { record -> RecordCard(record, dog, onClick = { onEdit(record) }) }
    }
}

/** 绝育信息卡：蓝色小卡片，点开修改 */
@Composable
private fun NeuterCard(dog: Dog, onClick: () -> Unit) {
    val today = LocalDate.now()
    PawCard(Modifier.fillMaxWidth(), onClick = onClick, color = Pastel.BLUE.container, ledgeColor = Pastel.BLUE.ledge) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            EmojiBadge("✂️", size = 48.dp, color = MaterialTheme.colorScheme.surfaceContainerLowest)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("绝育", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    when (dog.neutered) {
                        NeuterStatus.YES -> "已绝育"
                        NeuterStatus.NO -> "未绝育"
                        NeuterStatus.UNKNOWN -> "还没填"
                    },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    when (dog.neutered) {
                        NeuterStatus.YES -> listOfNotNull(
                            dog.neuterDate?.let { "${formatDate(it)}（${sinceText(it, today)}前）" },
                            dog.neuterHospital.takeIf { it.isNotBlank() },
                        ).joinToString(" · ").ifEmpty { "可以补上做手术的日期和医院" }
                        NeuterStatus.NO -> "打算绝育的话，可以和兽医商量合适的时间"
                        NeuterStatus.UNKNOWN -> "点这里填写，看病时医生常会问"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("修改 ›", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 疫苗 / 驱虫的到期倒计时：圆环越短越快到期 */
@Composable
private fun DueRingCard(type: HealthType, last: HealthRecord?, modifier: Modifier, onRepeat: (HealthType, HealthRecord?) -> Unit) {
    val today = LocalDate.now()
    val next = last?.nextDate
    val daysLeft = next?.let { daysBetween(today, it) }
    val remaining = if (last != null && next != null) {
        val total = daysBetween(last.date, next).coerceAtLeast(1)
        (daysBetween(today, next).toFloat() / total).coerceIn(0f, 1f)
    } else 0f
    val overdue = daysLeft != null && daysLeft < 0
    val track = MaterialTheme.colorScheme.surfaceVariant
    val arc = if (overdue) MaterialTheme.colorScheme.error else type.pastel.strong

    PawCard(modifier) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(66.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 7.dp.toPx()
                    val inset = stroke / 2
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                    val sweep = if (overdue) 360f else 360f * remaining
                    if (sweep > 0f) drawArc(arc, -90f, sweep, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    when {
                        last == null -> Text("—", fontSize = 20.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.outline)
                        daysLeft == null -> Text("✓", fontSize = 20.sp, fontWeight = FontWeight.Black)
                        else -> {
                            Text(
                                if (overdue) "${-daysLeft}" else "$daysLeft",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                lineHeight = 22.sp,
                            )
                            Text(if (overdue) "天前" else "天", fontSize = 10.sp, lineHeight = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("${type.emoji}${type.label}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(
                when {
                    last == null -> "还没记录"
                    next == null -> "上次 ${monthDay(last.date, today)}"
                    daysLeft == 0L -> "今天到期"
                    overdue -> "已过期"
                    next.year == today.year -> "${next.monthValue}月${next.dayOfMonth}日到期"
                    else -> "${next.year}.${next.monthValue}.${next.dayOfMonth}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "记一次",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(type.pastel.container)
                    .clickable { onRepeat(type, last) }
                    .padding(horizontal = 14.dp, vertical = 5.dp),
            )
        }
    }
}

/** 一条健康记录：左边彩色日期块，右边内容 */
@Composable
private fun RecordCard(record: HealthRecord, dog: Dog?, onClick: () -> Unit) {
    val today = LocalDate.now()
    PawCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Column(
                Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(record.type.pastel.container),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("${record.date.monthValue}/${record.date.dayOfMonth}", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    dog?.birthday?.takeIf { !it.isAfter(record.date) }?.let { ageText(it, record.date) } ?: "${record.date.year}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("${record.type.emoji} ${record.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    listOfNotNull(record.type.label, record.date.year.takeIf { it != today.year }?.let { "${it}年" }, record.hospital.takeIf { it.isNotBlank() })
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                record.nextDate?.let { next ->
                    val overdue = next.isBefore(today)
                    Text(
                        "下次 ${formatDate(next)} · ${dueText(next, today)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (overdue) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (overdue) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer)
                            .padding(horizontal = 10.dp, vertical = 3.dp),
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

/** 填写 / 修改绝育信息。第一次标成「已绝育」时可以顺便记花费 */
@Composable
private fun NeuterEditor(dog: Dog, onDismiss: () -> Unit, onSave: (Dog, Double?) -> Unit) {
    var status by remember { mutableStateOf(dog.neutered) }
    var date by remember { mutableStateOf(dog.neuterDate) }
    var hospital by remember { mutableStateOf(dog.neuterHospital) }
    var cost by remember { mutableStateOf("") }
    val firstTime = dog.neutered != NeuterStatus.YES

    EditorDialog(
        title = "✂️ 绝育信息",
        onDismiss = onDismiss,
        onSave = {
            val yes = status == NeuterStatus.YES
            onSave(
                dog.copy(neutered = status, neuterDate = date.takeIf { yes }, neuterHospital = if (yes) hospital.trim() else ""),
                cost.toDoubleOrNull().takeIf { yes && firstTime },
            )
        },
    ) {
        ChipSelector(
            listOf(NeuterStatus.YES, NeuterStatus.NO, NeuterStatus.UNKNOWN),
            status,
            { if (it == NeuterStatus.UNKNOWN) "不清楚" else it.label },
            { status = it },
        )
        if (status == NeuterStatus.YES) {
            DateField("做手术的日期（选填）", date, { date = it }, clearable = true)
            OutlinedTextField(
                value = hospital,
                onValueChange = { hospital = it },
                label = { Text("医院（选填）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (firstTime) NumberField("花费（选填，会自动记入账本）", cost, { cost = it }, suffix = "元")
        }
        Text(
            "绝育情况也会出现在「就医摘要」里。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Start,
        )
    }
}
