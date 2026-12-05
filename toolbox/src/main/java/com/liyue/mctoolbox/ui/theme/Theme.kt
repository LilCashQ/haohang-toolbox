package com.liyue.mctoolbox.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.liyue.mctoolbox.home.Hx

/**
 * 整套界面只用这一套色板：淡绿 + 白。
 *
 * 不再跟随系统深浅色切换——工具子页面用的是 Material3 的 TopAppBar / TextField / Card，
 * 一旦跟着系统换成蓝色系，就会和首页的像素风打架。
 */
private val HxColors = darkColorScheme(
    primary = Hx.Accent,
    onPrimary = Hx.InkOnAccent,
    primaryContainer = Hx.Accent.copy(alpha = 0.30f),
    onPrimaryContainer = Hx.Ink,
    inversePrimary = Hx.AccentHi,
    secondary = Hx.Gold,
    onSecondary = Hx.Ink,
    secondaryContainer = Hx.Gold.copy(alpha = 0.22f),
    onSecondaryContainer = Hx.Ink,
    tertiary = Hx.Diamond,
    onTertiary = Hx.Ink,
    tertiaryContainer = Hx.Diamond.copy(alpha = 0.18f),
    onTertiaryContainer = Hx.Ink,
    background = Hx.Bg,
    onBackground = Hx.Ink,
    surface = Hx.Panel,
    onSurface = Hx.Ink,
    surfaceVariant = Hx.PanelHi,
    onSurfaceVariant = Hx.Ink2,
    surfaceTint = Hx.Accent,
    inverseSurface = Hx.Ink,
    inverseOnSurface = Hx.Bg,
    surfaceContainerLowest = Hx.BgSunken,
    surfaceContainerLow = Hx.PanelLo,
    surfaceContainer = Hx.Panel,
    surfaceContainerHigh = Hx.PanelHi,
    surfaceContainerHighest = Hx.Line,
    outline = Hx.LineHi,
    outlineVariant = Hx.Line,
    error = Hx.Red,
    onError = Color(0xFFFFFFFF),
    errorContainer = Hx.Red.copy(alpha = 0.16f),
    onErrorContainer = Hx.Ink,
    scrim = Color(0x661D2B22),
)

/** 全直角：像素风没有圆角。 */
val LiYueShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp),
)

@Composable
fun LiYueTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = HxColors,
        typography = LiYueTypography,
        shapes = LiYueShapes,
        content = content,
    )
}
