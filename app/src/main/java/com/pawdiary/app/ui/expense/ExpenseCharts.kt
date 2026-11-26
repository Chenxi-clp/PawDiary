package com.pawdiary.app.ui.expense

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pawdiary.app.ui.common.formatMoney
import java.text.DecimalFormat
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

/** 纵轴最大值取个整数：68 → 80，230 → 300，1240 → 1500 */
private fun niceCeil(value: Double): Double {
    if (value <= 0) return 100.0
    val magnitude = 10.0.pow(kotlin.math.floor(log10(value)))
    val steps = listOf(1.0, 1.5, 2.0, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0)
    return steps.first { it * magnitude >= value } * magnitude
}

private fun shortMoney(value: Double): String = "¥" + DecimalFormat("#,##0").format(value)

/**
 * 花费走势折线图。点一下图上任意位置，显示离得最近那天（那个月）花了多少。
 * 还没到的日子不画线。[axisLabel] 决定横轴哪些位置写字。
 */
@Composable
fun TrendChart(points: List<ChartPoint>, color: Color, axisLabel: (Int, ChartPoint) -> String?) {
    var selected by remember(points) { mutableStateOf<Int?>(points.indices.filter { !points[it].future }.maxByOrNull { points[it].amount }?.takeIf { points[it].amount > 0 }) }
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val bubbleText = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
    val bubbleColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val dotFill = MaterialTheme.colorScheme.surfaceContainerLowest
    val past = points.indices.filter { !points[it].future }
    val maxY = niceCeil(points.maxOfOrNull { it.amount } ?: 0.0)

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(190.dp)
            .pointerInput(points) {
                detectTapGestures { tap ->
                    val left = 44.dp.toPx()
                    val right = size.width - 12.dp.toPx()
                    val step = if (points.size > 1) (right - left) / (points.size - 1) else 0f
                    selected = past.minByOrNull { abs(left + step * it - tap.x) }
                }
            }
    ) {
        val left = 44.dp.toPx()
        val right = size.width - 12.dp.toPx()
        val top = 34.dp.toPx()
        val bottom = size.height - 20.dp.toPx()
        val step = if (points.size > 1) (right - left) / (points.size - 1) else 0f
        fun x(i: Int) = if (points.size > 1) left + step * i else (left + right) / 2
        fun y(v: Double) = (bottom - (bottom - top) * (v / maxY)).toFloat()

        // 虚线网格 + 金额刻度
        val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
        for (i in 0..2) {
            val v = maxY * i / 2
            drawLine(gridColor, Offset(left, y(v)), Offset(right, y(v)), strokeWidth = 1.dp.toPx(), pathEffect = if (i == 0) null else dash)
            drawText(measurer, shortMoney(v), Offset(0f, y(v) - 7.dp.toPx()), labelStyle)
        }

        // 折线（只画到今天）
        if (past.isNotEmpty()) {
            val line = Path()
            past.forEachIndexed { k, i ->
                if (k == 0) line.moveTo(x(i), y(points[i].amount))
                else {
                    val p = past[k - 1]
                    val midX = (x(p) + x(i)) / 2
                    line.cubicTo(midX, y(points[p].amount), midX, y(points[i].amount), x(i), y(points[i].amount))
                }
            }
            if (past.size > 1) {
                val area = Path().apply {
                    addPath(line)
                    lineTo(x(past.last()), bottom)
                    lineTo(x(past.first()), bottom)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.3f), Color.Transparent), startY = top, endY = bottom))
            }
            drawPath(line, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            // 点太多时只给有花费的日子画点
            past.forEach { i ->
                if (points.size <= 14 || points[i].amount > 0) {
                    drawCircle(dotFill, radius = 3.5.dp.toPx(), center = Offset(x(i), y(points[i].amount)))
                    drawCircle(color, radius = 3.5.dp.toPx(), center = Offset(x(i), y(points[i].amount)), style = Stroke(2.dp.toPx()))
                }
            }
        }

        // 横轴文字
        points.forEachIndexed { i, p ->
            axisLabel(i, p)?.let { text ->
                val m = measurer.measure(text, labelStyle)
                drawText(m, topLeft = Offset((x(i) - m.size.width / 2).coerceIn(left - 8.dp.toPx(), size.width - m.size.width.toFloat()), bottom + 4.dp.toPx()))
            }
        }

        // 选中的点：竖线 + 气泡
        selected?.let { i ->
            val px = x(i)
            val py = y(points[i].amount)
            drawLine(color.copy(alpha = 0.6f), Offset(px, top - 4.dp.toPx()), Offset(px, bottom), strokeWidth = 1.5.dp.toPx(), pathEffect = dash)
            drawCircle(dotFill, radius = 6.dp.toPx(), center = Offset(px, py))
            drawCircle(color, radius = 6.dp.toPx(), center = Offset(px, py), style = Stroke(3.dp.toPx()))
            val m = measurer.measure("${points[i].label}  ${formatMoney(points[i].amount)}", bubbleText)
            val w = m.size.width + 20.dp.toPx()
            val h = m.size.height + 8.dp.toPx()
            val bx = (px - w / 2).coerceIn(0f, size.width - w)
            drawRoundRect(bubbleColor, Offset(bx, 0f), Size(w, h), CornerRadius(h / 2))
            drawText(m, topLeft = Offset(bx + 10.dp.toPx(), 4.dp.toPx()))
        }
    }
}

/** 甜甜圈图：每个分类一段，中间写总数。[highlight] 不为空时，其他分类变淡 */
@Composable
fun DonutChart(
    slices: List<Pair<Color, Double>>,
    centerTop: String,
    centerBottom: String,
    highlight: Int?,
    size: Dp = 132.dp,
) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 20.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            val total = slices.sumOf { it.second }
            if (total <= 0) {
                drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                return@Canvas
            }
            val gap = if (slices.size > 1) 2f else 0f
            var start = -90f
            slices.forEachIndexed { i, (c, v) ->
                val sweep = (v / total * 360f).toFloat()
                val faded = highlight != null && highlight != i
                if (sweep - gap > 0) {
                    drawArc(if (faded) c.copy(alpha = 0.25f) else c, start + gap / 2, sweep - gap, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                }
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerTop, fontSize = 16.sp, fontWeight = FontWeight.Black, maxLines = 1)
            Text(centerBottom, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 预算条和图表的分母可能是 0，统一在这里保护一下 */
fun fraction(part: Double, whole: Double): Float = if (whole <= 0) 0f else (part / whole).toFloat().coerceIn(0f, 1f)
