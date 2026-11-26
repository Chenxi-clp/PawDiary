package com.pawdiary.app.ui.health

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.BodySize
import com.pawdiary.app.data.DailyLog
import com.pawdiary.app.data.DailyType
import com.pawdiary.app.data.Dog
import com.pawdiary.app.data.Food
import com.pawdiary.app.data.Gender
import com.pawdiary.app.data.HealthRecord
import com.pawdiary.app.data.HealthType
import com.pawdiary.app.data.NeuterStatus
import com.pawdiary.app.data.WeightRecord
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawDivider
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.ageText
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.formatDate
import com.pawdiary.app.ui.common.formatNumber
import com.pawdiary.app.ui.common.formatTime
import com.pawdiary.app.ui.common.listPadding
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.toState
import java.time.LocalDate
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/** 摘要里的一段，比如「疫苗」，每行一条 */
data class SummarySection(val emoji: String, val title: String, val lines: List<String>)

data class VetSummary(val dog: Dog, val date: LocalDate, val sections: List<SummarySection>) {
    /** 分享到微信用的纯文字版 */
    fun toText(): String = buildString {
        append("【${dog.name} 的就医摘要】\n")
        append("整理日期：${formatDate(date)}（汪汪日记）\n")
        sections.forEach { s ->
            append("\n${s.emoji} ${s.title}\n")
            s.lines.forEach { append("· $it\n") }
        }
    }.trimEnd()
}

class VetSummaryViewModel(app: PawApp) : ViewModel() {
    private val db = app.db
    val summary = app.currentDog().flatMapLatest { dog ->
        if (dog == null) flowOf(null)
        else combine(
            db.healthDao().observe(dog.id),
            db.weightDao().observe(dog.id),
            db.bodySizeDao().observe(dog.id),
            db.dailyDao().observe(dog.id),
            db.foodDao().observe(),
        ) { health, weights, sizes, logs, foods ->
            val today = LocalDate.now()
            VetSummary(dog, today, buildVetSummary(dog, health, weights, sizes, logs, foods, today))
        }
    }.toState(viewModelScope, null)
}

/**
 * 根据已有记录整理出给医生看的摘要。
 * [health] 新的在前，[weights] [sizes] 旧的在前，[logs] 新的在前（和各自查询的排序一致）。
 */
fun buildVetSummary(
    dog: Dog,
    health: List<HealthRecord>,
    weights: List<WeightRecord>,
    sizes: List<BodySize>,
    logs: List<DailyLog>,
    foods: List<Food>,
    today: LocalDate,
): List<SummarySection> = buildList {
    fun md(date: LocalDate) = "${date.monthValue}-${date.dayOfMonth}"
    fun nextText(r: HealthRecord) = r.nextDate?.let { "，下次 ${formatDate(it)}" } ?: ""

    val basic = buildList {
        val sex = when (dog.gender) {
            Gender.BOY -> "公"
            Gender.GIRL -> "母"
            Gender.UNKNOWN -> null
        }
        add("名字：${dog.name}" + (sex?.let { "（$it）" } ?: ""))
        if (dog.breed.isNotBlank()) add("品种：${dog.breed}")
        when (dog.neutered) {
            NeuterStatus.YES -> add(
                "绝育：已绝育" + listOfNotNull(dog.neuterDate?.let(::formatDate), dog.neuterHospital.takeIf { it.isNotBlank() })
                    .takeIf { it.isNotEmpty() }?.joinToString("，", "（", "）").orEmpty()
            )
            NeuterStatus.NO -> add("绝育：未绝育")
            NeuterStatus.UNKNOWN -> Unit
        }
        dog.birthday?.let { add("年龄：${ageText(it, today)}（${formatDate(it)} 出生）") }
        weights.lastOrNull()?.let { w ->
            // 和三个月内最早的一次比，看体重趋势
            val earlier = weights.firstOrNull { it.date.isBefore(w.date) && !it.date.isBefore(w.date.minusDays(90)) }
            val trend = earlier?.let {
                val diff = w.weightKg - it.weightKg
                "；${formatDate(it.date)} 是 ${formatNumber(it.weightKg)} kg（${if (diff >= 0) "+" else ""}${formatNumber(diff)} kg）"
            } ?: ""
            add("体重：${formatNumber(w.weightKg)} kg（${formatDate(w.date)} 称）$trend")
        }
        latestSizeSummary(sizes)?.let { add("尺寸：$it（最近一次 ${formatDate(sizes.last().date)} 量）") }
    }
    add(SummarySection("🐶", "基本信息", basic))

    val vaccines = health.filter { it.type == HealthType.VACCINE }.distinctBy { it.title }.take(6)
        .map { "${it.title}：${formatDate(it.date)}${nextText(it)}" }
    add(SummarySection("💉", "疫苗（每种最近一次）", vaccines.ifEmpty { listOf("暂无记录") }))

    val deworm = listOf(HealthType.DEWORM_IN, HealthType.DEWORM_OUT).map { type ->
        health.firstOrNull { it.type == type }?.let { "${type.label}：${it.title}，${formatDate(it.date)}${nextText(it)}" } ?: "${type.label}：暂无记录"
    }
    add(SummarySection("🧴", "驱虫（最近一次）", deworm))

    val halfYear = today.minusMonths(6)
    val visits = health
        .filter { it.type in setOf(HealthType.ILLNESS, HealthType.CHECKUP, HealthType.ATE_BAD, HealthType.OTHER) && !it.date.isBefore(halfYear) }
        .take(8)
        .map { r ->
            listOfNotNull("${formatDate(r.date)} ${r.type.label}：${r.title}", r.hospital.takeIf { it.isNotBlank() }, r.note.takeIf { it.isNotBlank() })
                .joinToString(" · ")
        }
    add(SummarySection("🏥", "近半年看病 / 体检 / 误食", visits.ifEmpty { listOf("没有记录") }))

    val avoid = foods.filter { it.mine }.map { f -> f.name + if (f.myNote.isNotBlank()) "（${f.myNote}）" else "" }
    if (avoid.isNotEmpty()) add(SummarySection("⭐", "忌口 / 过敏", avoid))

    val meds = logs.filter { it.type == DailyType.MEDICINE && !it.time.toLocalDate().isBefore(today.minusDays(29)) }
    if (meds.isNotEmpty()) {
        val lines = meds.groupBy { it.note.ifBlank { "（没写药名）" } }.map { (name, list) ->
            val dates = list.map { it.time.toLocalDate() }
            val first = dates.min()
            val last = dates.max()
            "$name：${list.size} 次（" + (if (first == last) md(first) else "${md(first)} ～ ${md(last)}") + "）"
        }
        add(SummarySection("💊", "近 30 天喂药", lines))
    }

    val weekStart = today.minusDays(6)
    val week = logs.filter { !it.time.toLocalDate().isBefore(weekStart) }
    val poops = week.filter { it.type == DailyType.POOP }
    if (poops.isNotEmpty()) {
        val notes = poops.filter { it.note.isNotBlank() }.sortedBy { it.time }.takeLast(10)
            .map { "${md(it.time.toLocalDate())} ${formatTime(it.time)} ${it.note}" }
        add(SummarySection("💩", "近 7 天便便", listOf("共 ${poops.size} 次，平均每天 ${formatNumber(poops.size / 7.0)} 次") + notes))
    }

    val active = listOf(DailyType.FEED, DailyType.WALK, DailyType.PLAY).mapNotNull { type ->
        val list = week.filter { it.type == type }
        if (list.isEmpty()) return@mapNotNull null
        val minutes = list.sumOf { it.durationMin ?: 0 }
        "${type.label} ${list.size} 次" + if (minutes > 0) "（共 $minutes 分钟）" else ""
    }
    if (active.isNotEmpty()) {
        val feedNotes = week.filter { it.type == DailyType.FEED && it.note.isNotBlank() }.map { it.note }.distinct().take(5)
        add(
            SummarySection(
                "🍚",
                "近 7 天吃饭和活动",
                listOf(active.joinToString("，")) + if (feedNotes.isNotEmpty()) listOf("吃的：" + feedNotes.joinToString("；")) else emptyList(),
            )
        )
    }

    if (weights.size >= 2) {
        add(SummarySection("⚖️", "最近几次体重", weights.takeLast(5).reversed().map { "${formatDate(it.date)}：${formatNumber(it.weightKg)} kg" }))
    }
}

/** 就医摘要：一页纸看清最近的健康情况，可以直接给医生看，或分享到微信 */
@Composable
fun VetSummaryScreen(onBack: () -> Unit) {
    val vm = pawViewModel { VetSummaryViewModel(it) }
    val summary by vm.summary.collectAsStateWithLifecycle()
    val context = LocalContext.current

    PawScaffold(
        title = "就医摘要",
        onBack = onBack,
        actions = {
            summary?.let { s ->
                TextButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, s.toText())
                    context.startActivity(Intent.createChooser(send, "分享就医摘要"))
                }) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text("分享")
                }
            }
        },
    ) { padding ->
        val s = summary ?: return@PawScaffold
        LazyColumn(contentPadding = listPadding(padding, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(
                    "看病时打开给医生看，或点右上角「分享」发到微信。内容根据你记的健康、体重、日常记录自动整理，记得越全越有用。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            item {
                PawCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Text("${s.dog.name} 的就医摘要", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "整理日期：${formatDate(s.date)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        s.sections.forEach { section ->
                            PawDivider(Modifier.padding(vertical = 12.dp))
                            Text(
                                "${section.emoji} ${section.title}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(4.dp))
                            section.lines.forEach { line ->
                                Row(Modifier.padding(vertical = 2.dp)) {
                                    Text("·", style = MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.width(6.dp))
                                    Text(line, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
