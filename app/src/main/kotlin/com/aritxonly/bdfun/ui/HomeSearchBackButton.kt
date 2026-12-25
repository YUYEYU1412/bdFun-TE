package com.aritxonly.bdfun.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aritxonly.teakui.chrome.TeakChromeDefaults
import com.aritxonly.teakui.chrome.teakGlassGlyphColor
import com.aritxonly.teakui.chrome.topBarMaterialAlphaProvider
import com.aritxonly.teakui.icons.teakBackIcon
import com.aritxonly.teakui.material.LocalTeakBackdrop
import com.aritxonly.teakui.material.LocalTeakMaterialSpec
import com.aritxonly.teakui.material.TeakGlassRecipes
import com.aritxonly.teakui.material.TeakGlassSurface
import com.aritxonly.teakui.systemMaterial
import top.yukonga.miuix.kmp.basic.Icon

/**
 * 搜索页专属返回圆圈：只与相邻的 [HomeSearchSurface] 绑定，共用同一套
 * backdrop、玻璃配方、平铺底与顶栏滚动进度；不再走全局返回键的滚动门控。
 *
 * 直径与搜索栏高度一致，静止时同为平铺白底，上滑后同步渐显玻璃与阴影。
 */
@Composable
internal fun HomeSearchBackButton(onClick: () -> Unit) {
    val size = TeakChromeDefaults.currentTopBarButtonSize
    val advancedMaterial = LocalTeakMaterialSpec.current
    val recipe = TeakGlassRecipes.floatingNavigation(advancedMaterial.fineTuning)
    val backdrop = LocalTeakBackdrop.current
    val glyph = teakGlassGlyphColor()
    TeakGlassSurface(
        modifier = Modifier
            .size(size)
            .systemMaterial()
            .clickable(interactionSource = null, indication = null, onClick = onClick),
        shape = CircleShape,
        neutralChrome = true,
        // 与搜索栏一致：平铺底始终垫着，保证顶部静止时圆圈仍可见。
        flatBackgroundAlpha = 1f,
        materialAlpha = 1f,
        materialAlphaProvider = topBarMaterialAlphaProvider(),
        recipe = recipe,
        backdrop = backdrop,
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = teakBackIcon(),
            contentDescription = "返回",
            tint = glyph,
            // ChevronBackward 两臂右展，轻微左移让箭头在圆心里视觉居中。
            modifier = Modifier.size(TeakChromeDefaults.currentTopBarIconSize).offset(x = (-1).dp),
        )
    }
}
