package com.aritxonly.bdfun.ui

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.aritxonly.bdfun.design.Motion

/**
 * 兼容入口：保留原签名，内部统一走 Compose 帧时钟动画与 [Motion] 规格，
 * 自动跟随刷新率，并受「减弱动态效果」开关（[Motion.enabled]）控制。
 */
@Composable
fun rememberManualProgress(
    target: Float,
    durationMs: Float = 160f,
    easing: Easing = FastOutSlowInEasing,
): Float {
    val value by animateFloatAsState(
        targetValue = target,
        animationSpec = Motion.tween(durationMillis = durationMs.toInt(), easing = easing),
        label = "manualProgress",
    )
    return value
}

/** 常用时长：页面/颜色切换统一走这个，保证各处速率一致。 */
const val UiSwapDurationMs = 200f
