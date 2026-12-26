package com.aritxonly.bdfun.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.aritxonly.bdfun.feature.settings.application.*

@Composable
internal fun DanmakuPanelSliders(runtime: DanmakuPanelRuntime) {
    val settings = runtime.settings
    val onInteract = runtime.onInteract
    val fullscreen = runtime.fullscreen
    // 直播与视频的弹幕字号分开存：直播面板只改直播那组，视频面板只改视频那组。
    val live = runtime.liveMode
    val fontScale = if (live) {
        if (fullscreen) settings.liveDanmakuScaleFullscreen else settings.liveDanmakuScaleInline
    } else {
        if (fullscreen) settings.danmakuScaleFullscreen else settings.danmakuScaleInline
    }
    val speedLabels = listOf("极慢", "较慢", "适中", "较快", "极快")
    val speedPosition = danmakuSpeedPosition(settings.danmakuSpeedPref)
    DmGroup(title = "弹幕设置") {
        if (!live) DanmakuCloudSlider(settings, onInteract)

        DmSliderRow(
            label = "显示区域",
            showTicks = true,
            valueText = if (settings.danmakuArea == 0f) "1 行" else "${(settings.danmakuArea * 100).roundToInt().coerceAtLeast(1)}%",
            value = settings.danmakuArea,
            range = 0f..1f,
            onChangeStart = onInteract,
            snapOnRelease = ::snapDanmakuArea,
        ) { settings.danmakuArea = it }

        DmSliderRow(
            label = "不透明度",
            valueText = "${(settings.danmakuOpacity * 100).roundToInt()}%",
            value = settings.danmakuOpacity,
            range = 0.2f..1f,
            onChangeStart = onInteract,
        ) { settings.danmakuOpacity = it }

        DmSliderRow(
            label = "字体大小",
            valueText = "${(fontScale * 100).roundToInt()}%",
            value = fontScale,
            range = 0.6f..2f,
            onChangeStart = onInteract,
        ) {
            if (live) {
                if (fullscreen) settings.liveDanmakuScaleFullscreen = it
                else settings.liveDanmakuScaleInline = it
            } else if (fullscreen) {
                settings.danmakuScaleFullscreen = it
            } else {
                settings.danmakuScaleInline = it
            }
        }

        DmSliderRow(
            label = "弹幕速度",
            labels = speedLabels,
            valueText = speedLabels[(speedPosition * speedLabels.lastIndex).roundToInt()],
            value = speedPosition,
            range = 0f..1f,
            onChangeStart = onInteract,
        ) { settings.danmakuSpeedPref = danmakuSpeedAt(it) }

        DmSliderRow(
            label = "描边大小",
            valueText = String.format(java.util.Locale.US, "%.1f", settings.danmakuStroke),
            value = settings.danmakuStroke,
            range = 0f..4f,
            onChangeStart = onInteract,
        ) { settings.danmakuStroke = it }

        Spacer(Modifier.height(4.dp))
    }
}

/** 智能云屏蔽：按分段接口的 weight（AI 权重 0..11）过滤，等级越高屏蔽越多；对齐 PiliPlus 的 danmakuWeight。 */
@Composable
private fun DanmakuCloudSlider(settings: com.aritxonly.bdfun.feature.settings.presentation.SettingsBindings, onInteract: () -> Unit) {
    val max = com.aritxonly.bdfun.core.model.video.DANMAKU_WEIGHT_MAX
    val cloudLevel = settings.danmakuCloudLevel.coerceIn(0, max)
    DmSliderRow(
        label = "智能云屏蔽",
        valueText = if (cloudLevel == 0) "关闭" else "$cloudLevel 级",
        value = cloudLevel.toFloat(),
        range = 0f..max.toFloat(),
        onChangeStart = onInteract,
    ) { settings.danmakuCloudLevel = it.roundToInt().coerceIn(0, max) }
}
