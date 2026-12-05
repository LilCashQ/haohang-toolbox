package com.liyue.mctoolbox.home

import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

/**
 * 浩航 2.0 设计系统。
 *
 * 规矩只有四条，所有页面都按它来：
 * 1. 一切都是直角。圆角是另一种语言，这里不用。
 * 2. 深度只用「硬阴影」表达：向下错开 4dp 的实心色块，没有模糊。
 * 3. 浮雕只给可按的东西：左上亮、右下暗，按下去整体下沉。
 * 4. 颜色只从 [Hx] 里取，页面里不出现零散色值。
 */

/** 全局色板：底、墨、强调三组。 */
object Hx {
    // 底：淡绿白，越靠上越白，用来分层
    val Bg = Color(0xFFF3F8F4)
    val BgSunken = Color(0xFFE6EFE8)
    val Panel = Color(0xFFFFFFFF)
    val PanelHi = Color(0xFFEFF7F1)
    val PanelLo = Color(0xFFE9F2EB)
    val Line = Color(0xFFD5E5D9)
    val LineHi = Color(0xFFB0CCB8)
    val Shadow = Color(0xFFB7D2BE)

    // 墨：三级文字灰度
    val Ink = Color(0xFF1D2B22)
    val Ink2 = Color(0xFF4E6155)
    val Ink3 = Color(0xFF86998C)
    val InkOnAccent = Color(0xFF0C3A22)

    // 强调：淡绿是唯一的主操作色；AccentText / GoldText 是同色系里够深的那一档，用在白底上当文字
    val Accent = Color(0xFF7EDCA2)
    val AccentHi = Color(0xFFA9EEC6)
    val AccentLo = Color(0xFF52BF85)
    val AccentText = Color(0xFF2E9E63)
    val Gold = Color(0xFFF5C04A)
    val GoldLo = Color(0xFFC98F1E)
    val GoldText = Color(0xFF9A6A00)
    val Diamond = Color(0xFF4DB6E8)
    val DiamondLo = Color(0xFF2A86BC)
    val Red = Color(0xFFE8605A)
    val RedLo = Color(0xFFB93B36)
    val Lava = Color(0xFFFF8A3D)
}

/** 按钮的语气。 */
enum class HxTone(val face: Color, val edge: Color, val base: Color, val ink: Color) {
    Accent(Hx.Accent, Hx.AccentHi, Hx.AccentLo, Hx.InkOnAccent),
    Stone(Hx.Panel, Hx.LineHi, Hx.Shadow, Hx.Ink),
    Ghost(Color.Transparent, Hx.LineHi, Color.Transparent, Hx.Ink2),
    Gold(Hx.Gold, Color(0xFFFFE08A), Hx.GoldLo, Color(0xFF3A2800)),
    Danger(Hx.Red, Color(0xFFFF9A90), Hx.RedLo, Color(0xFFFFFFFF)),
}

/** 面板的语气。 */
enum class HxSurface(val fill: Color, val line: Color) {
    Panel(Hx.Panel, Hx.Line),
    Raised(Hx.PanelHi, Hx.LineHi),
    Sunken(Hx.BgSunken, Hx.Line),
}

// ───────────────────────── 基础修饰 ─────────────────────────

/** 2dp 点阵纹理：让大块底色有「像素」的颗粒感，而不是一片死白。 */
@Composable
fun rememberHxDither(): ShaderBrush {
    val density = LocalDensity.current.density
    return remember(density) {
        val cell = (3f * density).roundToInt().coerceAtLeast(2)
        val size = cell * 2
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val lit = 0x0A334A3C
        for (y in 0 until size) {
            for (x in 0 until size) {
                val on = (x < cell) == (y < cell)
                bitmap.setPixel(x, y, if (on) lit else 0)
            }
        }
        ShaderBrush(ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }
}

/** 页面底：淡绿白 + 点阵纹理。 */
@Composable
fun Modifier.hxPage(): Modifier {
    val dither = rememberHxDither()
    return this
        .background(Hx.Bg)
        .drawBehind { drawRect(dither) }
}

/** 浮雕：左上亮边、右下暗边，纯像素 GUI 的手感。 */
fun Modifier.hxBevel(light: Color, dark: Color, width: Dp = 2.dp): Modifier =
    this.drawWithContent {
        drawContent()
        val w = width.toPx()
        drawRect(light, topLeft = Offset.Zero, size = Size(size.width, w))
        drawRect(light, topLeft = Offset.Zero, size = Size(w, size.height))
        drawRect(dark, topLeft = Offset(0f, size.height - w), size = Size(size.width, w))
        drawRect(dark, topLeft = Offset(size.width - w, 0f), size = Size(w, size.height))
    }

/** 硬阴影：在元素下方错开 [depth] 的实心块。 */
fun Modifier.hxShadow(depth: Dp = 4.dp, color: Color = Hx.Shadow): Modifier =
    this.drawBehind {
        val d = depth.toPx()
        drawRect(color, topLeft = Offset(0f, d), size = size)
    }

/** 下沉：平移实现，不改布局尺寸，列表不会抖。 */
fun Modifier.hxSink(dp: Float): Modifier = this.graphicsLayer { translationY = dp * density }

/** 去掉水波的点击：像素界面不吃涟漪。 */
@Composable
fun Modifier.hxClickable(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return this.clickable(
        interactionSource = interaction,
        indication = null,
        enabled = enabled,
        onClick = onClick,
    )
}

/** 轻点一下的触感反馈。 */
@Composable
fun rememberHaptic(): () -> Unit {
    val view = LocalView.current
    return remember(view) { { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) } }
}

// ───────────────────────── 面板 ─────────────────────────

/**
 * 面板：硬阴影 + 2dp 描边，所有内容的容器。
 * [onClick] 不为空时整体可点，按下有下沉反馈。
 */
@Composable
fun HxPanel(
    modifier: Modifier = Modifier,
    surface: HxSurface = HxSurface.Panel,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sink by animateFloatAsState(if (pressed) 2f else 0f, tween(90), label = "sink")
    val haptics = rememberHaptic()
    Box(
        modifier
            .hxShadow(4.dp)
            .hxSink(sink)
            .background(surface.fill)
            .border(2.dp, surface.line)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null) {
                        haptics()
                        onClick()
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        Column(Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun HxSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    onTrailingClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .background(Hx.Accent),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = Hx.Ink,
        )
        Spacer(Modifier.weight(1f))
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = if (onTrailingClick != null) Hx.Accent else Hx.Ink3,
                modifier = if (onTrailingClick != null) {
                    Modifier.hxClickable { onTrailingClick() }
                } else {
                    Modifier
                },
            )
        }
    }
}

/** 小标签：默认描边款，[filled] 为实心。 */
@Composable
fun HxTag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Hx.Accent,
    filled: Boolean = false,
) {
    Box(
        modifier
            .background(if (filled) color else color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = if (filled) 1f else 0.55f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (filled) Hx.InkOnAccent else lerp(color, Hx.Ink, 0.45f),
            maxLines = 1,
        )
    }
}

// ───────────────────────── 按钮 ─────────────────────────

/**
 * 按钮：MC 菜单式——面板浮在一条深色底座上，按下去面板下沉、底座变薄。
 * [iconRes] 是像素图标资源；[subtitle] 会在主文字下加一行小字。
 */
@Composable
fun HxButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: HxTone = HxTone.Accent,
    iconRes: Int? = null,
    enabled: Boolean = true,
    height: Dp = 46.dp,
    subtitle: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = rememberHaptic()
    val lift by animateFloatAsState(if (pressed) 1f else 4f, tween(90), label = "lift")
    val face = if (enabled) tone.face else Hx.PanelLo
    val base = if (enabled) tone.base else Hx.BgSunken
    val edge = if (enabled) tone.edge else Hx.Line
    val ink = if (enabled) tone.ink else Hx.Ink3
    Box(
        modifier
            .padding(bottom = 4.dp)
            .drawBehind {
                val d = 4.dp.toPx()
                drawRect(base, topLeft = Offset(0f, d), size = size)
            },
    ) {
        Row(
            modifier = Modifier
                .hxSink(4f - lift)
                .fillMaxWidth()
                .heightIn(min = height)
                .background(face)
                .border(2.dp, if (tone == HxTone.Ghost) Hx.Line else edge.copy(alpha = 0.5f))
                .then(
                    if (tone != HxTone.Ghost) {
                        Modifier.hxBevel(edge.copy(alpha = 0.5f), Hx.Shadow.copy(alpha = 0.5f))
                    } else {
                        Modifier
                    },
                )
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                ) {
                    haptics()
                    onClick()
                }
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (iconRes != null) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = ink.copy(alpha = 0.72f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

// ───────────────────────── 输入 ─────────────────────────

/** 搜索框：凹陷槽 + 草绿光标。 */
@Composable
fun HxSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .background(Hx.BgSunken)
            .border(2.dp, Hx.Line)
            .hxBevel(Hx.Shadow.copy(alpha = 0.6f), Hx.LineHi.copy(alpha = 0.35f))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(PixelIcons.navTools),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Hx.Ink3,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Hx.Ink),
                    cursorBrush = SolidColor(Hx.Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier,
                        ),
                )
            }
            if (value.isNotEmpty()) {
                Text(
                    text = "×",
                    style = MaterialTheme.typography.titleMedium,
                    color = Hx.Ink2,
                    modifier = Modifier
                        .hxClickable { onValueChange("") }
                        .padding(horizontal = 6.dp),
                )
            }
        }
    }
}

// ───────────────────────── 列表行 ─────────────────────────

/** 列表行：图标 + 主副标题 + 右侧箭头。 */
@Composable
fun HxRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    iconRes: Int? = null,
    trailing: String? = "›",
    dimmed: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val haptics = rememberHaptic()
    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.hxClickable {
                        haptics()
                        onClick()
                    }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconRes != null) {
            Box(
                Modifier
                    .size(32.dp)
                    .background(Hx.PanelHi)
                    .border(1.dp, Hx.Line),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (dimmed) Hx.Ink3 else Hx.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (dimmed) Hx.Ink3 else Hx.Ink2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.titleMedium,
                color = if (dimmed) Hx.Ink3 else Hx.Accent,
            )
        }
    }
}

/** 面板内部分隔线。 */
@Composable
fun HxDivider(startIndent: Dp = 0.dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = startIndent)
            .height(1.dp)
            .background(Hx.Line),
    )
}

// ───────────────────────── 筛选条 ─────────────────────────

@Composable
fun HxChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconRes: Int? = null,
) {
    val haptics = rememberHaptic()
    Row(
        modifier
            .background(if (selected) Hx.Accent else Hx.Panel)
            .border(2.dp, if (selected) Hx.Accent else Hx.Line)
            .hxClickable {
                haptics()
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconRes != null) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Hx.InkOnAccent else Hx.Ink2,
            maxLines = 1,
        )
    }
}

// ───────────────────────── 进度 ─────────────────────────

/** 像素进度条：12 格；[progress] 为空时做来回扫描。 */
@Composable
fun HxProgress(
    modifier: Modifier = Modifier,
    progress: Float? = null,
) {
    val cells = 12
    val sweep by rememberInfiniteTransition(label = "sweep").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
        label = "sweep",
    )
    val animated by animateFloatAsState(
        targetValue = progress ?: 0f,
        animationSpec = tween(240),
        label = "progress",
    )
    val head = (sweep * (cells + 4)).roundToInt()
    Row(
        modifier
            .fillMaxWidth()
            .height(10.dp)
            .background(Hx.BgSunken)
            .border(1.dp, Hx.Line)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        repeat(cells) { index ->
            val lit = if (progress != null) {
                index < (cells * animated.coerceIn(0f, 1f)).roundToInt()
            } else {
                index in (head - 4) until head
            }
            Box(
                Modifier
                    .weight(1f)
                    .height(6.dp)
                    .background(if (lit) Hx.AccentLo else Hx.PanelHi),
            )
        }
    }
}

// ───────────────────────── 顶栏 / 底栏 ─────────────────────────

/** 子页面顶栏：返回 + 标题 + 右侧动作。 */
@Composable
fun HxTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val haptics = rememberHaptic()
    Row(
        modifier
            .fillMaxWidth()
            .background(Hx.PanelLo)
            .border(2.dp, Hx.Line)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Box(
                Modifier
                    .size(36.dp)
                    .background(Hx.PanelHi)
                    .border(2.dp, Hx.LineHi)
                    .hxClickable {
                        haptics()
                        onBack()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("‹", style = MaterialTheme.typography.titleLarge, color = Hx.Ink)
            }
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Hx.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

data class HxNavItem(val label: String, val iconRes: Int)

/** 底栏：热键栏式的三格，选中格是草方块。 */
@Composable
fun HxNavBar(
    items: List<HxNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptic()
    Row(
        modifier
            .fillMaxWidth()
            .background(Hx.PanelLo)
            .border(2.dp, Hx.Line)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (selected) {
                            Modifier
                                .hxShadow(3.dp)
                                .background(Hx.Accent)
                                .border(2.dp, Hx.Accent)
                        } else {
                            Modifier
                                .background(Hx.Panel)
                                .border(2.dp, Hx.Line)
                        },
                    )
                    .hxClickable {
                        if (!selected) haptics()
                        onSelect(index)
                    }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(item.iconRes),
                    contentDescription = item.label,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) Hx.InkOnAccent else Hx.Ink2,
                )
            }
        }
    }
}

// ───────────────────────── 对话框 ─────────────────────────

/** 像素对话框：标题条 + 正文 + 底部两枚按钮。 */
@Composable
fun HxDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit,
    imageRes: Int? = null,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    dismissLabel: String = "知道了",
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .hxShadow(6.dp)
                .background(Hx.Panel)
                .border(2.dp, Hx.LineHi),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Hx.PanelHi)
                    .border(2.dp, Hx.Line)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(Hx.Accent),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Hx.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (imageRes != null) {
                    Image(
                        painter = painterResource(imageRes),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        contentScale = ContentScale.Fit,
                    )
                }
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Hx.Ink2,
                    lineHeight = 22.sp,
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (primaryLabel != null && onPrimary != null) {
                    HxButton(
                        text = primaryLabel,
                        onClick = onPrimary,
                        tone = HxTone.Accent,
                        height = 42.dp,
                        modifier = Modifier.weight(1f),
                    )
                }
                HxButton(
                    text = dismissLabel,
                    onClick = onDismiss,
                    tone = HxTone.Stone,
                    height = 42.dp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** 工具格：图标 + 标题 + 两行说明，长按回调 [onLongClick]。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HxToolTile(
    title: String,
    subtitle: String,
    iconRes: Int,
    modifier: Modifier = Modifier,
    available: Boolean = true,
    pinned: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
) {
    val haptics = rememberHaptic()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sink by animateFloatAsState(if (pressed) 2f else 0f, tween(90), label = "tileSink")
    Box(
        modifier
            // 固定高度：同一行里说明长短不一时，格子仍然等高
            .height(128.dp)
            .hxShadow(4.dp)
            .hxSink(sink)
            .background(if (available) Hx.Panel else Hx.PanelLo)
            .border(2.dp, if (pressed) Hx.Accent else Hx.Line)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    if (available) {
                        haptics()
                        onClick()
                    }
                },
                onLongClick = onLongClick?.let {
                    {
                        haptics()
                        it()
                    }
                },
            )
            .padding(12.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(34.dp)
                        .background(if (available) Hx.PanelHi else Hx.Panel)
                        .border(1.dp, Hx.Line),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                when {
                    pinned -> HxTag("置顶", color = Hx.Gold)
                    !available -> HxTag("开发中", color = Hx.Ink3)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (available) Hx.Ink else Hx.Ink3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (available) Hx.Ink2 else Hx.Ink3,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp,
            )
        }
    }
}
