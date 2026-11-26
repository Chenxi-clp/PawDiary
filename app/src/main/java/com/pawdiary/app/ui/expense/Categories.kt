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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pawdiary.app.data.BuiltinCategory
import com.pawdiary.app.data.ExpenseCategory
import com.pawdiary.app.ui.common.AddFab
import com.pawdiary.app.ui.common.EditorDialog
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.formatMoney
import com.pawdiary.app.ui.common.listPadding
import com.pawdiary.app.ui.common.pawViewModel

/** 分类的颜色，按分类的排序号取，加了新分类以后老分类的颜色也不会变 */
private val CATEGORY_COLORS = listOf(
    Color(0xFFFFB74D), // 口粮 橙
    Color(0xFFF48FB1), // 零食 粉
    Color(0xFFE57373), // 医疗 红
    Color(0xFF64B5F6), // 玩具 蓝
    Color(0xFF81C784), // 用品 绿
    Color(0xFF9575CD), // 洗护美容 紫
    Color(0xFF90A4AE), // 其他 灰
    Color(0xFF4DB6AC),
    Color(0xFFFFD54F),
    Color(0xFFA1887F),
    Color(0xFFBA68C8),
    Color(0xFF7986CB),
    Color(0xFFFF8A65),
    Color(0xFFAED581),
)

val ExpenseCategory.color: Color get() = CATEGORY_COLORS[Math.floorMod(sortOrder, CATEGORY_COLORS.size)]

/** 选图标用的 emoji */
private val CATEGORY_EMOJIS = listOf(
    "🍖", "🦴", "🥫", "🍗", "🥩", "🐟", "💊", "💉", "🏥", "🦷", "🧸", "🎾",
    "🧺", "🛏️", "🦮", "🛁", "✂️", "🧴", "👕", "🎀", "🏨", "🛡️", "🎓", "🚗",
    "✈️", "📄", "📷", "🎁", "🎂", "🏠", "💡", "💰",
)

/** 新建分类时的建议 */
private val CATEGORY_SUGGESTIONS = listOf(
    "🏨" to "寄养", "🛡️" to "保险", "🎓" to "训练课", "🚗" to "出行", "👕" to "衣服", "📄" to "办证", "🦮" to "遛狗服务",
)

/**
 * 按 id 找分类。找不到（比如分类被删了、或者数据来自别处）就当成「其他」，保证总能显示出来。
 */
class CategoryBook(val list: List<ExpenseCategory>) {
    private val byId = list.associateBy { it.id }
    private val fallback = byId[BuiltinCategory.OTHER.name]
        ?: ExpenseCategory(BuiltinCategory.OTHER.name, BuiltinCategory.OTHER.label, BuiltinCategory.OTHER.emoji, BuiltinCategory.OTHER.ordinal)

    fun of(id: String): ExpenseCategory = byId[id] ?: fallback

    /** 实际归到哪个分类的 id（找不到的算「其他」） */
    fun resolve(id: String): String = of(id).id
}

/** 分类图标：彩色浅底的圆角方块 */
@Composable
fun CategoryIcon(category: ExpenseCategory, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(category.color.copy(alpha = 0.25f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(category.emoji, fontSize = (size.value * 0.46f).sp)
    }
}

/** 分类管理页：看每个分类用了多少，改名字、换图标、新建、删除 */
@Composable
fun CategoriesScreen(onBack: () -> Unit) {
    val vm = pawViewModel { ExpenseViewModel(it) }
    val categories by vm.categories.collectAsStateWithLifecycle()
    val expenses by vm.expenses.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<ExpenseCategory?>(null) }
    val book = CategoryBook(categories)
    val usage = remember(expenses, categories) { expenses.groupBy { book.resolve(it.category) } }

    PawScaffold(
        title = "花费分类",
        onBack = onBack,
        floatingActionButton = { AddFab("新建分类") { editing = vm.newCategory(categories) } },
    ) { padding ->
        LazyColumn(contentPadding = listPadding(padding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text(
                    "可以建自己的分类，比如「寄养」「保险」「训练课」。自带的分类也能改名字、换图标。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
            items(categories, key = { it.id }) { c ->
                val list = usage[c.id].orEmpty()
                PawCard(Modifier.fillMaxWidth(), onClick = { editing = c }) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CategoryIcon(c)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                if (list.isEmpty()) "还没有花费" else "${list.size} 笔 · 共 ${formatMoney(list.sumOf { it.amount })}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    editing?.let { c ->
        val isNew = categories.none { it.id == c.id }
        CategoryEditor(
            initial = c,
            isNew = isNew,
            usedCount = usage[c.id]?.size ?: 0,
            onDismiss = { editing = null },
            onSave = { vm.saveCategory(it); editing = null },
            onDelete = if (!isNew && c.deletable) ({ vm.deleteCategory(c); editing = null }) else null,
        )
    }
}

/** 新建 / 修改一个分类：名字 + 图标 */
@Composable
fun CategoryEditor(
    initial: ExpenseCategory,
    isNew: Boolean,
    usedCount: Int,
    onDismiss: () -> Unit,
    onSave: (ExpenseCategory) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initial.name) }
    var emoji by remember { mutableStateOf(initial.emoji) }

    EditorDialog(
        title = if (isNew) "新建分类" else "修改分类",
        onDismiss = onDismiss,
        onDelete = onDelete,
        deleteMessage = if (usedCount > 0) "这个分类下的 $usedCount 笔花费会挪到「其他」，花费本身不会删掉。" else "删掉这个分类？",
        saveEnabled = name.isNotBlank(),
        onSave = { onSave(initial.copy(name = name.trim(), emoji = emoji)) },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 8) name = it },
            label = { Text("分类名字") },
            placeholder = { Text("如：寄养") },
            leadingIcon = { Text(emoji, fontSize = 20.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (isNew) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CATEGORY_SUGGESTIONS.forEach { (e, n) ->
                    SuggestionChip(onClick = { emoji = e; name = n }, label = { Text("$e $n") })
                }
            }
        }
        Text("图标", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            (listOf(emoji) + CATEGORY_EMOJIS).distinct().forEach { e ->
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (e == emoji) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable { emoji = e },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(e, fontSize = 19.sp)
                }
            }
        }
        if (!initial.deletable) {
            Text(
                if (initial.id == BuiltinCategory.MEDICAL.name) "「医疗」用来自动记健康记录的花费，只能改名字和图标。"
                else "「其他」用来接收删掉的分类里的花费，只能改名字和图标。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
