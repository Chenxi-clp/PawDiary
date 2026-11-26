package com.pawdiary.app.ui.health

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.pawdiary.app.data.BodySize
import com.pawdiary.app.ui.common.DateField
import com.pawdiary.app.ui.common.EditorDialog
import com.pawdiary.app.ui.common.EmptyState
import com.pawdiary.app.ui.common.NumberField
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.SectionTitle
import com.pawdiary.app.ui.common.formatNumber
import com.pawdiary.app.ui.common.friendlyDate
import com.pawdiary.app.ui.common.monthDay

/** 三项尺寸：名称、怎么量、从记录里取值 */
private enum class Measure(val label: String, val how: String, val value: (BodySize) -> Double?) {
    CHEST("胸围", "前腿后面、胸口最粗的一圈", { it.chestCm }),
    NECK("颈围", "平时戴项圈的位置，留一指宽", { it.neckCm }),
    LENGTH("体长", "脖子根到尾巴根，买衣服说的「背长」", { it.lengthCm }),
}

/** 一句话概括一条尺寸记录：胸围 45 · 颈围 30 · 体长 40 cm */
fun BodySize.summary(): String =
    Measure.entries.mapNotNull { m -> m.value(this)?.let { "${m.label} ${formatNumber(it)}" } }.joinToString(" · ") + " cm"

@Composable
fun BodySizeList(sizes: List<BodySize>, onClick: (BodySize) -> Unit) {
    if (sizes.isEmpty()) {
        EmptyState("📏", "还没有尺寸记录\n量一量胸围、颈围、体长\n买衣服、项圈、胸背带时用得上")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            PawCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle("最新尺寸")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Measure.entries.forEach { m -> MeasureTile(m, sizes, Modifier.weight(1f)) }
                    }
                    Text(
                        "怎么量：用软尺贴着身体量，别勒太紧。\n" + Measure.entries.joinToString("\n") { "· ${it.label}：${it.how}" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item { SectionTitle("历史记录", Modifier.padding(top = 8.dp, start = 4.dp)) }
        items(sizes.reversed(), key = { it.id }) { s ->
            PawCard(Modifier.fillMaxWidth(), onClick = { onClick(s) }) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(friendlyDate(s.date), modifier = Modifier.weight(1f))
                    Text(s.summary(), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** 一项尺寸的最新值，和上一次量的比 */
@Composable
private fun MeasureTile(measure: Measure, sizes: List<BodySize>, modifier: Modifier = Modifier) {
    val measured = sizes.filter { measure.value(it) != null }
    val latest = measured.lastOrNull()
    val previous = measured.getOrNull(measured.size - 2)
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(10.dp)
    ) {
        Text(measure.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            latest?.let { "${formatNumber(measure.value(it)!!)} cm" } ?: "—",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        val sub = when {
            latest == null -> "还没量过"
            previous == null -> monthDay(latest.date)
            else -> {
                val diff = measure.value(latest)!! - measure.value(previous)!!
                when {
                    diff > 0.005 -> "比上次 +${formatNumber(diff)}"
                    diff < -0.005 -> "比上次 ${formatNumber(diff)}"
                    else -> "和上次一样"
                }
            }
        }
        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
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
    val anyValue = listOf(chest, neck, length).any { parse(it) != null }

    EditorDialog(
        title = if (initial.id == 0L) "记尺寸" else "编辑尺寸",
        onDismiss = onDismiss,
        onDelete = onDelete,
        saveEnabled = anyValue,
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
