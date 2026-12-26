package com.aritxonly.bdfun.infra.bili.mapper

import com.aritxonly.bdfun.core.model.video.AiConclusion
import com.aritxonly.bdfun.core.model.video.AiOutlinePoint
import com.aritxonly.bdfun.core.model.video.AiOutlineSection
import org.json.JSONObject

/**
 * 解析 AI 总结的 `model_result`：`{summary, outline:[{title, part_outline:[{timestamp, content}]}]}`。
 * 空标题、空内容与负时间戳的条目会被丢弃；全部为空时返回 [AiConclusion]（`isEmpty` 为真）。
 */
internal fun mapAiConclusion(model: JSONObject): AiConclusion {
    val summary = model.s("summary").trim()
    val outline = model.optJSONArray("outline").objects().mapNotNull { section ->
        val title = section.s("title").trim()
        val points = section.optJSONArray("part_outline").objects().mapNotNull { point ->
            val content = point.s("content").trim()
            if (content.isBlank()) return@mapNotNull null
            AiOutlinePoint(
                timestampSec = point.optInt("timestamp", 0).coerceAtLeast(0),
                content = content,
            )
        }
        if (title.isBlank() && points.isEmpty()) null else AiOutlineSection(title, points)
    }
    return AiConclusion(summary, outline)
}

/** `data.code != 0` 时的提示文案（与 PiliPlus 一致：1 表示还在生成，其余视为不支持）。 */
internal fun aiConclusionErrorMessage(code: Int): String = when (code) {
    1 -> "AI 处理中，请稍后再试"
    else -> "当前视频暂不支持 AI 总结"
}
