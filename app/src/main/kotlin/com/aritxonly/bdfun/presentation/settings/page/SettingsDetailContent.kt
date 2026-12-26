package com.aritxonly.bdfun.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.core.domain.DynamicFeedTab
import com.aritxonly.bdfun.core.domain.DynamicTabPolicy
import com.aritxonly.bdfun.core.domain.HomeChannelPolicy
import com.aritxonly.bdfun.core.model.home.HomeChannel
import com.aritxonly.bdfun.core.model.settings.MineSection
import com.aritxonly.bdfun.core.model.settings.scrollTopPageEntries
import com.aritxonly.teakui.chrome.TeakLargeTitle
import com.aritxonly.teakui.chrome.TrackTeakPageScroll
import com.aritxonly.teakui.settings.TeakSettingsGroupCard
import com.aritxonly.teakui.settings.TeakSettingsSwitchRow

internal val settingsEmbeddedDestinations = setOf(
    SettingsDestination.Update, SettingsDestination.Help,
    SettingsDestination.Credits, SettingsDestination.ScrollTopPages,
    SettingsDestination.HomeChannels, SettingsDestination.DynamicTabs, SettingsDestination.MineLayout,
    SettingsDestination.SponsorBlock,
)

internal fun settingsDetailTitle(destination: SettingsDestination): String = when (destination) {
    SettingsDestination.Update -> "检查更新"
    SettingsDestination.Help -> "帮助中心"
    SettingsDestination.Credits -> "引用"
    SettingsDestination.ScrollTopPages -> "回到顶部控件显示页面"
    SettingsDestination.HomeChannels -> "首页频道"
    SettingsDestination.DynamicTabs -> "动态类型"
    SettingsDestination.MineLayout -> "我的页板块"
    SettingsDestination.SponsorBlock -> "空降助手"
    else -> error("不是内嵌设置页面")
}

@Composable
internal fun SettingsDetailContent(destination: SettingsDestination, onBack: () -> Unit, runtime: SettingsPageRuntime) {
    when (destination) {
        SettingsDestination.Update -> com.aritxonly.bdfun.UpdateScreenRoute()
        SettingsDestination.Help -> HelpScreen()
        SettingsDestination.Credits -> CreditsScreen()
        SettingsDestination.ScrollTopPages -> ScrollTopPagesContent(runtime)
        SettingsDestination.HomeChannels -> HomeChannelsManager(runtime)
        SettingsDestination.DynamicTabs -> DynamicTabsManager(runtime)
        SettingsDestination.MineLayout -> MineLayoutManager(runtime)
        SettingsDestination.SponsorBlock -> SponsorBlockSettingsContent(runtime)
        else -> error("不是内嵌设置页面")
    }
}

/** 「回到顶部控件显示页面」二级子页：把原本平铺在外观页里的适用场景开关收进来。 */
@Composable
private fun ScrollTopPagesContent(runtime: SettingsPageRuntime) {
    val list = rememberLazyListState()
    TrackTeakPageScroll(list)
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = settingsListPadding()) {
        item { TeakLargeTitle("回到顶部控件显示页面") }
        item {
            TeakSettingsGroupCard("显示页面") {
                scrollTopPageEntries.forEach { (page, label) ->
                    item(page) {
                        TeakSettingsSwitchRow(label,
                            checked = runtime.settings.isScrollTopPageEnabled(page),
                            onCheckedChange = { runtime.settings.setScrollTopPageEnabled(page, it) })
                    }
                }
            }
        }
        item { Spacer(Modifier.height(1.dp)) }
    }
}

/** 首页频道：显示与顺序统一在「应用顺序管理」风格的二级页里管理。 */
@Composable
private fun HomeChannelsManager(runtime: SettingsPageRuntime) {
    val settings = runtime.settings
    val order = HomeChannelPolicy.normalizeOrder(settings.homeChannelOrder)
    val enabled = HomeChannelPolicy.normalize(settings.homeChannels)
    val items = HomeChannel.entries.map {
        DisplayOrderItem(it.key, it.title, canHide = it != HomeChannel.Recommend)
    }
    DisplayOrderManager(
        title = "首页频道",
        items = items,
        visibleOrder = order.filter { it in enabled },
        hiddenOrder = order.filterNot { it in enabled },
        onSetEnabled = { key, show ->
            settings.homeChannels = if (show) settings.homeChannels + key else settings.homeChannels - key
        },
        onReorder = { settings.homeChannelOrder = it },
    )
}

/** 动态类型：「全部」始终开启，其余可隐藏并拖动排序。 */
@Composable
private fun DynamicTabsManager(runtime: SettingsPageRuntime) {
    val settings = runtime.settings
    val order = DynamicTabPolicy.normalizeOrder(settings.dynamicFeedTabOrder)
    val enabled = DynamicTabPolicy.normalize(settings.dynamicFeedTabs)
    val items = DynamicFeedTab.entries.map {
        DisplayOrderItem(it.key, it.title, canHide = it != DynamicFeedTab.All)
    }
    DisplayOrderManager(
        title = "动态类型",
        items = items,
        visibleOrder = order.filter { it in enabled },
        hiddenOrder = order.filterNot { it in enabled },
        onSetEnabled = { key, show ->
            settings.dynamicFeedTabs = if (show) settings.dynamicFeedTabs + key else settings.dynamicFeedTabs - key
        },
        onReorder = { settings.dynamicFeedTabOrder = it },
    )
}

/** 我的页板块：常用功能不可隐藏，其余板块可显示/隐藏并拖动排序。 */
@Composable
internal fun MineLayoutManager(runtime: SettingsPageRuntime, modifier: Modifier = Modifier) {
    val layout by runtime.mineLayout.state.collectAsState()
    val settings = runtime.settings
    val enabled = layout.visibleSections(settings.sentHistoryEntry).map { it.key }.toSet()
    val order = (layout.order + MineSection.entries).distinct().map { it.key }
    val items = listOf(
        DisplayOrderItem(MineSection.Shortcuts.key, "常用功能", canHide = false),
        DisplayOrderItem(MineSection.History.key, "历史记录", canHide = true),
        DisplayOrderItem(MineSection.Favorites.key, "我的收藏", canHide = true),
        DisplayOrderItem(MineSection.WatchLater.key, "稍后再看", canHide = true),
        DisplayOrderItem(MineSection.Sent.key, "我的评论与弹幕", canHide = true),
    )
    DisplayOrderManager(
        title = "我的页",
        items = items,
        visibleOrder = order.filter { it in enabled },
        hiddenOrder = order.filterNot { it in enabled },
        onSetEnabled = { key, show ->
            when (key) {
                MineSection.History.key -> runtime.mineLayout.setHistory(show)
                MineSection.Favorites.key -> runtime.mineLayout.setFavorites(show)
                MineSection.WatchLater.key -> runtime.mineLayout.setWatchLater(show)
                MineSection.Sent.key -> settings.sentHistoryEntry = show
            }
        },
        onReorder = { keys ->
            runtime.mineLayout.setOrder(keys.mapNotNull { key -> MineSection.entries.firstOrNull { it.key == key } })
        },
        modifier = modifier,
    )
}
