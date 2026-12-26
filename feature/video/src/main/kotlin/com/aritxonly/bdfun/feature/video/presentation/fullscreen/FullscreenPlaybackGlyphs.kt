package com.aritxonly.bdfun.ui

import com.aritxonly.bdfun.design.PixelIcon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

@Composable
internal fun NextGlyph(
    res: Int,
    enabled: Boolean,
    /** 上一集复用同一个「下一集」像素图标，仅做水平镜像。 */
    mirror: Boolean = false,
    description: String = "下一集",
) {

    PixelIcon(
        res = res,
        tint = Color.White,
        contentDescription = description,
        modifier = Modifier
            .size(19.dp)
            .graphicsLayer {
                alpha = if (enabled) 1f else 0.28f
                if (mirror) scaleX = -1f
            },
    )
}

@Composable
internal fun DanmakuToggleGlyph(onRes: Int, offRes: Int, enabled: Boolean, checkRes: Int, checkTint: Color) {
    Box {
        PixelIcon(
            res = if (enabled) onRes else offRes,
            contentDescription = if (enabled) "关闭弹幕" else "开启弹幕",
            modifier = Modifier.size(23.dp),
        )
        if (enabled) PixelIcon(res = checkRes, tint = checkTint, modifier = Modifier.size(23.dp))
    }
}

@Composable
internal fun SlidersGlyph(res: Int) {

    PixelIcon(
        res = res,
        contentDescription = "弹幕设置",
        modifier = Modifier.size(23.dp),
    )
}
