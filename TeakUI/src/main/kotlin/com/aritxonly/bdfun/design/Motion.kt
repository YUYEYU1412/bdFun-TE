package com.aritxonly.bdfun.design

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring as composeSpring
import androidx.compose.animation.core.tween as composeTween
import com.aritxonly.teakui.chrome.TeakMotion

/**
 * 全 App 动效词汇表：时长、曲线、弹簧都从这里取。
 *
 * 工厂方法统一尊重「减弱动态效果」开关（[TeakMotion.enabled]），关闭时退化为 0ms 快照，
 * 所以 Compose 标准动画也能跟着系统设置一起关掉。
 * 参数名与 `androidx.compose.animation.core.tween/spring` 保持一致，调用处可无缝替换。
 */
object Motion {
    const val TapMs = 100
    const val QuickMs = 160
    const val StandardMs = 220
    const val EnterMs = 300
    const val PanelInMs = 288
    const val PanelOutMs = 248
    const val LongMs = 420

    val enabled: Boolean get() = TeakMotion.enabled

    /** 标准减速（原 FastOutSlowInEasing）：大部分状态变化用这条。 */
    val easeOut: Easing = FastOutSlowInEasing
    /** 退场曲线（原 LinearOutSlowInEasing）。 */
    val easeIn: Easing = LinearOutSlowInEasing
    /** 强调减速：合并原 StackEntranceEasing / EaseOutQuint。 */
    val emphasized: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    val springSoft: SpringSpec<Float> = composeSpring(dampingRatio = 0.86f, stiffness = 380f)
    val springSnappy: SpringSpec<Float> = composeSpring(dampingRatio = 1f, stiffness = 1000f)

    fun <T> tween(
        durationMillis: Int = StandardMs,
        delayMillis: Int = 0,
        easing: Easing = easeOut,
    ): TweenSpec<T> = if (enabled) {
        composeTween(durationMillis = durationMillis.coerceAtLeast(0), delayMillis = delayMillis.coerceAtLeast(0), easing = easing)
    } else {
        composeTween(durationMillis = 0, delayMillis = 0, easing = easeOut)
    }

    fun <T> snap(): TweenSpec<T> = composeTween(durationMillis = 0, easing = easeOut)

    /** 与 Compose 默认 `spring()` 同参：默认阻尼比 1、刚度 1500，保持原手感但受开关控制。 */
    fun <T> spring(
        dampingRatio: Float = 1f,
        stiffness: Float = 1500f,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (enabled) {
        composeSpring(dampingRatio = dampingRatio, stiffness = stiffness, visibilityThreshold = visibilityThreshold)
    } else {
        snap()
    }

    fun <T> spring(spec: SpringSpec<T>): FiniteAnimationSpec<T> = if (enabled) spec else snap()
}
