package com.aritxonly.bdfun.feature.settings.presentation

import androidx.compose.runtime.Composable
import com.aritxonly.teakui.ThemeMode

/** bdFun TE 定制版：底层始终使用 MIUIX（Hyper）主题，不再跟随设备或云控切换其他设计风格。 */
internal val SettingsBindings.designThemeMode: ThemeMode
    @Composable get() = ThemeMode.Hyper
