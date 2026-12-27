package com.aritxonly.bdfun.infra.bili

import com.aritxonly.bdfun.core.model.pgc.BangumiSeason
import com.aritxonly.bdfun.core.model.pgc.BangumiRecommendSeason
import com.aritxonly.bdfun.core.model.video.PlayInfo
import com.aritxonly.bdfun.core.model.video.VideoDetail
import com.aritxonly.bdfun.infra.bili.mapper.mapBangumiSeason
import com.aritxonly.bdfun.infra.bili.mapper.mapPgcRecommendSeasons
import com.aritxonly.bdfun.infra.bili.mapper.mapPgcVideoDetail
import com.aritxonly.bdfun.infra.bili.mapper.readProgressiveFallback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val pgcPlayReferer = "https://www.bilibili.com/bangumi/play/"

/**
 * 番剧详情。信封是 `result` 不是 `data`，所以走 rawRequest 拿整包。
 *
 * 既有 season_id 也有 ep_id 入口：视频页拿到的是 ep_id（换集后也只有一个 ep_id），
 * 不能为了拿整季列表再额外查一次 season。
 */
internal suspend fun BiliApiContext.pgcSeason(seasonId: Long): BangumiSeason =
    pgcSeasonEnvelope(mapOf("season_id" to seasonId.toString()))

internal suspend fun BiliApiContext.pgcSeasonByEpisode(epId: Long): BangumiSeason =
    pgcSeasonEnvelope(mapOf("ep_id" to epId.toString()))

private suspend fun BiliApiContext.pgcSeasonEnvelope(params: Map<String, String>): BangumiSeason =
    withContext(Dispatchers.IO) {
        val root = rawRequest("/pgc/view/web/season", params, referer = pgcPlayReferer)
        val code = root.optInt("code", 0)
        if (code != 0) throw BiliException(code, apiMessage(code, root.optString("message")))
        val result = root.optJSONObject("result")
            ?: throw BiliException(code, "番剧信息缺失")
        mapBangumiSeason(result)
    }

/** PGC 视频详情：以 ep_id 拿整季，再把当前集投影成视频页模型（含 epId 供评论使用）。 */
internal suspend fun BiliApiContext.pgcVideoDetail(epId: Long, seasonId: Long = 0L): VideoDetail {
    // 从番剧卡片进来时只有 season_id：一次请求同时拿到剧集列表和首播/续看目标，
    // 不再先查 season 再按 bvid 查一次 video（柯南这类上千集的老番会重复拉整季）。
    if (epId <= 0L && seasonId <= 0L) throw BiliException(-400, "缺少番剧标识")
    val season = if (epId > 0L) pgcSeasonByEpisode(epId) else pgcSeason(seasonId)
    val target = if (epId > 0L) epId else recentEpisodes.resolve(mid, seasonId, season.userStatus.lastEpId)
    val episode = pickSeasonEpisode(season, target)
    return withOwnerFallback(mapPgcVideoDetail(season, episode, ::cleanBiliHtml), season, episode)
}

/** 切换同一部番的其他版本（TV 版 / 中配版 …）：按 season_id 取整季，落到续看集或第一集。 */
internal suspend fun BiliApiContext.pgcSeasonDetail(seasonId: Long): VideoDetail {
    if (seasonId <= 0L) throw BiliException(-400, "缺少番剧标识")
    val season = pgcSeason(seasonId)
    val target = recentEpisodes.resolve(mid, seasonId, season.userStatus.lastEpId)
    val episode = pickSeasonEpisode(season, target)
    return withOwnerFallback(mapPgcVideoDetail(season, episode, ::cleanBiliHtml), season, episode)
}

private fun pickSeasonEpisode(season: BangumiSeason, target: Long): com.aritxonly.bdfun.core.model.pgc.BangumiEpisode =
    season.episodes.firstOrNull { it.epId == target }
        ?: season.episodes.firstOrNull { it.epId == season.userStatus.lastEpId }
        ?: season.episodes.firstOrNull { it.sectionTitle == "正片" && it.cid > 0L }
        ?: season.episodes.firstOrNull()
        ?: throw BiliException(-404, "该剧集没有可播放的剧集")

/**
 * 综艺等类型没有 up_info：回退到这一集稿件自己的 UP 主（如「哔哩哔哩综艺」），
 * 否则详情页作者位只剩一个空头像和类型文案。
 */
private suspend fun BiliApiContext.withOwnerFallback(
    detail: VideoDetail, season: BangumiSeason, episode: com.aritxonly.bdfun.core.model.pgc.BangumiEpisode,
): VideoDetail {
    if (season.up.name.isNotBlank() && season.up.avatar.isNotBlank()) return detail
    if (episode.bvid.isBlank()) return detail
    val owner = cancellableCatching { view(episode.bvid).owner }.getOrNull() ?: return detail
    if (owner.ownerName.isBlank() && owner.ownerFace.isBlank()) return detail
    return detail.copy(
        owner = detail.owner.copy(
            ownerName = detail.owner.ownerName.ifBlank { owner.ownerName },
            ownerFace = detail.owner.ownerFace.ifBlank { owner.ownerFace },
            ownerMid = detail.owner.ownerMid.takeIf { it > 0L } ?: owner.ownerMid,
        ),
    )
}

/** 追番 / 取消追番：`/pgc/web/follow/add` 与 `/pgc/web/follow/del`（表单 POST，带 csrf）。 */
internal suspend fun BiliApiContext.pgcFollowSeason(seasonId: Long, follow: Boolean): Unit = withContext(Dispatchers.IO) {
    val token = csrf
    require(token.isNotBlank()) { "请先登录" }
    val path = if (follow) "/pgc/web/follow/add" else "/pgc/web/follow/del"
    postRequest(path, mapOf("season_id" to seasonId.toString(), "csrf" to token))
    Unit
}

/** 番剧详情页底部的「番剧推荐」：`/pgc/web/recommend/related/recommend` 的 result.season。 */
internal suspend fun BiliApiContext.pgcRelatedRecommend(seasonId: Long): List<BangumiRecommendSeason> =
    withContext(Dispatchers.IO) {
        cancellableCatching {
            val root = rawRequest(
                "/pgc/web/recommend/related/recommend",
                mapOf("season_id" to seasonId.toString()),
                referer = pgcPlayReferer,
            )
            val code = root.optInt("code", 0)
            if (code != 0) throw BiliException(code, apiMessage(code, root.optString("message")))
            mapPgcRecommendSeasons(root.optJSONObject("result"))
        }.getOrDefault(emptyList())
    }

/** PGC 播放地址：`fnval=4048` 要 DASH；视频页沿用普通清晰度/编码/CDN 选择，只替换接口与鉴权参数。 */
internal suspend fun BiliApiContext.pgcPlayInfo(
    detail: VideoDetail,
    preferredQuality: Int,
    cid: Long = detail.cid,
    durationSec: Int = detail.duration,
    codecPreference: String = "auto",
    cdnService: String = "base",
    requireFallback: Boolean = false,
): PlayInfo = withContext(Dispatchers.IO) {
    val params = mapOf(
        "ep_id" to detail.epId.toString(),
        "cid" to cid.toString(),
        "avid" to detail.aid.toString(),
        "qn" to "127",
        "fnval" to "4048",
        "fnver" to "0",
        "fourk" to "1",
    )
    val parsed = parsePlayInfo(pgcStreamResult(params), preferredQuality, detail, durationSec, codecPreference, cdnService)
    if (parsed.fallbackUrl != null || (!requireFallback && parsed.qualities.isNotEmpty())) return@withContext parsed
    val fallback = pgcProgressiveFallback(detail, cid, preferredQuality, parsed.qualities.isNotEmpty())
    if (fallback.isNotBlank()) parsed.copy(fallbackUrl = fallback) else parsed
}

internal suspend fun BiliApiContext.pgcProgressiveFallback(
    detail: VideoDetail, cid: Long, preferredQuality: Int, tryProgressive: Boolean = true,
): String = withContext(Dispatchers.IO) {
    val params = mapOf(
        "ep_id" to detail.epId.toString(), "cid" to cid.toString(), "avid" to detail.aid.toString(),
        "qn" to "127", "fnval" to "4048", "fnver" to "0", "fourk" to "1",
    )
    // DASH 解析失败时用同一 PGC 接口退回渐进式；不能拿 bvid 走普通视频接口，番剧会 404/低清。
    var fallbackUrl = ""
    if (tryProgressive) {
        for (qn in listOf("80", "64", "32")) {
            val result = cancellableCatching {
                pgcStreamResult(params + mapOf("qn" to qn, "fnval" to "1"))
            }.getOrNull() ?: continue
            val candidate = readProgressiveFallback(result)
            if (candidate.isNotBlank()) {
                fallbackUrl = candidate
                break
            }
        }
    }
    if (fallbackUrl.isNotBlank()) return@withContext fallbackUrl
    // 仍未拿到 durl 时再试 TV 端：投屏只能吃单文件渐进流，缺了它番剧会投成无声画面。
    tvCastUrl(detail, cid, preferredQuality)
}

private suspend fun BiliApiContext.pgcStreamResult(params: Map<String, String>): JSONObject {
    val root = rawRequest("/pgc/player/web/playurl", params, referer = pgcPlayReferer)
    val code = root.optInt("code", 0)
    if (code != 0) throw BiliException(code, apiMessage(code, root.optString("message")))
    return root.optJSONObject("data") ?: root.optJSONObject("result")
        ?: throw BiliException(code, "播放地址缺失")
}
