package com.pawdiary.app.ui.expense

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.BuiltinCategory
import com.pawdiary.app.data.Expense
import com.pawdiary.app.data.ExpenseCategory
import com.pawdiary.app.data.SETTING_MONTHLY_BUDGET
import com.pawdiary.app.data.Setting
import com.pawdiary.app.data.deleteCategory
import com.pawdiary.app.ui.common.AddFab
import com.pawdiary.app.ui.common.DateField
import com.pawdiary.app.ui.common.EditorDialog
import com.pawdiary.app.ui.common.EmptyState
import com.pawdiary.app.ui.common.HeaderAction
import com.pawdiary.app.ui.common.NumberField
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawDivider
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.PeriodHeader
import com.pawdiary.app.ui.common.PillSwitcher
import com.pawdiary.app.ui.common.SectionTitle
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.currentDogState
import com.pawdiary.app.ui.common.daysBetween
import com.pawdiary.app.ui.common.forDog
import com.pawdiary.app.ui.common.formatMoney
import com.pawdiary.app.ui.common.formatNumber
import com.pawdiary.app.ui.common.friendlyDate
import com.pawdiary.app.ui.common.listPadding
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.toState
import com.pawdiary.app.ui.theme.Pastel
import com.pawdiary.app.ui.theme.PawGreen
import com.pawdiary.app.ui.theme.container
import com.pawdiary.app.ui.theme.ledge
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

class ExpenseViewModel(private val app: PawApp) : ViewModel() {
    val dog = app.currentDogState(viewModelScope)
    val expenses = app.currentDog().forDog(emptyList()) { app.db.expenseDao().observeAll(it) }.toState(viewModelScope, emptyList())
    val categories = app.db.categoryDao().observe().toState(viewModelScope, emptyList())
    val budget = app.db.settingDao().observe(SETTING_MONTHLY_BUDGET).map { it?.toDoubleOrNull() }.toState(viewModelScope, null)

    fun newExpense(category: String = BuiltinCategory.FOOD.name): Expense? =
        dog.value?.let { Expense(dogId = it.id, category = category, amount = 0.0, date = LocalDate.now()) }

    fun save(expense: Expense) = viewModelScope.launch { app.db.expenseDao().upsert(expense) }
    fun delete(expense: Expense) = viewModelScope.launch { app.db.expenseDao().delete(expense) }

    /** 新分类排在最后，id 用建立的时间，保证不重复 */
    fun newCategory(existing: List<ExpenseCategory>): ExpenseCategory =
        ExpenseCategory(id = "c${System.currentTimeMillis()}", name = "", emoji = "🏷️", sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: 0) + 1)

    fun saveCategory(category: ExpenseCategory) = viewModelScope.launch { app.db.categoryDao().upsert(category) }
    fun deleteCategory(category: ExpenseCategory) = viewModelScope.launch { app.db.deleteCategory(category) }

    fun setBudget(amount: Double?) = viewModelScope.launch {
        if (amount == null) app.db.settingDao().delete(SETTING_MONTHLY_BUDGET)
        else app.db.settingDao().upsert(Setting(SETTING_MONTHLY_BUDGET, amount.toString()))
    }
}

private val WEEK_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")

@Composable
fun ExpenseScreen(onBack: () -> Unit, onOpenCategories: () -> Unit) {
    val vm = pawViewModel { ExpenseViewModel(it) }
    val expenses by vm.expenses.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val budget by vm.budget.collectAsStateWithLifecycle()
    val dog by vm.dog.collectAsStateWithLifecycle()
    val today = LocalDate.now()

    var kind by rememberSaveable { mutableStateOf(PeriodKind.MONTH) }
    var anchor by rememberSaveable { mutableStateOf(today) }
    var customStart by rememberSaveable { mutableStateOf(today.minusDays(29)) }
    var customEnd by rememberSaveable { mutableStateOf(today) }
    // 点了某个分类，就只看这个分类的走势和明细
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Expense?>(null) }
    var editingBudget by remember { mutableStateOf(false) }
    var pickingRange by remember { mutableStateOf(false) }

    val book = remember(categories) { CategoryBook(categories) }
    val span = kind.span(anchor, Span(customStart, customEnd))
    val isCurrent = today in span
    val names = kind.names(isCurrent)
    val current = remember(expenses, span, book) { SpendStats(span, expenses, book) }
    val previous = remember(expenses, span, kind, book) { SpendStats(kind.previous(span), expenses, book) }
    val shown = remember(current, filter) { filter?.let { f -> current.items.filter { book.resolve(it.category) == f } } ?: current.items }
    val byDay = remember(shown) { shown.groupBy { it.date } }

    PawScaffold(
        title = "记账",
        onBack = onBack,
        subtitle = "养 ${dog?.name ?: "狗狗"} 一共花了 ${formatMoney(expenses.sumOf { it.amount })}",
        actions = { HeaderAction("🏷️", "分类", onOpenCategories) },
        floatingActionButton = { AddFab("记一笔") { editing = vm.newExpense(filter ?: BuiltinCategory.FOOD.name) } },
    ) { padding ->
        LazyColumn(contentPadding = listPadding(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(key = "period") {
                Column {
                    PillSwitcher(PeriodKind.entries, kind, { it.label }, {
                        kind = it
                        anchor = today
                    })
                    Spacer(Modifier.height(4.dp))
                    if (kind == PeriodKind.CUSTOM) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Text(kind.title(span, today), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("  共 ${span.days} 天", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = { pickingRange = true }) { Text("改日期") }
                        }
                    } else {
                        PeriodHeader(
                            title = kind.title(span, today),
                            subtitle = if (isCurrent) names.first else null,
                            onPrev = { anchor = kind.shift(anchor, -1) },
                            onNext = { anchor = kind.shift(anchor, 1) },
                            todayLabel = if (!isCurrent) "回到${kind.names(true).first}" else null,
                            onToday = { anchor = today },
                        )
                    }
                }
            }
            item(key = "overview") { OverviewCard(current, previous, names) }
            if (kind == PeriodKind.MONTH) {
                item(key = "budget") { BudgetCard(budget, current.total, span, today, onEdit = { editingBudget = true }) }
            }
            filter?.let { f ->
                item(key = "filter") {
                    val c = book.of(f)
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(c.color.copy(alpha = 0.25f))
                            .clickable { filter = null }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text("只看 ${c.emoji} ${c.name}  ✕", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
            item(key = "trend") { TrendCard(kind, span, shown, filter?.let(book::of), today) }
            item(key = "categories") { CategoryCard(current, previous, names.second, book, filter, onSelect = { filter = if (filter == it) null else it }) }
            item(key = "insights") { InsightCard(spendInsights(current, previous, names, book, today)) }
            item(key = "list-title") {
                SectionTitle(
                    "明细" + if (shown.isNotEmpty()) "（${shown.size} 笔）" else "",
                    Modifier.padding(top = 6.dp, start = 2.dp),
                )
            }
            if (shown.isEmpty()) {
                item(key = "empty") { EmptyState("🧾", "这段时间还没有花费记录\n点右下角「记一笔」") }
            }
            byDay.forEach { (date, items) ->
                item(key = "d${date.toEpochDay()}") {
                    Row(Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp)) {
                        Text(friendlyDate(date), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(formatMoney(items.sumOf { it.amount }), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item(key = "c${date.toEpochDay()}") {
                    PawCard(Modifier.fillMaxWidth()) {
                        items.forEachIndexed { index, expense ->
                            ExpenseRow(expense, book.of(expense.category), onClick = { editing = expense })
                            if (index < items.lastIndex) PawDivider(Modifier.padding(start = 66.dp, end = 16.dp))
                        }
                    }
                }
            }
        }
    }

    editing?.let { expense ->
        ExpenseEditor(
            initial = expense,
            categories = categories,
            onDismiss = { editing = null },
            onSave = { vm.save(it); editing = null },
            onDelete = if (expense.id != 0L) ({ vm.delete(expense); editing = null }) else null,
            onSaveCategory = vm::saveCategory,
        )
    }
    if (editingBudget) {
        BudgetEditor(
            current = budget,
            expenses = expenses,
            today = today,
            onDismiss = { editingBudget = false },
            onSave = { vm.setBudget(it); editingBudget = false },
        )
    }
    if (pickingRange) {
        RangeEditor(
            start = customStart,
            end = customEnd,
            today = today,
            onDismiss = { pickingRange = false },
            onSave = { s, e -> customStart = s; customEnd = e; pickingRange = false },
        )
    }
}

/** 总览：花了多少、和上一段比 */
@Composable
private fun OverviewCard(current: SpendStats, previous: SpendStats, names: Pair<String, String>) {
    val diff = current.total - previous.total
    PawCard(Modifier.fillMaxWidth(), color = Pastel.YELLOW.container, ledgeColor = Pastel.YELLOW.ledge) {
        Box(Modifier.fillMaxWidth().padding(18.dp)) {
            Text("💰", fontSize = 40.sp, modifier = Modifier.align(Alignment.TopEnd))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${names.first}花了", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatMoney(current.total), fontSize = 40.sp, fontWeight = FontWeight.Black, lineHeight = 44.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (previous.total > 0 || current.total > 0) {
                        val (text, bg) = when {
                            previous.total <= 0 -> "${names.second}没有花费" to MaterialTheme.colorScheme.surfaceContainerLowest
                            diff > 0.005 -> "比${names.second}多 ${formatMoney(diff)} ↑" to Pastel.PINK.container
                            diff < -0.005 -> "比${names.second}少 ${formatMoney(-diff)} ↓" to Pastel.MINT.container
                            else -> "和${names.second}一样" to MaterialTheme.colorScheme.surfaceContainerLowest
                        }
                        Text(
                            text,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (diff < -0.005 && previous.total > 0) PawGreen else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(bg)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("共 ${current.items.size} 笔", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** 每月预算：用了多少、还剩多少、每天还能花多少，超了标红 */
@Composable
private fun BudgetCard(budget: Double?, used: Double, span: Span, today: LocalDate, onEdit: () -> Unit) {
    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 16.dp)) {
            SectionTitle("每月预算") {
                TextButton(onClick = onEdit) { Text(if (budget == null) "设置" else "修改") }
            }
            Column(Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (budget == null) {
                    Text(
                        "设个每月预算，花超了会标红提醒你，首页也会显示这个月还剩多少。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    return@Column
                }
                val over = used > budget + 0.005
                val f = fraction(used, budget)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("已用 ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatMoney(used), fontSize = 22.sp, fontWeight = FontWeight.Black, color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.weight(1f))
                    Text("预算 ${formatMoney(budget)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(if (over) 1f else f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                when {
                                    over -> MaterialTheme.colorScheme.error
                                    f >= 0.8f -> Pastel.YELLOW.strong
                                    else -> Pastel.MINT.strong
                                }
                            )
                    )
                }
                val left = budget - used
                val daysLeft = daysBetween(today, span.end) + 1
                Text(
                    when {
                        over -> "超出预算 ${formatMoney(-left)}" + if (today in span) "，这个月剩下的日子省着点吧" else ""
                        today.isBefore(span.start) -> "还没到这个月"
                        today in span -> "还剩 ${formatMoney(left)}，这个月还有 $daysLeft 天，平均每天能花 ${formatMoney(left / daysLeft)}"
                        else -> "这个月省下了 ${formatMoney(left)} 👍"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** 花费走势：默认看这个月每天花了多少 */
@Composable
private fun TrendCard(kind: PeriodKind, span: Span, items: List<Expense>, category: ExpenseCategory?, today: LocalDate) {
    val points = remember(span, items) { chartPoints(span, items, today) }
    val daily = span.days <= 62
    val axis: (Int, ChartPoint) -> String? = when {
        kind == PeriodKind.WEEK -> { i, _ -> WEEK_LABELS.getOrNull(i) }
        kind == PeriodKind.MONTH -> { _, p -> p.start.dayOfMonth.takeIf { it == 1 || it % 5 == 0 }?.toString() }
        kind == PeriodKind.YEAR -> { i, p -> if (i % 2 == 0) "${p.start.monthValue}月" else null }
        else -> { i, p ->
            if (i == 0 || i == points.lastIndex || i == points.size / 2) {
                if (daily) "${p.start.monthValue}/${p.start.dayOfMonth}" else "${p.start.year % 100}/${p.start.monthValue}"
            } else null
        }
    }
    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            SectionTitle(if (category != null) "${category.name}的走势" else "花费走势")
            Text(
                if (daily) "每天花了多少，点图上的位置可以看具体金额" else "每个月花了多少，点图上的位置可以看具体金额",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, bottom = 8.dp),
            )
            TrendChart(points, category?.color ?: Pastel.PINK.strong, axis)
        }
    }
}

/** 花在哪里：甜甜圈图 + 每个分类的金额、占比、和上一段比 */
@Composable
private fun CategoryCard(
    current: SpendStats,
    previous: SpendStats,
    previousName: String,
    book: CategoryBook,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    // 这段和上一段只要有花费的分类都列出来，按这段的金额排
    val ids = remember(current, previous) {
        (current.byCategory.map { it.first } + previous.byCategory.map { it.first }).distinct()
            .sortedByDescending { current.amountOf(it) }
    }
    val max = current.byCategory.firstOrNull()?.second ?: 0.0
    PawCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            SectionTitle("花在哪里")
            if (current.byCategory.isEmpty()) {
                Text(
                    "这段时间还没有花费",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            } else {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DonutChart(
                        slices = current.byCategory.map { (id, amount) -> book.of(id).color to amount },
                        centerTop = formatMoney(current.total),
                        centerBottom = "${current.byCategory.size} 类",
                        highlight = current.byCategory.indexOfFirst { it.first == selected }.takeIf { it >= 0 },
                    )
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        current.byCategory.take(5).forEach { (id, amount) ->
                            val c = book.of(id)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(c.color)
                                )
                                Text(" ${c.name}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text("${(amount / current.total * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (current.byCategory.size > 5) {
                            Text("还有 ${current.byCategory.size - 5} 类见下面", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            ids.forEach { id ->
                val c = book.of(id)
                val amount = current.amountOf(id)
                val diff = amount - previous.amountOf(id)
                val on = id == selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (on) c.color.copy(alpha = 0.15f) else Color.Transparent)
                        .clickable { onSelect(id) }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryIcon(c, size = 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(formatMoney(amount), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(fraction(amount, max))
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(c.color)
                            )
                        }
                        Text(
                            listOfNotNull(
                                if (current.total > 0 && amount > 0) "占 ${(amount / current.total * 100).roundToInt()}%" else null,
                                when {
                                    previous.amountOf(id) <= 0 && amount > 0 -> "${previousName}没花"
                                    diff > 0.005 -> "比${previousName}多 ${formatMoney(diff)}"
                                    diff < -0.005 -> "比${previousName}少 ${formatMoney(-diff)}"
                                    else -> "和${previousName}一样"
                                },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (diff < -0.005) PawGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (ids.isNotEmpty()) {
                Text(
                    "点一个分类，只看它的走势和明细；再点一下取消",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, start = 6.dp),
                )
            }
        }
    }
}

/** 花费分析：几句大白话 */
@Composable
private fun InsightCard(lines: List<String>) {
    PawCard(Modifier.fillMaxWidth(), color = Pastel.BLUE.container, ledgeColor = Pastel.BLUE.ledge) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle("花费分析")
            lines.forEach { line ->
                Row {
                    Text("💡", fontSize = 13.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(line, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun ExpenseRow(expense: Expense, category: ExpenseCategory, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryIcon(category)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(category.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (expense.note.isNotBlank()) {
                Text(
                    expense.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(formatMoney(expense.amount), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
    }
}

/**
 * 记一笔花费 / 修改。[onSaveCategory] 不为空时，分类最后多一个「＋ 新分类」，
 * 建好直接选上。
 */
@Composable
fun ExpenseEditor(
    initial: Expense,
    categories: List<ExpenseCategory>,
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit,
    onDelete: (() -> Unit)?,
    onSaveCategory: ((ExpenseCategory) -> Unit)? = null,
) {
    var amount by remember { mutableStateOf(if (initial.amount > 0) formatNumber(initial.amount) else "") }
    var category by remember { mutableStateOf(initial.category) }
    var date by remember { mutableStateOf(initial.date) }
    var note by remember { mutableStateOf(initial.note) }
    var creating by remember { mutableStateOf<ExpenseCategory?>(null) }
    val value = amount.toDoubleOrNull()

    EditorDialog(
        title = if (initial.id == 0L) "记一笔花费" else "编辑花费",
        onDismiss = onDismiss,
        onDelete = onDelete,
        saveEnabled = value != null && value > 0,
        onSave = { onSave(initial.copy(amount = value ?: 0.0, category = category, date = date, note = note.trim())) },
    ) {
        NumberField("金额", amount, { amount = it }, suffix = "元")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { c ->
                FilterChip(selected = c.id == category, onClick = { category = c.id }, label = { Text("${c.emoji} ${c.name}") })
            }
            if (onSaveCategory != null) {
                AssistChip(
                    onClick = {
                        creating = ExpenseCategory(
                            id = "c${System.currentTimeMillis()}",
                            name = "",
                            emoji = "🏷️",
                            sortOrder = (categories.maxOfOrNull { it.sortOrder } ?: 0) + 1,
                        )
                    },
                    label = { Text("＋ 新分类") },
                )
            }
        }
        DateField("日期", date, { it?.let { d -> date = d } })
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("备注") },
            placeholder = { Text("如：皇家狗粮 8kg") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    creating?.let { c ->
        CategoryEditor(
            initial = c,
            isNew = true,
            usedCount = 0,
            onDismiss = { creating = null },
            onSave = {
                onSaveCategory?.invoke(it)
                category = it.id
                creating = null
            },
            onDelete = null,
        )
    }
}

/** 设每月预算，顺便给个参考：最近三个月平均花了多少 */
@Composable
private fun BudgetEditor(current: Double?, expenses: List<Expense>, today: LocalDate, onDismiss: () -> Unit, onSave: (Double?) -> Unit) {
    var text by remember { mutableStateOf(current?.let(::formatNumber) ?: "") }
    val value = text.toDoubleOrNull()?.takeIf { it > 0 }
    val lastMonths = (1L..3L).map { YearMonth.from(today).minusMonths(it) }
    val totals = lastMonths.map { m -> expenses.filter { YearMonth.from(it.date) == m }.sumOf { it.amount } }
    val withData = totals.filter { it > 0 }

    EditorDialog(
        title = "每月预算",
        onDismiss = onDismiss,
        onDelete = if (current != null) ({ onSave(null) }) else null,
        deleteMessage = "不设每月预算了？以后随时可以再设。",
        saveEnabled = value != null,
        onSave = { onSave(value) },
    ) {
        NumberField("每个月最多花", text, { text = it }, suffix = "元")
        Text(
            if (withData.isEmpty()) "按自己的情况填一个大概的数就行，之后随时可以改。"
            else "参考：上个月花了 ${formatMoney(totals.first())}，最近${withData.size}个月平均 ${formatMoney(withData.average())}。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 自选时间段 */
@Composable
private fun RangeEditor(start: LocalDate, end: LocalDate, today: LocalDate, onDismiss: () -> Unit, onSave: (LocalDate, LocalDate) -> Unit) {
    var from by remember { mutableStateOf(start) }
    var to by remember { mutableStateOf(end) }
    EditorDialog(
        title = "选一段时间",
        onDismiss = onDismiss,
        saveEnabled = !from.isAfter(to),
        onSave = { onSave(from, to) },
    ) {
        DateField("从", from, { it?.let { d -> from = d } })
        DateField("到", to, { it?.let { d -> to = d } })
        if (from.isAfter(to)) {
            Text("开始日期不能晚于结束日期", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("最近 7 天" to 6L, "最近 30 天" to 29L, "最近 90 天" to 89L).forEach { (label, back) ->
                AssistChip(onClick = { from = today.minusDays(back); to = today }, label = { Text(label) })
            }
            AssistChip(onClick = { from = today.withDayOfYear(1); to = today }, label = { Text("今年以来") })
        }
    }
}
