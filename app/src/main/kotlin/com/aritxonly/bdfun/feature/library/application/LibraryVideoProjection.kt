package com.aritxonly.bdfun.feature.library.application

import com.aritxonly.bdfun.core.model.library.HistoryItem
import com.aritxonly.bdfun.core.model.video.VideoItem
import com.aritxonly.bdfun.core.model.video.VideoItemExtras

/** 历史页分类胶囊：按接口 history.business 归组，未知来源仍按普通视频展示。 */
internal enum class HistoryCategory(val label: String) {
    All("全部"), Video("视频"), Article("专栏"), Live("直播"), Bangumi("番剧"), Cinema("影视"),
}

/** 历史游标接口支持的 type 过滤；番剧/影视没有服务端过滤，需要本地筛选。 */
internal fun HistoryCategory.historyApiType(): String = when (this) {
    HistoryCategory.Video -> "archive"
    HistoryCategory.Article -> "article"
    HistoryCategory.Live -> "live"
    else -> "all"
}

internal val HistoryCategory.needsClientFilter: Boolean
    get() = this == HistoryCategory.Bangumi || this == HistoryCategory.Cinema

internal fun HistoryItem.historyCategory(): HistoryCategory = when (business.lowercase()) {
    "article", "article-list", "opus" -> HistoryCategory.Article
    "live" -> HistoryCategory.Live
    "pgc", "bangumi" -> if (isCinemaPgc()) HistoryCategory.Cinema else HistoryCategory.Bangumi
    "cinema", "movie", "film", "tv", "cheese" -> HistoryCategory.Cinema
    else -> HistoryCategory.Video
}

private val cinemaPgcLabels = listOf("电影", "电视剧", "纪录片", "综艺", "影视")

private fun HistoryItem.isCinemaPgc(): Boolean {
    val labels = "$badge $tagName"
    return cinemaPgcLabels.any { labels.contains(it) }
}

/** 封面右下角没有进度可显示时展示的类型角标；普通视频仍走播放量/弹幕。 */
internal fun HistoryItem.historyCoverBadge(): String? = when (historyCategory()) {
    HistoryCategory.Article -> "专栏"
    HistoryCategory.Live -> if (liveStatus == 1) "直播中" else "未开播"
    HistoryCategory.Bangumi -> badge.ifBlank { "番剧" }
    HistoryCategory.Cinema -> badge.ifBlank { "影视" }
    else -> null
}

internal fun HistoryItem.toVideoItem(): VideoItem {
    val category = historyCategory()
    val displayTitle = if (
        (category == HistoryCategory.Bangumi || category == HistoryCategory.Cinema) &&
        showTitle.isNotBlank() && !title.contains(showTitle)
    ) "$title · $showTitle" else title
    return VideoItem(
        bvid = bvid, aid = aid, title = displayTitle, cover = cover, ownerName = author,
        ownerFace = "", ownerMid = authorMid, play = play.toLong(), danmaku = danmaku.toLong(),
        duration = duration, pubdate = viewedAt,
        // PGC 历史必须带 epId 入口，详情页才会按整季拉剧集并定位到这张历史对应的那一集。
        extras = VideoItemExtras(cid = cid, isCharge = isCharge, recommendationEpisodeId = epId),
    )
}
