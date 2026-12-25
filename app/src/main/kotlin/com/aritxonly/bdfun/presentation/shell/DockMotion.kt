package com.aritxonly.bdfun

import androidx.compose.animation.core.spring
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * Dock 收放动效与 Megurine TE 对齐：临界阻尼、快速落位、无回弹过冲。
 * 搜索键通过缩放 + 透明度 + 渐进模糊收起，而不是逐帧改变布局宽度。
 */
internal object DockMotion {
    const val HideScale = 0.6f
    const val MaxBlurPx = 50f
    const val Stiffness = 438.65f
    const val Damping = 1.0f
    const val Threshold = 0.001f
}

internal val DockPresenceSpring = spring<Float>(
    dampingRatio = DockMotion.Damping,
    stiffness = DockMotion.Stiffness,
    visibilityThreshold = DockMotion.Threshold,
)

internal fun Modifier.dockPresenceLayer(presence: () -> Float): Modifier = graphicsLayer {
    val p = presence().coerceIn(0f, 1f)
    val scale = DockMotion.HideScale + (1f - DockMotion.HideScale) * p
    scaleX = scale
    scaleY = scale
    alpha = p
    transformOrigin = TransformOrigin.Center
    outsets = LayerOutsets(all = 24.dp)
    val blur = (1f - p) * DockMotion.MaxBlurPx
    renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
}
