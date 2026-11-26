package com.pawdiary.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** 底部中间「记一笔」按钮的黄色和爪印颜色（深浅模式都用这一套） */
val PawYellow = Color(0xFFFFC93C)
val PawBrown = Color(0xFF5B3A12)

// 暖橙色 + 奶油底色，温暖一点
private val LightColors = lightColorScheme(
    primary = Color(0xFFE8751A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC2),
    onPrimaryContainer = Color(0xFF3A1A00),
    secondary = Color(0xFF8D6E63),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFBE3D3),
    onSecondaryContainer = Color(0xFF3E2723),
    tertiary = Color(0xFF3F8F6B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCDEEDC),
    onTertiaryContainer = Color(0xFF00210F),
    background = Color(0xFFFFF8F2),
    onBackground = Color(0xFF231A14),
    surface = Color(0xFFFFF8F2),
    onSurface = Color(0xFF231A14),
    surfaceVariant = Color(0xFFF3E1D3),
    onSurfaceVariant = Color(0xFF6B5A4E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFF3EA),
    surfaceContainer = Color(0xFFFCEDE2),
    surfaceContainerHigh = Color(0xFFF8E7DA),
    surfaceContainerHighest = Color(0xFFF3E1D3),
    outline = Color(0xFF9C8B7F),
    outlineVariant = Color(0xFFE6D3C4),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB77C),
    onPrimary = Color(0xFF4A2800),
    primaryContainer = Color(0xFF6A3B00),
    onPrimaryContainer = Color(0xFFFFDCC2),
    secondary = Color(0xFFE7BDB0),
    onSecondary = Color(0xFF442A21),
    secondaryContainer = Color(0xFF5D4036),
    onSecondaryContainer = Color(0xFFFFDBD0),
    tertiary = Color(0xFF9AD4B4),
    onTertiary = Color(0xFF003822),
    tertiaryContainer = Color(0xFF1F5F43),
    onTertiaryContainer = Color(0xFFCDEEDC),
    background = Color(0xFF1B1511),
    onBackground = Color(0xFFF0DFD4),
    surface = Color(0xFF1B1511),
    onSurface = Color(0xFFF0DFD4),
    surfaceVariant = Color(0xFF52443A),
    onSurfaceVariant = Color(0xFFD7C3B5),
    surfaceContainerLowest = Color(0xFF2A211B),
    surfaceContainerLow = Color(0xFF231C17),
    surfaceContainer = Color(0xFF282019),
    surfaceContainerHigh = Color(0xFF32291F),
    surfaceContainerHighest = Color(0xFF3D332A),
    outline = Color(0xFFA08D80),
    outlineVariant = Color(0xFF52443A),
)

@Composable
fun PawTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
