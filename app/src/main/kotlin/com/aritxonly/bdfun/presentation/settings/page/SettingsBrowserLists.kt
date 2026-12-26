package com.aritxonly.bdfun.ui

import com.aritxonly.teakui.theme.TeakUiStyle

import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.core.model.settings.*
import com.aritxonly.bdfun.feature.settings.application.*
import com.aritxonly.teakui.chrome.*
import com.aritxonly.teakui.teakPinnedTitleBarHeight
import top.yukonga.miuix.kmp.basic.Text
import com.aritxonly.teakui.settings.TeakSettingsGroupCard
import com.aritxonly.teakui.settings.TeakNavigationPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class SettingsBrowserSession(
    val browser: SettingsBrowserStateHolder,
    val navigation: SettingsBrowserState,
    val selected: SettingsCategory?,
    val wide: Boolean,
    val categories: List<SettingsCategory>,
    val footers: List<SettingsCategory> = emptyList(),
    val seperation: List<SettingsSeperation> = emptyList(),
)

@Composable
internal fun SettingsCategoryList(session: SettingsBrowserSession, modifier: Modifier, runtime: SettingsPageRuntime) {
    val list = rememberLazyListState()
    val chrome = LocalTeakPageScrollState.current
    // 卡片自身在非经典样式下带12dp顶距，补足到16dp，避免叠成28dp。
    val cardGap = if (TeakUiStyle.isClassic) 16.dp else 4.dp
    if (!session.navigation.searching) TrackTeakPageScroll(list, chrome)
    LazyColumn(modifier, state = list, contentPadding = settingsListPadding()) {
        item { TeakLargeTitle("设置", pageState = chrome) }
        session.seperation.forEach { group ->
            val entries = group.entries.mapNotNull { entry ->
                session.categories.firstOrNull { it.route == entry.route }?.let { entry to it }
            }
            if (entries.isNotEmpty()) item(key = group.id) {
                if (group != session.seperation.first()) Spacer(Modifier.height(cardGap))
                TeakSettingsGroupCard {
                    entries.forEach { (entry, category) ->
                        item(category.route) {
                            val selected = session.wide && session.selected?.route == category.route
                            TeakNavigationPreference(title = category.name, selected = selected, startAction = { SettingsCategoryIcon(entry) },
                                onClick = { session.browser.open(category.route) })
                        }
                    }
                }
            }
        }
        session.footers.forEach { footer ->
            item(key = footer.route) {
                Spacer(Modifier.height(cardGap))
                TeakSettingsGroupCard {
                    footer.groups.flatMap { it.settings }.forEach { setting ->
                        item(setting.prefName) { IndexedActionComponent(setting, runtime) }
                    }
                }
            }
        }
        if (session.categories.isEmpty()) item { Text("暂无设置", Modifier.padding(24.dp)) }
        item(key = "settings-bounce-tail") { Spacer(Modifier.height(1.dp)) }
    }
}

@Composable
internal fun SettingsCategoryContent(session: SettingsBrowserSession, values: Map<String, SettingValue>,
    runtime: SettingsPageRuntime, controller: IndexedSettingsStateHolder, modifier: Modifier) {
    val category = session.selected ?: return
    val list = key(category.route) { rememberLazyListState() }
    val fullBleed = category.layout == "about" || category.layout == "backup" || category.layout == "account" || category.route == "settings/update"
    if (!fullBleed && !session.navigation.searching) TrackTeakPageScroll(list)
    LaunchedEffect(category.route, session.navigation.highlight) {
        val key = session.navigation.highlight ?: return@LaunchedEffect
        val group = category.groups.indexOfFirst { g -> g.settings.any { it.prefName == key } }
        if (group >= 0) list.animateScrollToItem(group + 1)
    }
    if (category.layout == "about") {
        SettingsAboutContent(session, values, runtime, controller, modifier)
        return
    }
    if (category.layout == "backup") {
        SettingsBackupContent(session, runtime, modifier)
        return
    }
    if (category.layout == "account") {
        SettingsAccountContent(session, runtime, modifier)
        return
    }
    if (category.route == "settings/update") {
        com.aritxonly.bdfun.UpdateScreenRoute()
        return
    }
    // 「我的页」点进去直接是板块显示与顺序管理页，不再多套一层二级菜单。
    if (category.route == "settings/mine") {
        MineLayoutManager(runtime, modifier)
        return
    }
    LazyColumn(modifier, state = list, contentPadding = settingsListPadding()) {
        item { TeakLargeTitle(category.name) }
        items(category.groups) { group -> SettingsIndexedGroup(group, session, values, runtime, controller) }
    }
}

@Composable
internal fun SettingsSearchResults(session: SettingsBrowserSession, hits: List<SettingsSearchHit>, modifier: Modifier, runtime: SettingsPageRuntime) {
    val list = rememberLazyListState()
    if (session.navigation.searching) TrackTeakPageScroll(list)
    val query = session.navigation.query
    val background = MiuixTheme.colorScheme.surface
    // 搜索页没有标题：空态（还没输入 / 没搜到）直接放在屏幕中间，
    // 不再用「搜索设置」占一个大标题的位置，顶栏只留返回键。
    if (query.isBlank() || hits.isEmpty()) {
        Box(modifier.fillMaxSize().imePadding().background(background), contentAlignment = Alignment.Center) {
            Text(
                if (query.isBlank()) "搜索名称、说明或关键词" else "没有找到相关设置",
                Modifier.padding(horizontal = 24.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        return
    }
    val insets = settingsListPadding()
    LazyColumn(
        modifier.fillMaxSize().imePadding().background(background),
        state = list,
        // 没有大标题了，列表从顶栏下面开始；否则第一条结果会被返回键压住。
        contentPadding = PaddingValues(
            start = insets.calculateLeftPadding(LocalLayoutDirection.current),
            end = insets.calculateRightPadding(LocalLayoutDirection.current),
            top = insets.calculateTopPadding() + teakPinnedTitleBarHeight(TeakChromeDefaults.TopBarHeight) - TeakChromeDefaults.ContentTopPadding,
            bottom = insets.calculateBottomPadding(),
        ),
    ) {
        items(hits, key = { it.setting.prefName }) { hit ->
            TeakSettingsGroupCard {
                item(hit.setting.prefName) {
                    if (hit.category.layout == "root_footer" || hit.setting.prefName == "scroll_top_pages_entry") {
                        IndexedActionComponent(hit.setting, runtime)
                    } else TeakNavigationPreference(title = hit.setting.title, summary = "${hit.category.name} · ${hit.group.title}",
                        onClick = { session.browser.open(hit.category.route, hit.setting.prefName) })
                }
            }
        }
    }
}

@Composable
internal fun settingsListPadding(): PaddingValues {
    // 对齐 Megurine / MIUIX 设置页：左右 12.dp 边距，卡片间距 12.dp。
    val horizontal = 12.dp
    return PaddingValues(start = horizontal, end = horizontal,
        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + TeakChromeDefaults.ContentTopPadding,
        bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 100.dp)
}

@Composable
internal fun SettingsIndexedGroup(group: SettingsGroup, session: SettingsBrowserSession, values: Map<String, SettingValue>,
    runtime: SettingsPageRuntime, controller: IndexedSettingsStateHolder, containerAlpha: Float = 1f, topSpacing: Dp = Dp.Unspecified) {
    TeakSettingsGroupCard(group.title, containerAlpha = containerAlpha, topSpacing = topSpacing) {
        group.settings.forEach { setting ->
            val highlight = session.navigation.highlight == setting.prefName
            item(setting.prefName) {
                IndexedSettingHighlight(highlight) {
                    IndexedSettingComponent(setting, values[setting.prefName], runtime, controller)
                }
            }
        }
    }
}

@Composable
private fun IndexedSettingHighlight(highlight: Boolean, scrollTo: Boolean = highlight, content: @Composable () -> Unit) {
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(scrollTo) { if (scrollTo) { withFrameNanos { }; requester.bringIntoView() } }
    Column(Modifier.bringIntoViewRequester(requester).then(
        if (highlight) Modifier.background(MiuixTheme.colorScheme.primary.copy(alpha = .1f)) else Modifier)) {
        content()
    }
}
