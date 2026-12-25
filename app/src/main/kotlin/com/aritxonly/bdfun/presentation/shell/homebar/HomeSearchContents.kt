package com.aritxonly.bdfun.ui

import com.aritxonly.teakui.icons.AdaptiveTeakUIIcons.Companion.current as teakIcons


import com.aritxonly.teakui.chrome.TeakChromeDefaults
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.aritxonly.teakui.LocalTeakThemeMode
import com.aritxonly.teakui.ThemeMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.theme.MiuixTheme


@Composable
internal fun androidx.compose.foundation.layout.BoxScope.HomeSearchContents(search: HomeTopBarSearch,
    actions: HomeTopBarActions, material: HomeTopBarMaterial) {
    val searchActive = search.active
    val searchResultsVisible = search.resultsVisible
    val searchInteraction = material.searchInteraction
    val onOpenSearchPage = actions.onOpenSearchPage
    Row(
        // 对齐 MIUIX SearchBarDefaults：16dp 起始内边距、22dp 图标、8dp 图标文字间距、
        // body1（16sp）提示文字；右侧清空按钮与顶栏按钮等宽。
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = if (searchActive) TeakChromeDefaults.currentTopBarButtonSize else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = teakIcons.Search,
            contentDescription = "搜索",
            tint = MiuixTheme.colorScheme.onBackgroundVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(8.dp))
        if (searchActive) {
            HomeSearchEditor(search, actions)
        } else {
            Text(
                text = "搜索视频、UP 主",
                color = MiuixTheme.colorScheme.onBackgroundVariant,
                fontSize = 16.sp,
                maxLines = 1,
            )
        }
    }
    if (searchActive && searchResultsVisible) {
        Box(Modifier.matchParentSize().padding(end = TeakChromeDefaults.currentTopBarButtonSize).clickable(
            interactionSource = searchInteraction, indication = null, onClick = onOpenSearchPage,
        ))
    }
    if (searchActive && search.query.isNotEmpty()) {
        val button = Modifier.align(Alignment.CenterEnd).size(TeakChromeDefaults.currentTopBarButtonSize)
        val glyph: @Composable () -> Unit = {
            Icon(teakIcons.SearchCleanup, "清空搜索", tint = MiuixTheme.colorScheme.onBackgroundVariant,
                modifier = Modifier.size(TeakChromeDefaults.currentTopBarIconSize))
        }
        if (LocalTeakThemeMode.current == ThemeMode.Origin) {
            Box(button.clickable(interactionSource = null, indication = null, role = Role.Button, onClick = actions.onClearQuery),
                contentAlignment = Alignment.Center) { glyph() }
        } else {
            androidx.compose.material3.IconButton(onClick = actions.onClearQuery, modifier = button, content = glyph)
        }
    }
}
