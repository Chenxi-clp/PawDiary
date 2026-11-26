package com.pawdiary.app.ui.expense

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.Expense
import com.pawdiary.app.data.ExpenseCategory
import com.pawdiary.app.ui.common.AddFab
import com.pawdiary.app.ui.common.ChipSelector
import com.pawdiary.app.ui.common.DateField
import com.pawdiary.app.ui.common.EditorDialog
import com.pawdiary.app.ui.common.EmptyState
import com.pawdiary.app.ui.common.NumberField
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.currentDogState
import com.pawdiary.app.ui.common.forDog
import com.pawdiary.app.ui.common.formatMoney
import com.pawdiary.app.ui.common.formatNumber
import com.pawdiary.app.ui.common.friendlyDate
import com.pawdiary.app.ui.common.listPadding
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.toState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

class ExpenseViewModel(private val app: PawApp) : ViewModel() {
    private val dog = app.currentDogState(viewModelScope)
    val month = MutableStateFlow(YearMonth.now())

    val expenses = combine(app.currentDog(), month) { d, m -> d to m }
        .flatMapLatest { (d, m) ->
            if (d == null) flowOf(emptyList())
            else app.db.expenseDao().observeBetween(d.id, m.atDay(1), m.plusMonths(1).atDay(1))
        }
        .toState(viewModelScope, emptyList())

    val total = app.currentDog().forDog(0.0) { app.db.expenseDao().observeTotal(it) }.toState(viewModelScope, 0.0)

    fun previousMonth() = month.update { it.minusMonths(1) }
    fun nextMonth() = month.update { it.plusMonths(1) }

    fun newExpense(): Expense? = dog.value?.let { Expense(dogId = it.id, category = ExpenseCategory.FOOD, amount = 0.0, date = LocalDate.now()) }
    fun save(expense: Expense) = viewModelScope.launch { app.db.expenseDao().upsert(expense) }
    fun delete(expense: Expense) = viewModelScope.launch { app.db.expenseDao().delete(expense) }
}

@Composable
fun ExpenseScreen(onBack: () -> Unit) {
    val vm = pawViewModel { ExpenseViewModel(it) }
    val month by vm.month.collectAsStateWithLifecycle()
    val expenses by vm.expenses.collectAsStateWithLifecycle()
    val total by vm.total.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Expense?>(null) }

    val monthTotal = expenses.sumOf { it.amount }
    val byCategory = remember(expenses) {
        expenses.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.amount } }.toList().sortedByDescending { it.second }
    }
    val byDay = remember(expenses) { expenses.groupBy { it.date } }

    PawScaffold(
        title = "花费记账",
        onBack = onBack,
        floatingActionButton = { AddFab("记一笔") { editing = vm.newExpense() } },
    ) { padding ->
        LazyColumn(contentPadding = listPadding(padding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    IconButton(onClick = vm::previousMonth) { Icon(Icons.Filled.ChevronLeft, contentDescription = "上个月") }
                    Text("${month.year}年${month.monthValue}月", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = vm::nextMonth, enabled = month < YearMonth.now()) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = "下个月")
                    }
                }
            }
            item {
                PawCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("本月花费", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatMoney(monthTotal), fontSize = 32.sp, fontWeight = FontWeight.Bold)
                        Text("养它累计花了 ${formatMoney(total)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (byCategory.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            byCategory.forEach { (category, amount) ->
                                CategoryBar(category, amount, if (monthTotal > 0) (amount / monthTotal).toFloat() else 0f)
                            }
                        }
                    }
                }
            }
            if (expenses.isEmpty()) {
                item { EmptyState("🧾", "这个月还没有花费记录") }
            }
            byDay.forEach { (date, items) ->
                item(key = date.toEpochDay()) {
                    Row(Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)) {
                        Text(friendlyDate(date), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text(formatMoney(items.sumOf { it.amount }), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item(key = "card-${date.toEpochDay()}") {
                    PawCard(Modifier.fillMaxWidth()) {
                        items.forEachIndexed { index, expense ->
                            ExpenseRow(expense, onClick = { editing = expense })
                            if (index < items.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }
        }
    }

    editing?.let { expense ->
        ExpenseEditor(
            initial = expense,
            onDismiss = { editing = null },
            onSave = { vm.save(it); editing = null },
            onDelete = if (expense.id != 0L) ({ vm.delete(expense); editing = null }) else null,
        )
    }
}

@Composable
private fun CategoryBar(category: ExpenseCategory, amount: Double, fraction: Float) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${category.emoji} ${category.label}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(96.dp))
        LinearProgressIndicator(
            progress = { fraction },
            strokeCap = StrokeCap.Round,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            gapSize = 0.dp,
            drawStopIndicator = {},
            modifier = Modifier
                .weight(1f)
                .height(8.dp),
        )
        Text(
            formatMoney(amount),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .width(80.dp)
                .padding(start = 8.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun ExpenseRow(expense: Expense, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(expense.category.emoji, fontSize = 24.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(expense.category.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
        Text(formatMoney(expense.amount), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ExpenseEditor(
    initial: Expense,
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var amount by remember { mutableStateOf(if (initial.amount > 0) formatNumber(initial.amount) else "") }
    var category by remember { mutableStateOf(initial.category) }
    var date by remember { mutableStateOf(initial.date) }
    var note by remember { mutableStateOf(initial.note) }
    val value = amount.toDoubleOrNull()

    EditorDialog(
        title = if (initial.id == 0L) "记一笔花费" else "编辑花费",
        onDismiss = onDismiss,
        onDelete = onDelete,
        saveEnabled = value != null && value > 0,
        onSave = { onSave(initial.copy(amount = value ?: 0.0, category = category, date = date, note = note.trim())) },
    ) {
        NumberField("金额", amount, { amount = it }, suffix = "元")
        ChipSelector(ExpenseCategory.entries, category, { "${it.emoji} ${it.label}" }, { category = it })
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
}
