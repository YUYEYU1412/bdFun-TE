package com.aritxonly.bdfun

import com.aritxonly.teakui.icons.AdaptiveTeakUIIcons.Companion.current as teakIcons
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.core.model.video.VideoItem
import com.aritxonly.bdfun.feature.settings.presentation.SettingsBindings
import com.aritxonly.bdfun.ui.BackgroundPlayDisc
import com.aritxonly.teakui.interaction.blockTouches
import com.aritxonly.teakui.systemMaterial
import com.aritxonly.teakui.material.TeakGlassIconButton
import com.aritxonly.teakui.navigation.TeakFloatingTabBarDefaults
import com.aritxonly.teakui.AdaptiveDockItem

internal val MainWideNavigationEdgePadding = 20.dp

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.MainWideNavigation(
    settings: SettingsBindings, tabItems: List<AdaptiveDockItem>, selectedKey: String,
    onBarItem: (AdaptiveDockItem) -> Unit, onBarDrag: (AdaptiveDockItem) -> Unit,
    visual: MainBottomNavigationVisual,
    onSearch: () -> Unit, onOpenVideo: (VideoItem) -> Unit,
) {
    // 与竖屏及 Megurine TE 一致：临界阻尼，固定尺寸 + 缩放/渐隐/模糊收放。
    val searchPresence by animateFloatAsState(
        targetValue = if (selectedKey == "home" || selectedKey == "dynamics") 1f else 0f,
        animationSpec = DockPresenceSpring,
        label = "wideDockSearchPresence",
    )
    val buttonSize = TeakFloatingTabBarDefaults.CurrentHeight
    Row(
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .padding(MainWideNavigationEdgePadding)
            .graphicsLayer { alpha = visual.tabBarAlpha }.blockTouches(visual.tabBarCovered),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            com.aritxonly.teakui.LocalAdaptiveDockHeight provides TeakFloatingTabBarDefaults.CurrentHeight,
        ) {
            com.aritxonly.teakui.AdaptiveDock(tabItems, selectedKey,
                { key -> tabItems.firstOrNull { it.key == key }?.let(onBarItem) },
                onDragSelect = { key -> tabItems.firstOrNull { it.key == key }?.let(onBarDrag) },
                modifier = Modifier.widthIn(max = TeakFloatingTabBarDefaults.MaximumWidth)
                    .homePortraitHold(tabItems.size, enabled = !visual.tabBarCovered),
                selectedColor = visual.barSelectedColor)
        }
        Spacer(Modifier.weight(1f))
        Box(contentAlignment = Alignment.Center) {
            if (searchPresence > DockMotion.Threshold) {
                TeakGlassIconButton(
                    onClick = onSearch,
                    size = buttonSize,
                    modifier = Modifier
                        .dockPresenceLayer { searchPresence }
                        .systemMaterial(interactive = true)
                        .blockTouches(searchPresence < 0.5f),
                ) {
                    androidx.compose.material3.Icon(teakIcons.Search, contentDescription = "搜索",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(TeakFloatingTabBarDefaults.DetachedIconSize))
                }
            }
            if (visual.discWide) {
                BackgroundPlayDisc(
                    settings = settings, dependencies = AppGraph.discDependencies,
                    modifier = Modifier.graphicsLayer {
                        alpha = visual.discSlot
                        translationX = (1f - visual.discSlot) * 70.dp.toPx()
                        translationY = -(TeakFloatingTabBarDefaults.Height + 8.dp).toPx()
                    },
                    size = TeakFloatingTabBarDefaults.Height,
                ) { onOpenVideo(it) }
            }
        }
    }
}
