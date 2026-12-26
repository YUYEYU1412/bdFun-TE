package com.aritxonly.bdfun.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.design.Motion
import com.aritxonly.bdfun.design.TeakRadius
import com.aritxonly.bdfun.design.TeakToastCenter
import com.aritxonly.bdfun.design.TeakToastMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Miuix 风格胶囊 Toast：底部居中、160ms 淡入上移、约 2 秒后淡出。 */
@Composable
internal fun BoxScope.TeakToastHost() {
    var shown by remember { mutableStateOf<TeakToastMessage?>(null) }
    var visible by remember { mutableStateOf(false) }
    // 只消费订阅之后的新消息；无回放，新页面不会重播上一条提示。
    LaunchedEffect(Unit) {
        var hideJob: Job? = null
        TeakToastCenter.events.collect { incoming ->
            hideJob?.cancel()
            shown = incoming
            visible = true
            hideJob = launch {
                delay(2000)
                visible = false
            }
        }
    }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, Motion.tween(Motion.QuickMs), label = "teakToastAlpha")
    val lift by animateDpAsState(if (visible) 0.dp else 10.dp, Motion.tween(Motion.QuickMs), label = "teakToastLift")
    val text = shown?.text ?: return
    val colors = MiuixTheme.colorScheme
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(start = 24.dp, end = 24.dp, bottom = bottomInset + 96.dp)
            .graphicsLayer {
                this.alpha = alpha
                translationY = lift.toPx()
            },
    ) {
        Text(
            text = text,
            color = colors.onSurface,
            fontSize = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(RoundedCornerShape(TeakRadius.full))
                .background(colors.surfaceContainerHigh.copy(alpha = 0.96f))
                .padding(horizontal = 18.dp, vertical = 10.dp),
        )
    }
}
