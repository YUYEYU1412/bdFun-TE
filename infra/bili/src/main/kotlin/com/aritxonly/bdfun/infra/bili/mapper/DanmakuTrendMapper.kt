package com.aritxonly.bdfun.infra.bili.mapper

import com.aritxonly.bdfun.core.model.video.DanmakuTrend
import org.json.JSONObject

/**
 * 解析高能进度条（pbp）返回：
 * `{"modules":[{"name":"pbp","params":{"data":{"events":{"default":[...]},"step_sec":4}}}]}`
 *
 * 弹幕不足或样本不足时 `step_sec` 为 0、`events` 为空，返回 [DanmakuTrend.Empty]；
 * 兼容 `data` 直接位于顶层或响应根节点的旧形态。
 */
internal fun mapDanmakuTrend(text: String): DanmakuTrend {
    val root = JSONObject(text)
    val data = root.optJSONArray("modules")?.optJSONObject(0)
        ?.optJSONObject("params")?.optJSONObject("data")
        ?: root.optJSONObject("data")
        ?: root
    val stepSec = data.optInt("step_sec", 0)
    val samples = data.optJSONObject("events")?.optJSONArray("default") ?: return DanmakuTrend.Empty
    if (stepSec <= 0 || samples.length() < 2) return DanmakuTrend.Empty
    val values = ArrayList<Float>(samples.length())
    for (index in 0 until samples.length()) {
        val value = samples.optDouble(index, 0.0)
        values += if (value.isFinite() && value > 0.0) value.toFloat() else 0f
    }
    return DanmakuTrend(stepSec, values).takeIf { it.usable } ?: DanmakuTrend.Empty
}
