package com.aritxonly.bdfun

import com.aritxonly.teakui.chrome.isWideFoldTopBar

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.aritxonly.teakui.navigation.TeakFloatingTabBarDefaults
import com.aritxonly.teakui.AdaptiveDockItem
import com.aritxonly.bdfun.feature.settings.presentation.SettingsBindings
import com.aritxonly.teakui.interaction.blockTouches

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.MainFloatingNavigation(
    settings: SettingsBindings, tabItems: List<AdaptiveDockItem>, selectedKey: String,
    onBarItem: (AdaptiveDockItem) -> Unit, onBarDrag: (AdaptiveDockItem) -> Unit,
    visual: MainBottomNavigationVisual, onBottomSearch: () -> Unit,
    onOpenVideo: (com.aritxonly.bdfun.core.model.video.VideoItem) -> Unit,
) {

    val wideFold = isWideFoldTopBar()
    val bottomDockInset = com.aritxonly.bdfun.ui.rememberBottomDockInset()
    // 与 Megurine TE 一致：临界阻尼弹簧驱动同一份 presence，
    // 槽位宽度固定，搜索键靠缩放/透明度/模糊收放，避免逐帧布局跳变。
    val searchPresence by animateFloatAsState(
        targetValue = if (selectedKey == "home" || selectedKey == "dynamics") 1f else 0f,
        animationSpec = DockPresenceSpring,
        label = "dockSearchPresence",
    )
    val slotPresence = maxOf(searchPresence, visual.discSlot)
    // 槽宽与 Dock 总宽同步收缩，胶囊本身宽度恒定，不会先被挤窄再弹回。
    val actionWidth = TeakFloatingTabBarDefaults.CurrentHeight * slotPresence
    val actionSpan = TeakFloatingTabBarDefaults.CurrentHeight + TeakFloatingTabBarDefaults.DetachedSpacing
    val collapsedSpacing = TeakFloatingTabBarDefaults.DetachedSpacing * (1f - slotPresence)
    val maximumDockWidth = TeakFloatingTabBarDefaults.maximumDockWidth(tabItems.size) +
        TeakFloatingTabBarDefaults.DetachedSpacing + actionWidth +
        TeakFloatingTabBarDefaults.DockHorizontalPadding * 2
    // 持续保留槽位、无组合突变；两处偏移抵消收起后残留的固定间距，让「我的」页精确居中。
    val dockCenterOffset = collapsedSpacing / 2f
    // 量化长按判定 accessory，避免动画每帧重建 pointerInput 造成触摸卡顿。
    val holdAccessory = if (slotPresence > 0.5f) actionSpan else 0.dp
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .graphicsLayer { alpha = visual.tabBarAlpha }
            .blockTouches(visual.tabBarCovered)
            .padding(
                start = if (wideFold) 12.dp else 16.dp,
                top = 12.dp,
                end = if (wideFold) 12.dp else 16.dp,
                bottom = bottomDockInset,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            com.aritxonly.teakui.LocalAdaptiveDockHeight provides TeakFloatingTabBarDefaults.CurrentHeight,
        ) {
            com.aritxonly.teakui.AdaptiveDock(
                items = tabItems, selectedKey = selectedKey,
                onSelect = { key -> tabItems.firstOrNull { it.key == key }?.let(onBarItem) },
                onDragSelect = { key -> tabItems.firstOrNull { it.key == key }?.let(onBarDrag) },
                modifier = Modifier.wrapContentWidth().widthIn(max = maximumDockWidth).fillMaxWidth()
                    .padding(horizontal = TeakFloatingTabBarDefaults.DockHorizontalPadding)
                    .homePortraitHold(tabItems.size, holdAccessory, !visual.tabBarCovered)
                    .offset(x = dockCenterOffset),
                selectedColor = visual.barSelectedColor,
                action = {
                    Box(
                        modifier = Modifier.width(actionWidth)
                            .offset(x = -collapsedSpacing)
                            .blockTouches(searchPresence < 0.5f),
                        contentAlignment = Alignment.Center,
                    ) {
                        MainDockStack(settings, visual, onBottomSearch, onOpenVideo) { searchPresence }
                    }
                },
            )
        }
    }
}
