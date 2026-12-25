package com.aritxonly.bdfun.ui

import com.aritxonly.teakui.icons.TeakIcons
import com.aritxonly.teakui.chrome.TeakChromeDefaults
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import com.aritxonly.teakui.LocalTeakThemeMode
import com.aritxonly.teakui.ThemeMode
import com.aritxonly.teakui.chrome.teakGlassGlyphColor
import com.aritxonly.teakui.chrome.teakOriginChromeFeedback
import com.aritxonly.teakui.chrome.LocalTopBarButtonMaterialProgress
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.aritxonly.teakui.TeakActionTopBar
import com.aritxonly.teakui.material.TeakGlassIconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun MineTopAppBar(showSettings: Boolean, onSettings: () -> Unit) {
    val glyphColor = if (LocalTeakThemeMode.current == ThemeMode.Origin) teakGlassGlyphColor() else MiuixTheme.colorScheme.primary
    val haptics = rememberTeakHaptics()
    TeakActionTopBar {
        // 我的页顶栏不随滚动出现模糊带，但设置按钮的玻璃圆圈始终按满材质显示。
        CompositionLocalProvider(LocalTopBarButtonMaterialProgress provides remember { mutableStateOf(1f) }) {
            // 只由采样层外的 MainMineChrome 调用，避免玻璃回读包含自身的主壳背景。
            if (showSettings) {
                if (com.aritxonly.teakui.theme.TeakUiStyle.isClassic) {
                    // 经典样式：顶栏只保留图标，不加圆底。
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.size(TeakChromeDefaults.currentTopBarButtonSize)
                            .teakOriginChromeFeedback()
                            .clickable(interactionSource = null, indication = null) {
                                haptics.tap(); onSettings()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(TeakIcons.Settings, "设置", tint = glyphColor,
                            modifier = Modifier.size(TeakChromeDefaults.currentTopBarIconSize))
                    }
                } else {
                    // 与设置页右上角搜索按钮使用完全相同的 Control 玻璃配方。
                    TeakGlassIconButton(topBarTool = true, onClick = { haptics.tap(); onSettings() },
                        size = TeakChromeDefaults.currentTopBarButtonSize) {
                        Icon(TeakIcons.Settings, "设置", tint = MiuixTheme.colorScheme.onSurfaceContainer,
                            modifier = Modifier.size(TeakChromeDefaults.currentTopBarIconSize))
                    }
                }
            }
        }
    }
}
