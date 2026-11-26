package com.pawdiary.app.ui.food

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.Food
import com.pawdiary.app.data.FoodCategory
import com.pawdiary.app.data.FoodLevel
import com.pawdiary.app.data.HealthRecord
import com.pawdiary.app.data.eatenFoods
import com.pawdiary.app.data.matches
import com.pawdiary.app.ui.common.AddFab
import com.pawdiary.app.ui.common.ChipSelector
import com.pawdiary.app.ui.common.EditorDialog
import com.pawdiary.app.ui.common.PawCard
import com.pawdiary.app.ui.common.PawScaffold
import com.pawdiary.app.ui.common.SectionTitle
import com.pawdiary.app.ui.common.currentDog
import com.pawdiary.app.ui.common.forDog
import com.pawdiary.app.ui.common.listPadding
import com.pawdiary.app.ui.common.monthDay
import com.pawdiary.app.ui.common.pawViewModel
import com.pawdiary.app.ui.common.toState
import com.pawdiary.app.ui.theme.Pastel
import com.pawdiary.app.ui.theme.container
import com.pawdiary.app.ui.theme.ledge
import kotlinx.coroutines.launch

/** 不能吃 → 粉红，少量 → 黄，可以吃 → 薄荷绿 */
val FoodLevel.pastel: Pastel
    get() = when (this) {
        FoodLevel.NO -> Pastel.PINK
        FoodLevel.CAUTION -> Pastel.YELLOW
        FoodLevel.OK -> Pastel.MINT
    }

class FoodViewModel(app: PawApp) : ViewModel() {
    private val db = app.db
    val foods = db.foodDao().observe().toState(viewModelScope, emptyList())
    val health = app.currentDog().forDog(emptyList()) { db.healthDao().observe(it) }.toState(viewModelScope, emptyList())

    fun newFood(name: String): Food =
        Food(id = "u${System.currentTimeMillis()}", name = name.trim(), category = FoodCategory.OTHER, level = FoodLevel.CAUTION, reason = "", custom = true)

    fun save(food: Food) = viewModelScope.launch { db.foodDao().upsert(food) }
    fun delete(food: Food) = viewModelScope.launch { db.foodDao().delete(food) }
}

private enum class LevelFilter(val label: String) {
    ALL("全部"),
    NO("❌ 不能吃"),
    CAUTION("⚠️ 少量"),
    OK("✅ 可以吃"),
    MINE("⭐ 我家要注意"),
}

/** 能不能吃：搜索、按程度和种类筛选；我家专属的忌口和吃过的东西放在最上面 */
@Composable
fun FoodScreen(onBack: () -> Unit, autoFocus: Boolean = false) {
    val vm = pawViewModel { FoodViewModel(it) }
    val foods by vm.foods.collectAsStateWithLifecycle()
    val health by vm.health.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableStateOf(LevelFilter.ALL) }
    var category by rememberSaveable { mutableStateOf<FoodCategory?>(null) }
    var viewingId by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Food?>(null) }
    var markingMine by remember { mutableStateOf<Food?>(null) }
    val focus = remember { FocusRequester() }
    if (autoFocus) LaunchedEffect(Unit) { focus.requestFocus() }

    val eaten = remember(foods, health) { eatenFoods(foods, health) }
    val shown = remember(foods, eaten, query, level, category) {
        foods.filter { f ->
            f.matches(query) && (category == null || f.category == category) && when (level) {
                LevelFilter.ALL -> true
                LevelFilter.NO -> f.level == FoodLevel.NO
                LevelFilter.CAUTION -> f.level == FoodLevel.CAUTION
                LevelFilter.OK -> f.level == FoodLevel.OK
                LevelFilter.MINE -> f.mine || f in eaten
            }
        }.sortedWith(compareBy({ it.level.ordinal }, { it.name }))
    }
    val attention = remember(foods, eaten) { foods.filter { it.mine || it in eaten } }

    PawScaffold(
        title = "能不能吃",
        onBack = onBack,
        subtitle = "资料整理自 ASPCA、默克兽医手册、FDA、AKC",
        floatingActionButton = { AddFab("添加食物") { editing = vm.newFood(query) } },
    ) { padding ->
        LazyColumn(contentPadding = listPadding(padding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("搜搜看：酸奶、葡萄、鸡骨头…") },
                    leadingIcon = { Text("🔍", fontSize = 18.sp) },
                    trailingIcon = if (query.isNotEmpty()) {
                        { IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = "清空") } }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus),
                )
            }
            item(key = "levels") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LevelFilter.entries) { l ->
                        FilterChip(selected = l == level, onClick = { level = l }, label = { Text(l.label) }, shape = RoundedCornerShape(50))
                    }
                }
            }
            item(key = "categories") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(selected = category == null, onClick = { category = null }, label = { Text("全部种类") }, shape = RoundedCornerShape(50)) }
                    items(FoodCategory.entries) { c ->
                        FilterChip(
                            selected = c == category,
                            onClick = { category = if (category == c) null else c },
                            label = { Text("${c.emoji} ${c.label}") },
                            shape = RoundedCornerShape(50),
                        )
                    }
                }
            }
            if (attention.isNotEmpty() && query.isBlank() && level == LevelFilter.ALL && category == null) {
                item(key = "attention") { AttentionCard(attention, eaten, onClick = { viewingId = it.id }) }
            }
            if (shown.isEmpty()) {
                item(key = "none") {
                    PawCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (query.isBlank()) "这里还没有" else "没找到「${query.trim()}」", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "资料里没有不代表能吃。拿不准的东西先别给，问问兽医更放心。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (query.isNotBlank()) {
                                OutlinedButton(onClick = { editing = vm.newFood(query) }) { Text("自己添加「${query.trim()}」") }
                            }
                        }
                    }
                }
            }
            items(shown, key = { it.id }) { f -> FoodRow(f, eaten[f], onClick = { viewingId = f.id }) }
            item(key = "note") {
                Text(
                    "以上只是常识参考，不能代替兽医。狗狗误吃了不能吃的东西，记下吃了什么、大概多少、什么时候，尽快联系兽医。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
        }
    }

    viewingId?.let { id ->
        val f = foods.firstOrNull { it.id == id }
        if (f == null) {
            LaunchedEffect(id) { viewingId = null }
        } else {
            FoodDetail(
                food = f,
                eaten = eaten[f].orEmpty(),
                onDismiss = { viewingId = null },
                onToggleMine = { if (f.mine) vm.save(f.copy(mine = false, myNote = "")) else markingMine = f },
                onEdit = { editing = f; viewingId = null },
            )
        }
    }
    markingMine?.let { f ->
        MineEditor(f, onDismiss = { markingMine = null }, onSave = { note -> vm.save(f.copy(mine = true, myNote = note)); markingMine = null })
    }
    editing?.let { f ->
        FoodEditor(
            initial = f,
            isNew = foods.none { it.id == f.id },
            onDismiss = { editing = null },
            onSave = { vm.save(it); editing = null },
            onDelete = if (f.custom && foods.any { it.id == f.id }) ({ vm.delete(f); editing = null }) else null,
        )
    }
}

/** 「我家要注意」：标了我家不能吃的 + 误食过的 */
@Composable
private fun AttentionCard(foods: List<Food>, eaten: Map<Food, List<HealthRecord>>, onClick: (Food) -> Unit) {
    PawCard(Modifier.fillMaxWidth(), color = Pastel.PINK.container, ledgeColor = Pastel.PINK.ledge) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle("我家要注意")
            foods.forEach { f ->
                val ate = eaten[f]
                Text(
                    buildString {
                        append(if (f.mine) "⭐ " else "🚨 ")
                        append(f.name)
                        if (f.mine && f.myNote.isNotBlank()) append("：${f.myNote}")
                        if (ate != null) append("（吃过 ${ate.size} 次，最近 ${monthDay(ate.maxOf { it.date })}）")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onClick(f) }
                        .padding(vertical = 2.dp),
                )
            }
            Text("点下面列表里的食物，可以标成「我家不能吃」", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LevelBadge(level: FoodLevel, size: Int = 40) {
    Box(
        Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size * 0.32f).dp))
            .background(level.pastel.container),
        contentAlignment = Alignment.Center,
    ) {
        Text(level.emoji, fontSize = (size * 0.45f).sp)
    }
}

@Composable
private fun Tag(text: String, bg: Color, fg: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = fg,
        modifier = Modifier
            .padding(start = 6.dp)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

@Composable
private fun FoodRow(food: Food, eaten: List<HealthRecord>?, onClick: () -> Unit) {
    PawCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            LevelBadge(food.level)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(food.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (eaten != null) Tag("吃过", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                    if (food.mine) Tag("我家不能吃", Pastel.YELLOW.container, MaterialTheme.colorScheme.onSurface)
                }
                Text(
                    "${food.level.label} · ${food.reason.ifBlank { "还没写原因" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 点开一种食物：能不能吃、为什么、怎么给、资料来源、吃过的记录 */
@Composable
private fun FoodDetail(food: Food, eaten: List<HealthRecord>, onDismiss: () -> Unit, onToggleMine: () -> Unit, onEdit: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${food.category.emoji} ${food.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LevelBadge(food.level, 36)
                    Text(
                        "  ${food.level.label}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                if (food.mine) {
                    Text(
                        "⭐ 我家不能吃" + if (food.myNote.isNotBlank()) "：${food.myNote}" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Pastel.YELLOW.container)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                if (eaten.isNotEmpty()) {
                    Text(
                        "🚨 吃过 ${eaten.size} 次：" + eaten.sortedByDescending { it.date }.joinToString("、") { "${monthDay(it.date)}（${it.title}）" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                DetailBlock("对狗狗的影响", food.reason.ifBlank { "还没写" })
                if (food.tip.isNotBlank()) DetailBlock(if (food.level == FoodLevel.NO) "要注意" else "怎么给", food.tip)
                DetailBlock("资料来源", if (food.custom) "自己添加的" else food.source.ifBlank { "—" })
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("知道了") } },
        dismissButton = {
            Row {
                TextButton(onClick = onToggleMine) { Text(if (food.mine) "取消我家标记" else "⭐ 我家不能吃") }
                TextButton(onClick = onEdit) { Text("编辑") }
            }
        },
    )
}

@Composable
private fun DetailBlock(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(body, style = MaterialTheme.typography.bodyMedium)
    }
}

/** 标成「我家不能吃」，写个原因 */
@Composable
private fun MineEditor(food: Food, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var note by remember { mutableStateOf(food.myNote) }
    EditorDialog(title = "⭐ 我家不能吃：${food.name}", onDismiss = onDismiss, onSave = { onSave(note.trim()) }) {
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("原因（选填）") },
            placeholder = { Text("如：过敏、吃了会拉肚子") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "标了以后会显示在首页名片的「注意」里，就医摘要也会带上。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 添加 / 修改一种食物（自带的资料也能改） */
@Composable
private fun FoodEditor(initial: Food, isNew: Boolean, onDismiss: () -> Unit, onSave: (Food) -> Unit, onDelete: (() -> Unit)?) {
    var name by remember { mutableStateOf(initial.name) }
    var aliases by remember { mutableStateOf(initial.aliases) }
    var category by remember { mutableStateOf(initial.category) }
    var level by remember { mutableStateOf(initial.level) }
    var reason by remember { mutableStateOf(initial.reason) }
    var tip by remember { mutableStateOf(initial.tip) }

    EditorDialog(
        title = if (isNew) "添加食物" else "编辑：${initial.name}",
        onDismiss = onDismiss,
        onDelete = onDelete,
        saveEnabled = name.isNotBlank(),
        onSave = {
            onSave(initial.copy(name = name.trim(), aliases = aliases.trim(), category = category, level = level, reason = reason.trim(), tip = tip.trim()))
        },
    ) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("食物名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        ChipSelector(FoodLevel.entries, level, { "${it.emoji} ${it.label}" }, { level = it })
        ChipSelector(FoodCategory.entries, category, { "${it.emoji} ${it.label}" }, { category = it })
        OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text("对狗狗的影响") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(value = tip, onValueChange = { tip = it }, label = { Text("怎么给 / 要注意") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = aliases,
            onValueChange = { aliases = it },
            label = { Text("别名（选填，空格隔开，方便搜索）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!initial.custom) {
            Text(
                "这是自带的资料，改了以后以你的为准。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 首页上的「能不能吃？」搜索入口（点了进忌口页并弹出键盘） */
@Composable
fun FoodSearchEntry(onClick: () -> Unit) {
    PawCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🔍", fontSize = 18.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("能不能吃？", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("搜搜看：酸奶、葡萄、鸡骨头…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
