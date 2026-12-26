package com.aritxonly.bdfun.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.aritxonly.bdfun.BuildConfig
import com.aritxonly.bdfun.core.model.settings.Setting
import com.aritxonly.teakui.settings.TeakSettingsActionRow
import com.aritxonly.teakui.settings.TeakSettingsValueRow

/** 索引仅选择已注册动作，不能注入 Intent、URL 或执行代码。 */
@Composable
internal fun IndexedActionComponent(entry: Setting, runtime: SettingsPageRuntime) {
    when (entry.prefName) {
        "version" -> TeakSettingsValueRow(entry.title, BuildConfig.VERSION_NAME)
        "version_snapshot" -> TeakSettingsValueRow(entry.title, BuildConfig.SOURCE_REVISION)
        "build_time" -> TeakSettingsValueRow(entry.title, BuildConfig.BUILD_TIME)
        "wallpaper_pick" -> TeakSettingsActionRow(entry.title,
            trailing = if (runtime.settings.splashWallpaper.isBlank()) "未设置" else "已设置",
            onClick = runtime.onPickWallpaper)
        "wallpaper_clear" -> TeakSettingsActionRow(entry.title) {
            runtime.settings.splashWallpaper = ""
            runtime.navigation.onNotify("已清除开屏壁纸")
        }
        "logout" -> TeakSettingsActionRow(entry.title, color = Color(0xFFE5484D), onClick = runtime.navigation.onLogout)
        "scroll_top_pages_entry", "home_channels_entry", "dynamic_tabs_entry", "mine_layout_entry" -> {
            val destination = when (entry.prefName) {
                "scroll_top_pages_entry" -> SettingsDestination.ScrollTopPages
                "home_channels_entry" -> SettingsDestination.HomeChannels
                "dynamic_tabs_entry" -> SettingsDestination.DynamicTabs
                else -> SettingsDestination.MineLayout
            }
            com.aritxonly.teakui.settings.TeakNavigationPreference(
                title = entry.title,
                onClick = { runtime.navigation.onAbout(destination) },
            )
        }
        "sponsor_block_entry" -> {
            // 入口行显示当前模式，完整设置收进独立二级页（对齐 PiliPlus 的「空降助手 · 点击配置」）。
            val mode = when (runtime.settings.sponsorSkipMode.coerceIn(0, 2)) {
                0 -> "关闭"
                2 -> "自动跳过"
                else -> "提示"
            }
            com.aritxonly.teakui.settings.TeakNavigationPreference(
                title = entry.title,
                summary = "当前：$mode · ${entry.subtitle.orEmpty()}",
                modifier = Modifier.animateContentSize(animationSpec = com.aritxonly.bdfun.design.Motion.spring<androidx.compose.ui.unit.IntSize>(dampingRatio = 0.86f, stiffness = 380f)),
                onClick = { runtime.navigation.onAbout(SettingsDestination.SponsorBlock) },
            )
        }
        else -> SettingsDestinationAction(entry, runtime)
    }
}

@Composable
private fun SettingsDestinationAction(entry: Setting, runtime: SettingsPageRuntime) {
    val destination = when (entry.prefName) {
        "discussion" -> SettingsDestination.Discussion
        "qq_group" -> SettingsDestination.QqGroup
        "help" -> SettingsDestination.Help
        "onboarding" -> SettingsDestination.Onboarding
        "credits" -> SettingsDestination.Credits
        "project" -> SettingsDestination.Project
        "live_preview" -> SettingsDestination.LivePreview
        "logs" -> SettingsDestination.Logs
        else -> return
    }
    TeakSettingsActionRow(entry.title, trailing = when (entry.prefName) {
        "discussion" -> "Telegram 群"
        "qq_group" -> "QQ 群"
        "live_preview", "logs" -> "调试"
        else -> ""
    }) { runtime.navigation.onAbout(destination) }
}
