package com.aritxonly.bdfun.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 全 App 统一的加载指示器入口：渲染 Miuix 的「环形 + 环绕圆点」动画（与 teakui 的
 * TeakLoadingIndicator 同款）。骨架屏负责首屏，转圈只用于加载更多与局部等待。
 * 支持调用方传入主题色（如登录二维码的粉色加载圈）；未指定时用 onBackgroundVariant。
 */
@Composable
@Suppress("UNUSED_PARAMETER")
fun TeakLoading(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    strokeWidth: Dp = 0.dp,
    trackColor: Color = Color.Unspecified,
    strokeCap: StrokeCap = StrokeCap.Round,
    size: Dp = 20.dp,
    animated: Boolean = true,
    tint: Color? = null,
) {
    val resolved = when {
        tint != null -> tint
        color != Color.Unspecified -> color
        else -> MiuixTheme.colorScheme.onBackgroundVariant
    }
    if (strokeWidth > 0.dp) InfiniteProgressIndicator(modifier = modifier, color = resolved, size = size, strokeWidth = strokeWidth)
    else InfiniteProgressIndicator(modifier = modifier, color = resolved, size = size)
}
