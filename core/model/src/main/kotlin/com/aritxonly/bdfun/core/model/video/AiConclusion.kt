package com.aritxonly.bdfun.core.model.video

/** AI 视频总结：一段总览 + 按章节分组的带时间戳要点（时间戳可点击跳转播放进度）。 */
data class AiConclusion(
    val summary: String = "",
    val outline: List<AiOutlineSection> = emptyList(),
) {
    val isEmpty: Boolean get() = summary.isBlank() && outline.isEmpty()
}

data class AiOutlineSection(
    val title: String,
    val points: List<AiOutlinePoint> = emptyList(),
)

data class AiOutlinePoint(
    /** 对应视频进度（秒），来自接口 `part_outline[].timestamp`。 */
    val timestampSec: Int,
    val content: String,
)
