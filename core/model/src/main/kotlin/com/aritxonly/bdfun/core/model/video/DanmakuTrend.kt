package com.aritxonly.bdfun.core.model.video

/**
 * 高能进度条数据：把视频按 [stepSec] 秒切成等长区间，[values] 是每个区间内的弹幕活跃度。
 *
 * 第 i 个值对应 `[i * stepSec, (i + 1) * stepSec)` 秒；数值是接口下发的原始量，
 * 展示前按峰值归一化。弹幕不足的视频接口不给数据，用 [Empty] 表示。
 */
data class DanmakuTrend(val stepSec: Int, val values: List<Float>) {
    /** 至少两个采样点、步长和峰值都有效时才值得画图。 */
    val usable: Boolean
        get() = stepSec > 0 && values.size >= 2 && values.any { it > 0f }

    companion object {
        val Empty = DanmakuTrend(stepSec = 0, values = emptyList())
    }
}
