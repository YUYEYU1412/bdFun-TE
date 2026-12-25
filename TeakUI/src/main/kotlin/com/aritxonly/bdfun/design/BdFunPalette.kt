package com.aritxonly.bdfun.design

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLightColorScheme

/** bdFun 的品牌色数据，不持有设置或进程状态。 */
object BdFunPalette {
    val AcPink = Color(0xFFFB7299)
    val AcPinkDeep = Color(0xFFE45C82)
    fun pageBackground(dark: Boolean): Color = if (dark) Color.Black else Color(0xFFF3F3F3)
}

/**
 * 悬浮底栏的固定底部几何（参考 Megurine 的稳定 bottom dock inset）：
 * 取消「抬高底栏」开关后，底栏留白不再随系统全面屏手势条显隐变化。
 * [FixedBottomInset] 保留原开启抬高底栏时的底部留白再净加 6px（+10px - 4px，约 25.3dp @ 520dpi）；
 * [RaisedExtra] 是输入框/渐隐/唱片等协同定位使用的额外抬高（原 16dp 净加 6px）。
 */
object BottomDockMetrics {
    val FixedBottomInset = 25.3.dp
    val RaisedExtra = 17.8.dp
}

fun hyperLightColors(brand: Color) = miuixLightColorScheme(
    primary = brand,
    onPrimary = Color.White,
    primaryVariant = brand,
    onPrimaryVariant = Color(0xFF5A2735),
    secondaryVariant = brand,
    onSecondaryVariant = Color.White,
    background = Color(0xFFF3F3F3),
    onBackground = Color(0xFF191919),
    onBackgroundVariant = Color(0xFF6F6F6F),
    surface = Color(0xFFF3F3F3),
    onSurface = Color(0xFF191919),
    surfaceVariant = Color(0xFFECECEC),
    onSurfaceSecondary = Color(0xFF191919).copy(alpha = 0.8f),
    onSurfaceVariantSummary = Color(0xFF6F6F6F),
    disabledOnSurface = Color(0xFF6F6F6F).copy(alpha = 0.5f),
    surfaceContainer = Color(0xFFFFFFFF),
    onSurfaceContainer = Color(0xFF191919),
    onSurfaceContainerVariant = Color(0xFF6F6F6F),
    surfaceContainerHigh = Color(0xFFE8E8E8),
    onSurfaceContainerHigh = Color(0xFF191919),
    surfaceContainerHighest = Color(0xFFE8E8E8),
    onSurfaceContainerHighest = Color(0xFF191919),
    outline = Color(0xFFD9D9D9),
    dividerLine = Color(0xFFE0E0E0),
)

fun hyperDarkColors(brand: Color, brandDeep: Color) = miuixDarkColorScheme(
    primary = brand,
    onPrimary = Color.White,
    primaryVariant = brandDeep,
    onPrimaryVariant = Color(0xFFFFD9E3),
    secondaryVariant = brandDeep,
    onSecondaryVariant = Color.White,
    background = Color.Black,
    onBackground = Color(0xFFF2F2F2),
    onBackgroundVariant = Color(0xFFA6A6A6),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF2F2F2),
    surfaceVariant = Color(0xFF333333),
    onSurfaceSecondary = Color(0xFFF2F2F2).copy(alpha = 0.8f),
    onSurfaceVariantSummary = Color(0xFFA6A6A6),
    disabledOnSurface = Color(0xFFA6A6A6).copy(alpha = 0.5f),
    surfaceContainer = Color(0xFF242424),
    onSurfaceContainer = Color(0xFFF2F2F2),
    onSurfaceContainerVariant = Color(0xFFA6A6A6),
    surfaceContainerHigh = Color(0xFF242424),
    onSurfaceContainerHigh = Color(0xFFF2F2F2),
    surfaceContainerHighest = Color(0xFF2D2D2D),
    onSurfaceContainerHighest = Color(0xFFF2F2F2),
    outline = Color(0xFF404040),
    dividerLine = Color(0xFF393939),
)

/** Material 控件与 Miuix 共用中性色，避免独立页面沿用旧色板。 */
fun appMaterialColors(dark: Boolean, brand: Color, brandDeep: Color): androidx.compose.material3.ColorScheme {
    val colors = if (dark) hyperDarkColors(brand, brandDeep) else hyperLightColors(brand)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = colors.primary,
        error = colors.primary,
        onError = colors.onPrimary,
        background = colors.background,
        onBackground = colors.onBackground,
        surface = colors.surface,
        onSurface = colors.onSurface,
        surfaceVariant = colors.surfaceVariant,
        onSurfaceVariant = colors.onBackgroundVariant,
        surfaceContainer = colors.surfaceContainer,
        surfaceContainerHigh = colors.surfaceContainerHigh,
        surfaceContainerHighest = colors.surfaceContainerHighest,
        outline = colors.outline,
        outlineVariant = colors.dividerLine,
    )
}
