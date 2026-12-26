package com.aritxonly.bdfun.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.aritxonly.teakui.theme.rememberTeakTapFeedback

/**
 * 统一的按压反馈：按下轻微缩小、松手弹簧回弹，同时触发一次轻触感。
 *
 * 用于文字/图标按钮；列表整行仍保持无缩放（避免滑动误触），只补触感。
 * 缩放动画走 [Motion]，关闭「减弱动态效果」时不会缩放。
 */
@Composable
fun Modifier.teakPressable(
    enabled: Boolean = true,
    scale: Float = 0.96f,
    haptic: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    onClick: () -> Unit,
): Modifier {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val tap = rememberTeakTapFeedback()
    val animatedScale by animateFloatAsState(
        targetValue = if (pressed && enabled) scale else 1f,
        animationSpec = Motion.spring(Motion.springSoft),
        label = "teakPressableScale",
    )
    return this
        .graphicsLayer {
            scaleX = animatedScale
            scaleY = animatedScale
        }
        .clickable(interactionSource = source, indication = null, enabled = enabled) {
            if (haptic) tap()
            onClick()
        }
}
