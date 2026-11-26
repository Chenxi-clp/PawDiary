package com.pawdiary.app.ui.health

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pawdiary.app.data.BodySize
import com.pawdiary.app.data.Dog
import com.pawdiary.app.data.WeightRecord
import com.pawdiary.app.ui.common.DateField
import com.pawdiary.app.ui.common.EditorDialog
import com.pawdiary.app.ui.common.EmptyState
import com.pawdiary.app.ui.common.NumberField
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawDivider
import com.pawdiary.app.ui.common.PillSwitcher
import com.pawdiary.app.ui.common.SectionTitle
import com.pawdiary.app.ui.common.ageText
import com.pawdiary.app.ui.common.daysBetween
import com.pawdiary.app.ui.common.formatNumber
import com.pawdiary.app.ui.common.monthDay
import com.pawdiary.app.ui.theme.Pastel
import com.pawdiary.app.ui.theme.PawGreen
import com.pawdiary.app.ui.theme.container
import java.time.LocalDate

/** 三项尺寸：名称、怎么量、从记录里取值、卡片颜色 */
private enum class Measure(val label: String, val how: String, val pastel: Pastel, val value: (BodySize) -> Double?) {
    CHEST("胸围", "前腿后面、胸口最粗的一圈", Pastel.YELLOW, { it.chestCm }),
    NECK("颈围", "平时戴项圈的位置，留一指宽", Pastel.MINT, { it.neckCm }),
    LENGTH("体长", "脖子根到尾巴根，买衣服说的「背长」", Pastel.LAVENDER, { it.lengthCm }),
}

/** 一句话概括一条尺寸记录：胸围 45 · 颈围 30 · 体长 40 cm */
fun BodySize.summary(): String =
    Measure.entries.mapNotNull { m -> m.value(this)?.let { "${m.label} ${formatNumber(it)}" } }.joinToString(" · ") + " cm"

/** 每项尺寸各取最近量的那次，合成一句话（一项都没量过返回 null） */
fun latestSizeSummary(sizes: List<BodySize>): String? =
    Measure.entries.mapNotNull { m -> sizes.lastOrNull { m.value(it) != null }?.let { "${m.label} ${formatNumber(m.value(it)!!)}" } }
        .takeIf { it.isNotEmpty() }?.joinToString(" · ", postfix = " cm")

/** 体重曲线看多长时间 */
private enum class WeightRange(val label: String, val months: Long?) {
    ALL("全部", null),
    THREE("三个月", 3),
    ONE("一个月", 1),
}

/** 某天狗狗多大（不知道生日就空着） */
private fun ageAt(dog: Dog?, date: LocalDate): String? =
    dog?.birthday?.takeIf { !it.isAfter(date) }?.let { ageText(it, date) }

/** 体重和尺寸放在一页：体重大数字 + 曲线、三项尺寸、合在一起的历史记录 */
@Composable
fun GrowthView(
    dog: Dog?,
    weights: List<WeightRecord>,
    sizes: List<BodySize>,
    onEditWeight: (WeightRecord) -> Unit,
    onEditSize: (BodySize) -> Unit,
) {
    if (weights.isEmpty() && sizes.isEmpty()) {
        EmptyState("⚖️", "还没有体重和尺寸记录\n点右下角「记体重尺寸」\n定期称一称、量一量，看看长了多少")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (weights.isNotEmpty()) item(key = "weight") { WeightCard(dog, weights) }
        item(key = "sizes") { SizeCard(dog, sizes) }
        item(key = "history-title") { SectionTitle("历史记录", Modifier.padding(top = 6.dp, start = 2.dp)) }
        item(key = "history") { HistoryCard(dog, weights, sizes, onEditWeight, onEditSize) }
    }
}

@Composable
private fun WeightCard(dog: Dog?, weights: List<WeightRecord>) {
    var range by rememberSaveable { mutableStateOf(WeightRange.ALL) }
    val latest = weights.last()
    val previous = weights.getOrNull(weights.size - 2)
    val shown = remaining(weights, range)

    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Text(
                listOfNotNull("最新体重 · ${monthDay(latest.date)}", ageAt(dog, latest.date)).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(formatNumber(latest.weightKg), fontSize = 52.sp, fontWeight = FontWeight.Black, lineHeight = 56.sp)
                Text(" kg", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 10.dp))
                Spacer(Modifier.weight(1f))
                if (previous != null) ChangePill(latest.weightKg - previous.weightKg, "比上次", Modifier.padding(bottom = 12.dp))
            }
            if (weights.size >= 2) {
                Spacer(Modifier.height(8.dp))
                PillSwitcher(WeightRange.entries, range, { it.label }, { range = it }, fillWidth = false)
                Spacer(Modifier.height(12.dp))
                if (shown.size >= 2) {
                    WeightChart(shown)
                    Spacer(Modifier.height(12.dp))
                    WeightInsight(shown)
                } else {
                    Text(
                        "这段时间只称过 ${shown.size} 次，换成「全部」看看吧",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    "再称一次，就能看到体重曲线啦",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 按选的时间范围挑出要画的体重（以最新一次为准往前数） */
private fun remaining(weights: List<WeightRecord>, range: WeightRange): List<WeightRecord> {
    val months = range.months ?: return weights
    val from = weights.last().date.minusMonths(months)
    return weights.filter { !it.date.isBefore(from) }
}

/** 变化小药丸：+0.5 kg 绿色，-0.5 kg 蓝色，没变灰色 */
@Composable
private fun ChangePill(diff: Double, prefix: String, modifier: Modifier = Modifier, unit: String = " kg") {
    val (text, bg) = when {
        diff > 0.005 -> "$prefix +${formatNumber(diff)}$unit" to Pastel.MINT.container
        diff < -0.005 -> "$prefix ${formatNumber(diff)}$unit" to Pastel.BLUE.container
        else -> "和上次一样" to MaterialTheme.colorScheme.surfaceVariant
    }
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = if (diff > 0.005) PawGreen else MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** 一句话总结这段时间的体重变化 */
@Composable
private fun WeightInsight(points: List<WeightRecord>) {
    val first = points.first()
    val last = points.last()
    val days = daysBetween(first.date, last.date).coerceAtLeast(1)
    val diff = last.weightKg - first.weightKg
    val perWeek = diff / days * 7
    val text = buildString {
        append("${monthDay(first.date)} 到 ${monthDay(last.date)}，从 ${formatNumber(first.weightKg)} kg 到 ${formatNumber(last.weightKg)} kg")
        if (days >= 7 && kotlin.math.abs(perWeek) >= 0.01) {
            append("，平均每周 ${if (perWeek > 0) "+" else ""}${formatNumber(perWeek)} kg")
        }
        if (first.weightKg > 0 && last.weightKg / first.weightKg >= 1.5) append("，现在是那时的 ${formatNumber(last.weightKg / first.weightKg)} 倍 🎉")
    }
    Text(
        "💡 $text",
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Pastel.BLUE.container)
            .padding(12.dp),
    )
}

/** 体重曲线：粉色线 + 渐变填充，横轴按日期比例排布，只标首尾日期 */
@Composable
private fun WeightChart(points: List<WeightRecord>) {
    val lineColor = Pastel.PINK.strong
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val dotFill = MaterialTheme.colorScheme.surfaceContainerLowest
    val labelStyle = TextStyle(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(170.dp)
    ) {
        val minW = points.minOf { it.weightKg }
        val maxW = points.maxOf { it.weightKg }
        val pad = maxOf((maxW - minW) * 0.2, 0.5)
        val low = minW - pad
        val high = maxW + pad
        val firstDay = points.first().date.toEpochDay()
        val spanDays = (points.last().date.toEpochDay() - firstDay).coerceAtLeast(1)

        val left = 34.dp.toPx()
        val bottom = size.height - 20.dp.toPx()
        val top = 10.dp.toPx()
        val right = size.width - 10.dp.toPx()

        fun x(p: WeightRecord) = left + (right - left) * (p.date.toEpochDay() - firstDay) / spanDays.toFloat()
        fun y(w: Double) = (bottom - (bottom - top) * ((w - low) / (high - low))).toFloat()

        // 虚线网格 + 刻度
        val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
        for (i in 0..2) {
            val w = low + (high - low) * i / 2
            val gy = y(w)
            drawLine(gridColor, Offset(left, gy), Offset(right, gy), strokeWidth = 1.dp.toPx(), pathEffect = dash)
            drawText(measurer, formatNumber(w), Offset(0f, gy - 7.dp.toPx()), labelStyle)
        }

        // 平滑曲线（相邻两点之间用三次曲线连）
        val line = Path()
        points.forEachIndexed { i, p ->
            if (i == 0) {
                line.moveTo(x(p), y(p.weightKg))
            } else {
                val prev = points[i - 1]
                val midX = (x(prev) + x(p)) / 2
                line.cubicTo(midX, y(prev.weightKg), midX, y(p.weightKg), x(p), y(p.weightKg))
            }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(x(points.last()), bottom)
            lineTo(x(points.first()), bottom)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.35f), Color.Transparent), startY = top, endY = bottom))
        drawPath(line, lineColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        points.forEachIndexed { i, p ->
            val r = if (i == points.lastIndex) 6.dp.toPx() else 4.dp.toPx()
            drawCircle(dotFill, radius = r, center = Offset(x(p), y(p.weightKg)))
            drawCircle(lineColor, radius = r, center = Offset(x(p), y(p.weightKg)), style = Stroke(2.5.dp.toPx()))
        }

        // 首尾日期
        val firstLabel = measurer.measure("${points.first().date.monthValue}/${points.first().date.dayOfMonth}", labelStyle)
        val lastLabel = measurer.measure("${points.last().date.monthValue}/${points.last().date.dayOfMonth}", labelStyle)
        drawText(firstLabel, topLeft = Offset(left, bottom + 4.dp.toPx()))
        drawText(lastLabel, topLeft = Offset(right - lastLabel.size.width, bottom + 4.dp.toPx()))
    }
}

/** 三项尺寸的彩色小卡片 + 怎么量 */
@Composable
private fun SizeCard(dog: Dog?, sizes: List<BodySize>) {
    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle("身体尺寸")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Measure.entries.forEach { m -> MeasureTile(m, sizes, Modifier.weight(1f)) }
            }
            val latest = sizes.lastOrNull()
            Text(
                (latest?.let { listOfNotNull("${monthDay(it.date)} 量的", ageAt(dog, it.date)?.let { a -> "${a}时" }).joinToString("，") + "。" } ?: "") +
                    "买衣服看胸围和体长，买项圈看颈围。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "怎么量：用软尺贴着身体量，别勒太紧。\n" + Measure.entries.joinToString("\n") { "· ${it.label}：${it.how}" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 一项尺寸的最新值，和上一次量的比 */
@Composable
private fun MeasureTile(measure: Measure, sizes: List<BodySize>, modifier: Modifier = Modifier) {
    val measured = sizes.filter { measure.value(it) != null }
    val latest = measured.lastOrNull()?.let(measure.value)
    val previous = measured.getOrNull(measured.size - 2)?.let(measure.value)
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(measure.pastel.container)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(latest?.let(::formatNumber) ?: "—", fontSize = 24.sp, fontWeight = FontWeight.Black, maxLines = 1)
            if (latest != null) Text(" cm", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
        }
        Text(measure.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        val diff = if (latest != null && previous != null) latest - previous else null
        Text(
            when {
                latest == null -> "还没量过"
                diff == null -> "第一次量"
                diff > 0.005 -> "比上次 +${formatNumber(diff)}"
                diff < -0.005 -> "比上次 ${formatNumber(diff)}"
                else -> "和上次一样"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private data class HistoryRow(val date: LocalDate, val item: Any, val id: Long, val diff: Double?)

/** 体重和尺寸的历史，按日期从新到旧排在一张卡片里 */
@Composable
private fun HistoryCard(
    dog: Dog?,
    weights: List<WeightRecord>,
    sizes: List<BodySize>,
    onEditWeight: (WeightRecord) -> Unit,
    onEditSize: (BodySize) -> Unit,
) {
    // 每条体重都带上它比前一次多了多少；同一天的，后记的排前面
    val rows = remember(weights, sizes) {
        val weightRows = weights.mapIndexed { i, w -> HistoryRow(w.date, w, w.id, weights.getOrNull(i - 1)?.let { w.weightKg - it.weightKg }) }
        val sizeRows = sizes.map { HistoryRow(it.date, it, it.id, null) }
        (weightRows + sizeRows).sortedWith(
            compareByDescending<HistoryRow> { it.date }.thenBy { if (it.item is WeightRecord) 0 else 1 }.thenByDescending { it.id }
        )
    }
    PawCard(Modifier.fillMaxWidth()) {
        rows.forEachIndexed { index, (date, item, _, diff) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        when (item) {
                            is WeightRecord -> onEditWeight(item)
                            is BodySize -> onEditSize(item)
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (item is WeightRecord) "⚖️" else "📏", fontSize = 18.sp)
                Spacer(Modifier.padding(start = 10.dp))
                Column(Modifier.weight(1f)) {
                    Text(monthDay(date), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    ageAt(dog, date)?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    when (item) {
                        is WeightRecord -> {
                            Text("${formatNumber(item.weightKg)} kg", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            if (diff != null && kotlin.math.abs(diff) > 0.005) {
                                Text(
                                    (if (diff > 0) "+" else "") + formatNumber(diff),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (diff > 0) PawGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        is BodySize -> Text(item.summary(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (index < rows.lastIndex) PawDivider(Modifier.padding(horizontal = 16.dp))
        }
    }
}

// ---------------- 填写框 ----------------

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

@Composable
fun BodySizeEditor(
    initial: BodySize,
    onDismiss: () -> Unit,
    onSave: (BodySize) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var date by remember { mutableStateOf(initial.date) }
    var chest by remember { mutableStateOf(initial.chestCm?.let(::formatNumber) ?: "") }
    var neck by remember { mutableStateOf(initial.neckCm?.let(::formatNumber) ?: "") }
    var length by remember { mutableStateOf(initial.lengthCm?.let(::formatNumber) ?: "") }
    fun parse(text: String) = text.toDoubleOrNull()?.takeIf { it > 0 }

    EditorDialog(
        title = if (initial.id == 0L) "记尺寸" else "编辑尺寸",
        onDismiss = onDismiss,
        onDelete = onDelete,
        saveEnabled = listOf(chest, neck, length).any { parse(it) != null },
        onSave = { onSave(initial.copy(date = date, chestCm = parse(chest), neckCm = parse(neck), lengthCm = parse(length))) },
    ) {
        DateField("日期", date, { it?.let { d -> date = d } })
        NumberField("胸围", chest, { chest = it }, suffix = "cm")
        NumberField("颈围", neck, { neck = it }, suffix = "cm")
        NumberField("体长（背长）", length, { length = it }, suffix = "cm")
        Text(
            "量了哪项填哪项，不用三项都填。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 一次记下体重和尺寸（都是选填，至少填一项）。体重、尺寸会分开保存，以后也能分开改 */
@Composable
fun MeasureEditor(dogId: Long, onDismiss: () -> Unit, onSave: (WeightRecord?, BodySize?) -> Unit) {
    var date by remember { mutableStateOf(LocalDate.now()) }
    var weight by remember { mutableStateOf("") }
    var chest by remember { mutableStateOf("") }
    var neck by remember { mutableStateOf("") }
    var length by remember { mutableStateOf("") }
    fun parse(text: String) = text.toDoubleOrNull()?.takeIf { it > 0 }
    val kg = parse(weight)
    val hasSize = listOf(chest, neck, length).any { parse(it) != null }

    EditorDialog(
        title = "记体重尺寸",
        onDismiss = onDismiss,
        saveEnabled = kg != null || hasSize,
        onSave = {
            onSave(
                kg?.let { WeightRecord(dogId = dogId, date = date, weightKg = it) },
                if (hasSize) BodySize(dogId = dogId, date = date, chestCm = parse(chest), neckCm = parse(neck), lengthCm = parse(length)) else null,
            )
        },
    ) {
        DateField("日期", date, { it?.let { d -> date = d } })
        NumberField("体重", weight, { weight = it }, suffix = "kg")
        Text("尺寸（选填）", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("胸围", chest, { chest = it }, Modifier.weight(1f), suffix = "cm")
            NumberField("颈围", neck, { neck = it }, Modifier.weight(1f), suffix = "cm")
        }
        NumberField("体长（背长）", length, { length = it }, suffix = "cm")
        Text(
            "称了就填体重，量了哪项就填哪项。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
