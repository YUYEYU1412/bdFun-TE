package com.aritxonly.bdfun.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
internal fun GlobalFontScaleRow(value: Float, onValueChange: (Float) -> Unit, title: String = "全局字号") {
    val min = 0.8f
    val max = 1.2f
    val ui = remember(value) { SettingsFontScalePresentationStateHolder(value) }
    com.aritxonly.teakui.settings.TeakPreferenceSlider(
        value = ui.value,
        onValueChange = {
            ui.value = if (kotlin.math.abs(it - 1f) < 0.025f) 1f else it
        },
        title = title,
        valueText = "${(ui.value * 100).toInt()}%",
        valueRange = min..max,
        keyPoints = listOf(1f),
        magnetThreshold = 0.035f,
        onValueChangeFinished = { onValueChange(ui.value) },
    )
}
