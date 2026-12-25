package com.aritxonly.bdfun.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.aritxonly.teakui.chrome.TeakChromeDefaults
import com.aritxonly.teakui.chrome.topBarMaterialAlphaProvider
import com.aritxonly.teakui.material.TeakGlassDefaults
import com.aritxonly.teakui.material.TeakGlassSurface
import com.aritxonly.teakui.systemMaterial

/**
 * 首页搜索栏：与设置页搜索栏（HyperSearchDock）使用同一默认圆角和玻璃配方，
 * 高度与返回键玻璃圆面直径一致，并排时上下边对齐。
 * 对齐小米官方顶栏：静止在顶部是平铺灰底胶囊（搜索框始终可见），上滑后按顶栏滚动进度
 * 交叉淡出平铺底、渐显玻璃与阴影，与左侧返回圆圈同步。
 * 首页顶栏身处 backdrop 采集层内，因此复用宿主 backdrop，只补 systemMaterial 阴影标记。
 */
@Composable
internal fun RowScope.HomeSearchSurface(search: HomeTopBarSearch,
    actions: HomeTopBarActions, material: HomeTopBarMaterial) {
    val wide = material.wide
    val searchWidth = material.searchWidth
    val searchActive = search.active
    val searchInteraction = material.searchInteraction
    val onSearch = actions.onSearch
    val recipe = material.recipe
    val backdrop = material.backdrop
    val searchHeight = TeakChromeDefaults.currentTopBarButtonSize
    TeakGlassSurface(
        modifier = Modifier
            .then(if (wide) Modifier.width(searchWidth) else Modifier.weight(1f))
            .height(searchHeight)
            // 与返回圆圈走同一套 systemMaterialShadow，保证亮边和柔和投影一致。
            .systemMaterial()
            .then(
                if (!searchActive) Modifier.clickable(
                    interactionSource = searchInteraction,
                    indication = null,
                    onClick = onSearch,
                ) else Modifier,
            ),
        shape = TeakGlassDefaults.Shape,
        neutralChrome = true,
        // 平铺底始终垫着，保证搜索框在顶部静止时也完整可见；上滑后与玻璃交叉淡出。
        flatBackgroundAlpha = 1f,
        materialAlpha = 1f,
        // 与返回键共用顶栏滚动进度，静止平铺、上滑渐显玻璃。
        materialAlphaProvider = topBarMaterialAlphaProvider(),
        recipe = recipe,
        backdrop = backdrop,
        contentAlignment = Alignment.CenterStart,
    ) {
        HomeSearchContents(search, actions, material)
    }
}
