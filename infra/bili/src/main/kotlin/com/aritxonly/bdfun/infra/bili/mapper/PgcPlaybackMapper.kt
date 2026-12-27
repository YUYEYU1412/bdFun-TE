package com.aritxonly.bdfun.infra.bili.mapper

import com.aritxonly.bdfun.core.common.biliImageThumbUrl
import com.aritxonly.bdfun.core.model.pgc.BangumiEpisode
import com.aritxonly.bdfun.core.model.pgc.BangumiEpisodeMeta
import com.aritxonly.bdfun.core.model.pgc.BangumiSeason
import com.aritxonly.bdfun.core.model.pgc.BangumiSeasonMeta
import com.aritxonly.bdfun.core.model.pgc.BangumiSeasonRef
import com.aritxonly.bdfun.core.model.pgc.BangumiSection
import com.aritxonly.bdfun.core.model.pgc.BangumiStat
import com.aritxonly.bdfun.core.model.pgc.BangumiUpInfo
import com.aritxonly.bdfun.core.model.pgc.BangumiUserStatus
import com.aritxonly.bdfun.core.model.video.PgcDetailInfo
import com.aritxonly.bdfun.core.model.video.PgcSeasonRef
import com.aritxonly.bdfun.core.model.video.PgcSection
import com.aritxonly.bdfun.core.model.video.VideoDetail
import com.aritxonly.bdfun.core.model.video.VideoDetailCounts
import com.aritxonly.bdfun.core.model.video.VideoDetailInfo
import com.aritxonly.bdfun.core.model.video.VideoDetailInteraction
import com.aritxonly.bdfun.core.model.video.VideoDetailOwner
import com.aritxonly.bdfun.core.model.video.VideoEpisode
import com.aritxonly.bdfun.core.model.video.VideoEpisodeLabel
import com.aritxonly.bdfun.infra.bili.biliAvatar as avatar
import com.aritxonly.bdfun.infra.bili.biliImage as image
import org.json.JSONObject

/**
 * `/pgc/view/web/season` 的 result → BangumiSeason。
 *
 * 字段来自真实响应（season_id=33378 / 33415 名侦探柯南、318350 跨年晚会、43161 纪录片）：
 * episodes[] 是正片，`section[]` 是 OP/ED/SP/花絮等模块（每项 title + episodes）；
 * `seasons[]` 是同一部番的其他版本（TV 版 / 中配版 …）；
 * 统计在 stat.{views,danmakus,likes,coins,favorite,share,reply,follow_text}；
 * 出品方在 up_info.{mid,uname,avatar,follower}（综艺等类型可能没有 up_info）；
 * 追番状态在 user_status.{follow,follow_status}，进度在 user_status.progress.last_ep_id。
 */
internal fun mapBangumiSeason(result: JSONObject): BangumiSeason {
    val main = result.optJSONArray("episodes").objects().mapNotNull { it.toEpisode("正片") }
    val sections = ArrayList<BangumiSection>()
    // 真实响应里 key 是 section；保留 sections 兜底，兼容旧缓存/结构探针。
    val rawSections = result.optJSONArray("section") ?: result.optJSONArray("sections")
    rawSections.objects().forEach { section ->
        val title = section.s("title").ifBlank { "其他" }
        val episodes = section.optJSONArray("episodes").objects().mapNotNull { it.toEpisode(title) }
        if (episodes.isNotEmpty()) sections += BangumiSection(title, episodes)
    }
    val stat = result.optJSONObject("stat")
    val up = result.optJSONObject("up_info")
    val newEp = result.optJSONObject("new_ep")
    val publish = result.optJSONObject("publish")
    val userStatus = result.optJSONObject("user_status")
    return BangumiSeason(
        seasonId = result.l("season_id"),
        title = result.s("title").ifBlank { result.s("season_title") },
        cover = biliImageThumbUrl(result.s("cover"), 480),
        rating = result.optJSONObject("rating")?.s("score").orEmpty(),
        evaluate = result.s("evaluate"),
        subtitle = result.s("subtitle"),
        episodes = dedupeById(main + sections.flatMap { it.episodes }),
        type = result.optInt("type", 0),
        stat = BangumiStat(
            play = stat?.l("views") ?: 0L,
            danmaku = stat?.l("danmakus") ?: 0L,
            like = stat?.l("likes") ?: 0L,
            coin = stat?.l("coins") ?: 0L,
            favorite = stat?.l("favorite") ?: 0L,
            share = stat?.l("share") ?: 0L,
            reply = stat?.l("reply") ?: 0L,
        ),
        up = BangumiUpInfo(
            mid = up?.l("mid") ?: 0L,
            name = up?.s("uname").orEmpty(),
            avatar = up?.s("avatar").orEmpty(),
            follower = up?.l("follower") ?: 0L,
            isFollowed = (up?.optInt("is_follow", 0) ?: 0) == 1,
        ),
        userStatus = BangumiUserStatus(
            // 追番状态在 user_status.follow（1 已追番）/ follow_status（2 已追番）；
            // up_info.is_follow 是「是否关注出品方」，不是追番。
            followed = (userStatus?.optInt("follow", 0) ?: 0) == 1 ||
                (userStatus?.optInt("follow_status", 0) ?: 0) == 2,
            // 登录时 season 会带观看进度；未看过/未登录为 0。
            lastEpId = userStatus?.optJSONObject("progress")?.l("last_ep_id") ?: 0L,
        ),
        meta = BangumiSeasonMeta(
            mainEpisodeCount = main.size,
            sections = sections,
            seasons = result.optJSONArray("seasons").objects().mapNotNull { it.toSeasonRef() },
            newEpTitle = newEp?.s("title").orEmpty(),
            newEpDesc = newEp?.s("desc").orEmpty(),
            isFinished = (publish?.optInt("is_finish", 0) ?: 0) == 1,
            pubTimeShow = publish?.s("pub_time_show").orEmpty(),
            followText = stat?.s("follow_text").orEmpty(),
        ),
    )
}

/** 同一部番的其他版本（TV 版 / 中配版 / 剧场版 …）。 */
private fun JSONObject.toSeasonRef(): BangumiSeasonRef? {
    val seasonId = l("season_id").takeIf { it > 0L } ?: return null
    val title = s("season_title").ifBlank { s("title") }.ifBlank { return null }
    return BangumiSeasonRef(
        seasonId = seasonId,
        title = title,
        cover = biliImageThumbUrl(s("cover"), 320),
        badge = s("badge"),
        indexShow = optJSONObject("new_ep")?.s("index_show").orEmpty(),
    )
}

/** 同一集可能同时出现在 episodes 和 section 里，按 ep_id 保留第一次出现。 */
private fun dedupeById(items: List<BangumiEpisode>): List<BangumiEpisode> {
    val seen = HashSet<Long>()
    return items.filter { it.epId > 0L && seen.add(it.epId) }
}

private fun JSONObject.toEpisode(sectionTitle: String): BangumiEpisode? {
    val epId = l("ep_id").takeIf { it > 0L } ?: l("id").takeIf { it > 0L } ?: return null
    val cid = l("cid")
    if (cid <= 0L) return null
    val stat = optJSONObject("stat")
    return BangumiEpisode(
        epId = epId,
        aid = l("aid"),
        cid = cid,
        bvid = s("bvid"),
        title = s("title"),
        longTitle = s("long_title"),
        cover = biliImageThumbUrl(s("cover"), 320),
        durationMs = l("duration"),
        stat = BangumiStat(
            play = stat?.l("play") ?: 0L,
            danmaku = stat?.l("danmakus") ?: 0L,
            like = stat?.l("likes") ?: 0L,
            coin = stat?.l("coin") ?: 0L,
            reply = stat?.l("reply") ?: 0L,
        ),
        pubTime = l("pub_time"),
        meta = BangumiEpisodeMeta(sectionTitle, s("show_title"), s("badge")),
    )
}

/**
 * 把 PGC season + 当前集映射成视频详情页使用的 [VideoDetail]。
 *
 * 只负责字段搬运：不猜字段、不做播放选择，评论身份由 core:domain 的
 * `videoCommentTarget` 统一决定（ep_id + type=1）。
 */
internal fun mapPgcVideoDetail(
    season: BangumiSeason,
    episode: BangumiEpisode,
    cleanHtml: (String) -> String,
): VideoDetail {
    val episodeLabel = episode.showTitle.ifBlank {
        episode.longTitle.ifBlank { episode.title }
    }
    val title = listOf(season.title, episodeLabel)
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .ifBlank { episode.title }
    val stat = season.stat
    // 存储的是列表缩略图（@320w）；播放器封面要从原图重新按 1200w 取，不能继承缩略尺寸。
    val detailCover = episode.cover.ifBlank { season.cover }.substringBefore('@')
    val episodeItems = season.episodes.map { it.toVideoEpisode() }
    return VideoDetail(
        bvid = episode.bvid,
        aid = episode.aid,
        title = cleanHtml(title),
        cover = image(detailCover, 1200),
        desc = cleanHtml(season.evaluate),
        owner = VideoDetailOwner(
            ownerName = season.up.name,
            ownerFace = avatar(season.up.avatar, 160),
            ownerMid = season.up.mid,
            ownerSign = "",
        ),
        counts = VideoDetailCounts(
            play = stat.play,
            danmaku = stat.danmaku,
            like = stat.like,
            coin = stat.coin,
            favorite = stat.favorite,
            share = stat.share,
            reply = stat.reply,
        ),
        info = VideoDetailInfo(
            pubdate = episode.pubTime,
            duration = (episode.durationMs / 1000L).toInt(),
            cid = episode.cid,
            tname = pgcTypeLabel(season.type),
            // PGC 没有「分 P」；剧集统一走选集，避免同一个视频出现两种选集入口。
            pages = emptyList(),
            episodes = episodeItems,
            seasonTitle = season.title,
            epId = episode.epId,
            seasonId = season.seasonId,
        ),
        interaction = VideoDetailInteraction(isFollowed = season.up.isFollowed),
        pgc = PgcDetailInfo(
            seasonId = season.seasonId,
            seasonType = season.type,
            followed = season.userStatus.followed,
            newEpTitle = season.newEpTitle,
            newEpDesc = season.newEpDesc,
            isFinished = season.isFinished,
            pubTimeShow = season.pubTimeShow,
            followText = season.followText,
            mainEpisodeCount = season.mainEpisodeCount,
            seasons = season.seasons.map { PgcSeasonRef(it.seasonId, it.title, it.badge, it.indexShow) },
            // 正片为空时（如未开播的综艺）section 就是全部内容，已经进选集列表，不再重复当模块展示。
            sections = if (season.mainEpisodeCount > 0) {
                season.sections.map { section ->
                    PgcSection(section.title, section.episodes.map { it.toVideoEpisode() })
                }
            } else emptyList(),
            lastEpId = season.userStatus.lastEpId,
        ),
    )
}

private fun BangumiEpisode.toVideoEpisode(): VideoEpisode = VideoEpisode(
    bvid = bvid,
    aid = aid,
    cid = cid,
    title = displayName,
    cover = cover,
    duration = (durationMs / 1000L).toInt(),
    play = stat.play,
    danmaku = stat.danmaku,
    pubdate = pubTime,
    epId = epId,
    label = VideoEpisodeLabel(
        shortTitle = episodeShortTitle(title, displayName),
        subtitle = longTitle,
        badge = badge,
    ),
)

/** 选集卡片第一行：正片是「第 1285 话」，其他类型/花絮用接口短标题。 */
internal fun episodeShortTitle(title: String, fallback: String): String = when {
    title.isBlank() -> fallback
    title.all { it.isDigit() } -> "第 $title 话"
    else -> title
}

/** 「番剧推荐」：`/pgc/web/recommend/related/recommend` 的 result.season。 */
internal fun mapPgcRecommendSeasons(result: JSONObject?): List<com.aritxonly.bdfun.core.model.pgc.BangumiRecommendSeason> {
    val list = result?.optJSONArray("season") ?: return emptyList()
    val out = ArrayList<com.aritxonly.bdfun.core.model.pgc.BangumiRecommendSeason>(list.length())
    for (index in 0 until list.length()) {
        val item = list.optJSONObject(index) ?: continue
        val seasonId = item.l("season_id").takeIf { it > 0L } ?: continue
        val title = item.s("title").ifBlank { continue }
        val cover = item.s("cover").ifBlank { continue }
        out += com.aritxonly.bdfun.core.model.pgc.BangumiRecommendSeason(
            seasonId = seasonId,
            title = title,
            cover = biliImageThumbUrl(cover, 480),
            badge = item.s("badge"),
            indexShow = item.optJSONObject("new_ep")?.s("index_show").orEmpty(),
            rating = item.optJSONObject("rating")?.s("score").orEmpty(),
            seasonType = item.optInt("season_type", 0),
        )
    }
    return out
}

private fun pgcTypeLabel(type: Int): String = when (type) {
    2 -> "电影"
    3 -> "纪录片"
    4 -> "国创"
    5 -> "电视剧"
    7 -> "综艺"
    else -> "番剧"
}
