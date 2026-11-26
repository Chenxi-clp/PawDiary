package com.pawdiary.app.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.Dog
import com.pawdiary.app.ui.theme.PawPink
import com.pawdiary.app.ui.theme.PawTheme
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

/** 每个页面统一的外框：波点底 + 顶部大标题（上面可以有一行灰色小字）+ 右下角按钮 */
@Composable
fun PawScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = Modifier.pawBackground(),
        topBar = {
            // 标题栏铺一层同样的波点底，列表往上滚时内容不会透出来
            Box(Modifier.pawBackground()) {
            TopAppBar(
                title = {
                    Column {
                        if (subtitle != null) {
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Text(
                            title,
                            // 一级页面的标题又大又粗，二级页面（有返回键）小一号
                            fontSize = if (onBack == null) 28.sp else 22.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                        )
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回") }
                    }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
            }
        },
        floatingActionButton = floatingActionButton,
        containerColor = Color.Transparent,
        // 底部导航栏的留白由外层处理，这里不再重复留
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        content = content,
    )
}

/** 粉白底色上一层淡淡的小波点 */
@Composable
fun Modifier.pawBackground(): Modifier {
    val background = MaterialTheme.colorScheme.background
    val dot = PawTheme.extras.dots
    val density = LocalDensity.current
    val brush = remember(background, dot, density) {
        // 画一小块「底色 + 一个点」，然后平铺
        val step = with(density) { 14.dp.toPx() }.roundToInt().coerceAtLeast(1)
        val tile = ImageBitmap(step, step)
        val canvas = androidx.compose.ui.graphics.Canvas(tile)
        canvas.drawRect(0f, 0f, step.toFloat(), step.toFloat(), Paint().apply { color = background })
        canvas.drawCircle(Offset(step / 2f, step / 2f), with(density) { 1.6.dp.toPx() }, Paint().apply { color = dot })
        ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
    }
    return background(brush)
}

/** 列表的内边距：左右 16，顶部让出标题栏，底部给悬浮按钮留空间 */
fun listPadding(scaffoldPadding: PaddingValues, bottom: Dp = 96.dp) = PaddingValues(
    start = 16.dp,
    end = 16.dp,
    top = scaffoldPadding.calculateTopPadding() + 4.dp,
    bottom = scaffoldPadding.calculateBottomPadding() + bottom,
)

/** 卡片、按钮底下那道实色「台阶」，看起来像能按下去的小玩具 */
fun Modifier.ledge(color: Color, radius: Dp, height: Dp = 4.dp): Modifier =
    drawBehind {
        val h = height.toPx()
        drawRoundRect(color, topLeft = Offset(0f, h), size = Size(size.width, size.height - h), cornerRadius = CornerRadius(radius.toPx()))
    }.padding(bottom = height)

/** 右下角的深梅色药丸按钮 */
@Composable
fun AddFab(text: String, icon: ImageVector = Icons.Filled.Add, onClick: () -> Unit) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { Icon(icon, contentDescription = null) },
        text = { Text(text, fontWeight = FontWeight.Bold) },
        shape = RoundedCornerShape(50),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
        modifier = Modifier.ledge(if (PawTheme.extras.dark) Color(0xFFC86A84) else Color(0xFF1E151E), 28.dp, 5.dp),
    )
}

/**
 * 白色圆角卡片，底下一道台阶。[color] / [ledgeColor] 可以换成糖果色（见 Pastel）。
 * 卡片总是撑满 [modifier] 给的宽度。
 */
@Composable
fun PawCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ledgeColor: Color = PawTheme.extras.ledge,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors(containerColor = color)
    val shape = RoundedCornerShape(CARD_RADIUS)
    Box(modifier.ledge(ledgeColor, CARD_RADIUS)) {
        if (onClick != null) {
            Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = shape, colors = colors, content = content)
        } else {
            Card(modifier = Modifier.fillMaxWidth(), shape = shape, colors = colors, content = content)
        }
    }
}

private val CARD_RADIUS = 24.dp

/** 小标题：前面一个粉色爪印，右边可以放「全部」「设置」之类的按钮 */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Pets, contentDescription = null, tint = PawPink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
        action()
    }
}

/** 卡片里分隔每一行的粉色虚线 */
@Composable
fun PawDivider(modifier: Modifier = Modifier) {
    val color = PawTheme.extras.ledge
    Canvas(
        modifier
            .fillMaxWidth()
            .height(2.dp)
    ) {
        drawLine(
            color,
            Offset(0f, size.height / 2),
            Offset(size.width, size.height / 2),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
        )
    }
}

/** 一排「药丸」切换：白色底槽，选中的那格变成深梅色 */
@Composable
fun <T> PillSwitcher(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = true,
) {
    Row(
        modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .ledge(PawTheme.extras.ledge, 50.dp, 3.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(4.dp)
    ) {
        options.forEach { option ->
            val on = option == selected
            Text(
                label(option),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .then(if (fillWidth) Modifier.weight(1f) else Modifier)
                    .clip(RoundedCornerShape(50))
                    .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { if (!on) onSelect(option) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

/** 标题栏右边的白色小药丸按钮：emoji + 文字 */
@Composable
fun HeaderAction(emoji: String, text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .padding(end = 12.dp)
            .ledge(PawTheme.extras.ledge, 50.dp, 3.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(emoji, fontSize = 15.sp)
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun EmptyState(emoji: String, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 56.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(emoji, fontSize = 52.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** emoji 小图标：圆角方块，糖果色浅底 */
@Composable
fun EmojiBadge(emoji: String, modifier: Modifier = Modifier, size: Dp = 44.dp, color: Color = MaterialTheme.colorScheme.primaryContainer) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        Text(emoji, fontSize = (size.value * 0.48f).sp)
    }
}

@Composable
fun rememberPhotoFile(name: String): File {
    val app = LocalContext.current.applicationContext as PawApp
    return remember(name) { app.photos.file(name) }
}

@Composable
fun DogAvatar(dog: Dog, size: Dp, modifier: Modifier = Modifier) {
    val avatar = dog.avatar
    if (avatar == null) {
        EmojiBadge("🐶", modifier, size)
    } else {
        AsyncImage(
            model = rememberPhotoFile(avatar),
            contentDescription = dog.name,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape),
        )
    }
}

/** 一排可单选的小标签 */
@Composable
fun <T> ChipSelector(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(selected = option == selected, onClick = { onSelect(option) }, label = { Text(label(option)) })
        }
    }
}

/** 只允许输入数字的输入框 */
@Composable
fun NumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    decimal: Boolean = true,
) {
    val pattern = if (decimal) Regex("""\d{0,7}(\.\d{0,2})?""") else Regex("""\d{0,5}""")
    OutlinedTextField(
        value = value,
        onValueChange = { if (pattern.matches(it)) onValueChange(it) },
        label = { Text(label) },
        suffix = suffix?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}

/** 点击后弹出日历选日期 */
@Composable
fun DateField(
    label: String,
    date: LocalDate?,
    onDateChange: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
    clearable: Boolean = false,
) {
    var open by remember { mutableStateOf(false) }
    val showClear = clearable && date != null
    Box(modifier) {
        OutlinedTextField(
            value = date?.let(::formatDate) ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            placeholder = { Text("点击选择") },
            singleLine = true,
            trailingIcon = if (showClear) {
                { IconButton(onClick = { onDateChange(null) }) { Icon(Icons.Filled.Close, contentDescription = "清除") } }
            } else null,
            modifier = Modifier.fillMaxWidth(),
        )
        // 盖一层透明的点击区域（避开右边的清除按钮）
        Box(
            Modifier
                .matchParentSize()
                .padding(end = if (showClear) 48.dp else 0.dp)
                .semantics { contentDescription = label }
                .clickable { open = true }
        )
    }
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = (date ?: LocalDate.now()).toUtcMillis())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onDateChange(it.utcMillisToDate()) }
                    open = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("取消") } },
        ) {
            DatePicker(state = state)
        }
    }
}

/** 点击后弹出表盘选时间 */
@Composable
fun TimeField(label: String, time: LocalTime, onTimeChange: (LocalTime) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = formatTime(time),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            Modifier
                .matchParentSize()
                .semantics { contentDescription = label }
                .clickable { open = true }
        )
    }
    if (open) {
        val state = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    onTimeChange(LocalTime.of(state.hour, state.minute))
                    open = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("取消") } },
            text = { TimePicker(state = state) },
        )
    }
}

/**
 * 新增 / 编辑用的弹窗。传了 [onDelete] 就会显示「删除」按钮（删除前会再确认一次）。
 * 点弹窗外面不会关闭，免得误触丢了填好的内容。
 */
@Composable
fun EditorDialog(
    title: String,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    saveEnabled: Boolean = true,
    onDelete: (() -> Unit)? = null,
    deleteMessage: String = "删除后无法恢复。",
    content: @Composable ColumnScope.() -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        },
        confirmButton = { TextButton(onClick = onSave, enabled = saveEnabled) { Text("保存") } },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text("删除") }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
        properties = DialogProperties(dismissOnClickOutside = false),
    )
    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("确定删除吗？") },
            text = { Text(deleteMessage) },
            confirmButton = {
                TextButton(
                    onClick = { confirmDelete = false; onDelete() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
        )
    }
}

/** 「‹ 标题 ›」翻页条，标题居中，右边可以放「回到今天」 */
@Composable
fun PeriodHeader(
    title: String,
    subtitle: String?,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    todayLabel: String?,
    onToday: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onPrev) { Icon(Icons.Filled.ChevronLeft, contentDescription = "往前") }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        IconButton(onClick = onNext) { Icon(Icons.Filled.ChevronRight, contentDescription = "往后") }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (todayLabel != null) {
                TextButton(onClick = onToday, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text(todayLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
