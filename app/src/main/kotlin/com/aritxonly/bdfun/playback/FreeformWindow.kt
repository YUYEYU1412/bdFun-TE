package com.aritxonly.bdfun.playback

import android.content.res.Configuration
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf

/**
 * 按小米《全局自由窗口适配说明》§3 判定自由小窗：从系统回调入参 newConfig 读窗口模式（§11）。
 * 自由小窗的窗口 bounds 可能比屏幕更宽或偏移到屏幕外，不能用「窗口是否小于屏幕」猜测。
 */
internal fun isFreeformConfiguration(config: Configuration): Boolean =
    config.toString().contains("mWindowingMode=freeform")

/** 每个 Activity 各自持有的响应式自由小窗状态：进入/退出小窗、旋转都要即时重组。 */
internal class FreeformWindowState(initial: Boolean = false) {
    private val state = mutableStateOf(initial)
    val inFreeform: State<Boolean> get() = state

    fun update(newConfig: Configuration) {
        val freeform = isFreeformConfiguration(newConfig)
        if (state.value != freeform) state.value = freeform
    }
}
