/*
 * 「数据与备份」独立页（原关于页里的「数据与备份」分区提到一级入口）：
 * 与关于页同一套极光背景 + 玻璃卡片，页面只放导入/导出登录信息、设置与所有数据，以及使用说明。
 */
package com.aritxonly.bdfun.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.teakui.chrome.TeakChromeDefaults
import com.aritxonly.teakui.chrome.TrackTeakPageScroll
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SettingsBackupContent(
    session: SettingsBrowserSession,
    runtime: SettingsPageRuntime,
    modifier: Modifier,
) {
    val horizontalPadding = if (session.wide) 24.dp else 16.dp
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + TeakChromeDefaults.ContentTopPadding
    val auroraBackdrop = rememberLayerBackdrop()
    val listState = rememberLazyListState()
    if (!session.navigation.searching) TrackTeakPageScroll(listState)
    Box(modifier) {
        Box(Modifier.matchParentSize().layerBackdrop(auroraBackdrop)) {
            SettingsAboutAuroraBackground(Modifier.fillMaxSize(), runtime.settings.animationsEnabled)
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = topInset, bottom = bottomAboutPadding()),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "backup-title") {
                Text(
                    text = "数据与备份",
                    color = MiuixTheme.colorScheme.onBackground,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .padding(horizontal = horizontalPadding)
                        .padding(top = 8.dp, bottom = 12.dp),
                )
            }
            item(key = "backup-section") {
                AboutBackupSection(auroraBackdrop, horizontalPadding)
            }
            item(key = "backup-notice") {
                Spacer(Modifier.height(12.dp))
                AboutBackupNotice(auroraBackdrop, horizontalPadding)
            }
        }
    }
}
