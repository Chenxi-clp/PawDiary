package com.pawdiary.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * 画风参照用户收集的宠物 App 截图（~/Desktop/idea/汪汪日记-画风/）：
 * 粉白波点底、白卡片下面一道实色「台阶」、选中用深梅色、各类别用糖果色浅底、数字又大又粗。
 */

/** 底部中间「记一笔」按钮的黄色、它下面的台阶色、爪印颜色（深浅模式都用这一套） */
val PawYellow = Color(0xFFFFD25C)
val PawYellowLedge = Color(0xFFE8B32A)
val PawBrown = Color(0xFF3B2D3A)

/** 小标题前面的粉色爪印 */
val PawPink = Color(0xFFFE8EAA)

/** 涨了 / 完成了 用的绿色 */
val PawGreen = Color(0xFF0F9460)

/** 糖果色：浅色底 + 下面台阶的颜色。分类卡片、图标底色用 */
enum class Pastel(
    val light: Color,
    val lightLedge: Color,
    val dark: Color,
    val darkLedge: Color,
    /** 这个颜色本身（画进度环、图表用） */
    val strong: Color,
) {
    PINK(Color(0xFFFED2DE), Color(0xFFF5AFC2), Color(0xFF4A2B37), Color(0xFF2C1820), Color(0xFFFE8EAA)),
    YELLOW(Color(0xFFFEF1C2), Color(0xFFF2D98A), Color(0xFF4A3F1E), Color(0xFF2C2510), Color(0xFFFFC93C)),
    MINT(Color(0xFFDBF5EA), Color(0xFFA9E3CB), Color(0xFF1E4A3B), Color(0xFF102C22), Color(0xFF5FD3A6)),
    BLUE(Color(0xFFDBEAFF), Color(0xFFA9CBF5), Color(0xFF223A57), Color(0xFF122134), Color(0xFF6FA9ED)),
    LAVENDER(Color(0xFFECE7FD), Color(0xFFCFC3F7), Color(0xFF392F57), Color(0xFF211A34), Color(0xFFA98FF5)),
    PEACH(Color(0xFFFDE4D8), Color(0xFFF2C3AD), Color(0xFF4A3127), Color(0xFF2C1C15), Color(0xFFF59E7A)),
}

/** Material 配色里没有的几样：卡片台阶、底纹波点、是不是深色模式 */
@Immutable
data class PawExtras(val ledge: Color, val dots: Color, val dark: Boolean)

private val LightExtras = PawExtras(ledge = Color(0xFFF4E2E6), dots = Color(0xFFFCE3EA), dark = false)
private val DarkExtras = PawExtras(ledge = Color(0xFF120C0F), dots = Color(0xFF261D21), dark = true)

val LocalPawExtras = staticCompositionLocalOf { LightExtras }

object PawTheme {
    val extras: PawExtras
        @Composable @ReadOnlyComposable get() = LocalPawExtras.current
}

/** 当前深浅模式下的糖果色底 */
val Pastel.container: Color
    @Composable @ReadOnlyComposable get() = if (LocalPawExtras.current.dark) dark else light

val Pastel.ledge: Color
    @Composable @ReadOnlyComposable get() = if (LocalPawExtras.current.dark) darkLedge else lightLedge

private val Plum = Color(0xFF3B2D3A)

private val LightColors = lightColorScheme(
    primary = Plum,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFED2DE),
    onPrimaryContainer = Plum,
    secondary = Color(0xFFD9577A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF1C2),
    onSecondaryContainer = Plum,
    tertiary = PawGreen,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDBF5EA),
    onTertiaryContainer = Color(0xFF0B5E3D),
    error = Color(0xFFE5484D),
    errorContainer = Color(0xFFFEE0E0),
    onErrorContainer = Color(0xFF8D1B1F),
    background = Color(0xFFFDF6F6),
    onBackground = Color(0xFF32262E),
    surface = Color(0xFFFDF6F6),
    onSurface = Color(0xFF32262E),
    surfaceVariant = Color(0xFFF7ECEF),
    onSurfaceVariant = Color(0xFF928A8C),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFDF6F6),
    surfaceContainer = Color(0xFFF9EEF1),
    surfaceContainerHigh = Color(0xFFFFF8F9),
    surfaceContainerHighest = Color(0xFFF4E7EB),
    outline = Color(0xFFB7AEB1),
    outlineVariant = Color(0xFFF2E8EB),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFE8EAA),
    onPrimary = Plum,
    primaryContainer = Color(0xFF5A3443),
    onPrimaryContainer = Color(0xFFFED2DE),
    secondary = Color(0xFFFE8EAA),
    onSecondary = Plum,
    secondaryContainer = Color(0xFF4A3F1E),
    onSecondaryContainer = Color(0xFFFEF1C2),
    tertiary = Color(0xFF79DEB7),
    onTertiary = Color(0xFF003822),
    tertiaryContainer = Color(0xFF1E4A3B),
    onTertiaryContainer = Color(0xFFDBF5EA),
    error = Color(0xFFFF8A8E),
    errorContainer = Color(0xFF5C1C20),
    onErrorContainer = Color(0xFFFEE0E0),
    background = Color(0xFF1D1619),
    onBackground = Color(0xFFF2E6EA),
    surface = Color(0xFF1D1619),
    onSurface = Color(0xFFF2E6EA),
    surfaceVariant = Color(0xFF3A2E33),
    onSurfaceVariant = Color(0xFFC2B5BA),
    surfaceContainerLowest = Color(0xFF2A2125),
    surfaceContainerLow = Color(0xFF221A1E),
    surfaceContainer = Color(0xFF332A2E),
    surfaceContainerHigh = Color(0xFF2E2529),
    surfaceContainerHighest = Color(0xFF3D3237),
    outline = Color(0xFF8E8187),
    outlineVariant = Color(0xFF3D3237),
)

@Composable
fun PawTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalPawExtras provides if (dark) DarkExtras else LightExtras) {
        MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
    }
}
