package com.aritxonly.bdfun

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.aritxonly.teakui.AdaptiveDockItem
import com.aritxonly.bdfun.feature.settings.presentation.SettingsBindings
import com.aritxonly.bdfun.core.model.video.VideoItem

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.MainBottomNavigation(
    settings: SettingsBindings, dark: Boolean, wideNavigation: Boolean, searchVisible: Boolean,
    tabItems: List<AdaptiveDockItem>, selectedKey: String,
    onBarItem: (AdaptiveDockItem) -> Unit, onBarDrag: (AdaptiveDockItem) -> Unit,
    onSearch: () -> Unit, onOpenVideo: (VideoItem) -> Unit,
    onBottomSearch: () -> Unit,
) {
    val visual = rememberMainBottomNavigationVisual(settings, dark, wideNavigation, searchVisible, tabItems.size)
    if (visual.tabBarAlpha > 0.01f) {
        MainBottomNavigationShade(wideNavigation, visual.tabBarAlpha)
        if (wideNavigation) {
            MainWideNavigation(settings, tabItems, selectedKey, onBarItem, onBarDrag, visual, onSearch, onOpenVideo)
        } else {
            MainFloatingNavigation(settings, tabItems, selectedKey, onBarItem, onBarDrag, visual, onBottomSearch, onOpenVideo)
        }
    }
}
