package com.aritxonly.bdfun.core.model.library

data class HistoryItem(
    val bvid: String,
    val title: String,
    val cover: String,
    val author: String,
    val viewedAt: Long,
    val progress: Int,
    val duration: Int,
    val metrics: HistoryVideoMetrics = HistoryVideoMetrics(),
    /** 来源标识；新增历史字段放进这里，避免主构造器继续膨胀。 */
    val source: HistoryItemSource = HistoryItemSource(),
) {
    val play get() = metrics.play
    val danmaku get() = metrics.danmaku
    val isCharge get() = metrics.isCharge
    val aid get() = source.aid
    val cid get() = source.cid
    val business get() = source.business
    val epId get() = source.epId
    val historyKid get() = source.historyKid
    val uri get() = source.uri
    val showTitle get() = source.showTitle
    val liveStatus get() = source.liveStatus
    val authorMid get() = source.authorMid
    val badge get() = source.badge
    val tagName get() = source.tagName
    /** 列表 key / 批量选择 id：番剧、直播、专栏没有 bvid，用业务目标 id 组合。 */
    val id: String get() = bvid.ifBlank { "${aid}_${cid}_${epId}" }
}

data class HistoryItemSource(
    /** 稿件 aid：批量删除历史 / 稍后再看时要用；历史游标接口放在 history.oid 里。 */
    val aid: Long = 0,
    val cid: Long = 0,
    /** 历史接口的 history.business：archive / article / live / pgc 等，用于分类。 */
    val business: String = "",
    /** PGC 历史返回的 history.epid；普通稿件为 0。 */
    val epId: Long = 0,
    /** 历史记录顶层 kid；剧集可能与 history.oid 不同。 */
    val historyKid: Long = 0,
    /** 番剧 / 直播等条目的重定向链接，用于补全 season id 或兜底打开。 */
    val uri: String = "",
    /** 番剧 / 影视的单集标题（如「第8话 庆忌(下)」）。 */
    val showTitle: String = "",
    /** 直播状态：1 开播，0 未开播。 */
    val liveStatus: Int = 0,
    val authorMid: Long = 0,
    /** 角标文案：专栏 / 直播中 / 国创 / 电影 等。 */
    val badge: String = "",
    val tagName: String = "",
)

data class HistoryVideoMetrics(val play: Int = 0, val danmaku: Int = 0, val isCharge: Boolean = false)
