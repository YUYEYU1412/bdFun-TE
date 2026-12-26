package com.aritxonly.bdfun.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.aritxonly.bdfun.design.Motion
import kotlin.math.sqrt

/**
 * 阻尼弹簧：把原来的 stiffness/damping/mass 换算成 Compose 弹簧的阻尼比，
 * 保留过冲与回弹手感，同时走帧时钟并受「减弱动态效果」控制。
 */
@Composable
fun rememberSpringFloat(
    target: Float,
    stiffness: Float = 320f,
    damping: Float = 22f,
    mass: Float = 1f,
): Float {
    val ratio = (damping / (2f * sqrt(stiffness * mass))).coerceIn(0.05f, 1f)
    val value by animateFloatAsState(
        targetValue = target,
        animationSpec = Motion.spring(dampingRatio = ratio, stiffness = stiffness),
        label = "springFloat",
    )
    return value
}

/** 标准减速（ease-out-quint），无回弹，适合位移。 */
val EaseOutQuint: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** 统一走 App 内胶囊 Toast（[com.aritxonly.bdfun.design.TeakToastCenter]），不再弹系统 Toast。 */
fun Context.showToast(message: String) {
    com.aritxonly.bdfun.design.TeakToastCenter.show(message)
}

fun Context.copyToClipboard(label: String, text: String) {
    val manager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
}
