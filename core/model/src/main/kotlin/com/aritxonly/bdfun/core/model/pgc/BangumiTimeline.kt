package com.aritxonly.bdfun.core.model.pgc

/** 追番时间表的一集（某部番在当天的更新）。 */
data class BangumiTimelineEpisode(
    val seasonId: Long,
    val episodeId: Long,
    val title: String,
    val cover: String,
    /** 更新到第几话，例如「第 8 话」。 */
    val pubIndex: String = "",
    /** 更新时间，例如「19:00」。 */
    val pubTime: String = "",
    /** 已追番：封面右上角显示「已追番」。 */
    val followed: Boolean = false,
)

/** 追番时间表的一天（今天 / 周一 … 周日）。 */
data class BangumiTimelineDay(
    /** 接口原始日期，例如「12-27」。 */
    val date: String,
    /** 1 = 周一 … 7 = 周日；未知为 0。 */
    val dayOfWeek: Int,
    val isToday: Boolean,
    val episodes: List<BangumiTimelineEpisode> = emptyList(),
) {
    /** 标签键：同一天在刷新前后保持稳定。 */
    val key: String get() = date.ifBlank { dayOfWeek.toString() }

    /** 标签文案：日期 + 今天 / 周X，与 PiliPlus 的追番时间表一致。 */
    val label: String
        get() {
            val weekday = when (dayOfWeek) {
                1 -> "周一"
                2 -> "周二"
                3 -> "周三"
                4 -> "周四"
                5 -> "周五"
                6 -> "周六"
                7 -> "周日"
                else -> ""
            }
            val tag = if (isToday) "今天" else weekday
            return when {
                date.isNotBlank() && tag.isNotBlank() -> "$date $tag"
                tag.isNotBlank() -> tag
                else -> date
            }
        }
}
