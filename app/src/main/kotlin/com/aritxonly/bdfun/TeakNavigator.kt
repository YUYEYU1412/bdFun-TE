package com.aritxonly.bdfun

import com.aritxonly.bdfun.navigation.createRouteIntent
import com.aritxonly.bdfun.core.model.video.VideoDimension
import com.aritxonly.bdfun.core.model.video.VideoItemExtras
import com.aritxonly.bdfun.core.model.library.HistoryItem
import com.aritxonly.bdfun.feature.library.application.HistoryCategory
import com.aritxonly.bdfun.feature.library.application.historyCategory
import com.aritxonly.bdfun.feature.library.application.toVideoItem
import com.aritxonly.bdfun.presentation.pgc.openBangumi
import android.content.Context
import android.content.Intent
import com.aritxonly.bdfun.core.navigation.Route
import com.aritxonly.bdfun.data.VideoItem
import com.aritxonly.bdfun.ui.showToast
import com.aritxonly.bdfun.ui.teakTapHaptic

/** 页面跳转集中在这里：全部走独立 Activity（系统过渡 + 系统返回栈）。 */
fun navigateToSettings(context: Context) {
    context.startActivity(Intent(context, SettingsActivity::class.java))
}

/** [folderId] > 0 时直达指定收藏夹；0 表示默认第一个。 */
fun navigateToLibrary(context: Context, folderId: Long = 0L) {
    context.startActivity(Intent(context, LibraryActivity::class.java).putExtra("folder_id", folderId))
}

fun navigateToHistory(context: Context) {
    context.startActivity(Intent(context, HistoryActivity::class.java))
}

fun navigateToWatchLater(context: Context) {
    context.startActivity(Intent(context, WatchLaterActivity::class.java))
}

fun navigateToCache(context: Context) {
    context.startActivity(Intent(context, CacheActivity::class.java))
}

fun navigateToMessages(context: Context) {
    context.startActivity(Intent(context, MessageActivity::class.java))
}

fun navigateToMessageFeed(context: Context, kind: String) {
    context.startActivity(
        Intent(context, MessageDetailActivity::class.java).putExtra("kind", kind),
    )
}

fun navigateToLogin(context: Context) {
    context.startActivity(Intent(context, LoginActivity::class.java))
}

/** 从设置里重新看一遍开屏（单次展开 OOBE）。 */
fun navigateToOnboarding(context: Context) {
    context.startActivity(
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra(MainActivity.EXTRA_FORCE_OOBE, true),
    )
}

fun navigateToHelp(context: Context) {
    context.startActivity(Intent(context, HelpActivity::class.java))
}

fun navigateToCredits(context: Context) {
    context.startActivity(Intent(context, CreditsActivity::class.java))
}

fun navigateToMySent(context: Context) {
    context.startActivity(Intent(context, MySentActivity::class.java))
}

internal fun navigateToSubmissions(context: Context, mid: Long) {
    if (mid > 0) context.startActivity(createRouteIntent(context, Route.Space(mid, submissions = true)))
}

fun navigateToSpace(context: Context, mid: Long) {
    if (mid <= 0) return
    context.startActivity(createRouteIntent(context, Route.Space(mid)))
}

fun navigateToFeed(
    context: Context, dynamic: com.aritxonly.bdfun.data.FeedItem,
    commentRoot: Long = 0L, commentTarget: Long = 0L,
) {
    context.startActivity(createRouteIntent(
        context, Route.Feed(dynamic.id, dynamic, commentRoot, commentTarget),
    ))
}

/** 列表项没带画面尺寸时，用后台预取缓存补上，详情页首帧就能按真实横竖屏排布。 */
internal fun VideoItem.withKnownVideoDimension(): VideoItem {
    if (videoWidth > 0 && videoHeight > 0) return this
    val dimension = runCatching { AppGraph.api.cachedVideoDimension(bvid) }.getOrNull() ?: return this
    return copy(extras = extras.copy(videoDimension = VideoDimension(dimension.width, dimension.height)))
}

fun navigateToVideo(context: Context, video: VideoItem, fromVideoPage: Boolean = false) {
    context.teakTapHaptic()
    val snapshot = video.withKnownVideoDimension()
    context.startActivity(createRouteIntent(context,
        Route.Video(snapshot.bvid, snapshot.aid, snapshot, fromVideoPage,
            seekMs = if (snapshot.extras.startPositionIsExplicit) snapshot.startPositionMs.coerceAtLeast(1L) else 0L,
            epId = snapshot.recommendationEpisodeId)))
}

/** 只有 BV 号时直接开播放页，由 VideoActivity 自己拉详情。 */
fun navigateToVideoByBvid(context: Context, bvid: String) {
    context.teakTapHaptic()
    context.startActivity(createRouteIntent(context, Route.Video(bvid = bvid)))
}

/**
 * 从消息页的回复 / 点赞通知回到原视频，并定位到对应评论。
 * 消息接口只给 aid 时，用本地 AV→BV 规则换算，避免再发一次网络请求。
 */
fun navigateToVideoAtComment(
    context: Context,
    aid: Long,
    bvid: String,
    title: String,
    rootRpid: Long,
    targetRpid: Long,
    seekMs: Long = 0L,
) {
    // 只用旧公式换算 32 位 av 号；64 位新 av 号（> Int.MAX_VALUE）必须让接口换 BV。
    val resolvedBvid = when {
        bvid.isNotBlank() -> bvid
        aid in 1L..Int.MAX_VALUE.toLong() ->
            com.aritxonly.bdfun.data.BiliApi.aidToBvid(aid)
        else -> ""
    }
    com.aritxonly.bdfun.data.LogCollector.record(
        "MSGVIDEO",
        "aid=$aid inBvid=$bvid resolved=$resolvedBvid root=$rootRpid target=$targetRpid",
    )
    if (aid <= 0L && resolvedBvid.isBlank()) {
        context.showToast("这条消息没有可打开的视频")
        return
    }
    val snapshot = if (resolvedBvid.isNotBlank()) VideoItem(
        bvid = resolvedBvid,
        aid = aid,
        title = title,
        cover = "",
        ownerName = "",
        ownerFace = "",
        ownerMid = 0L,
        play = 0L,
        danmaku = 0L,
        duration = 0,
        pubdate = 0L,
        extras = VideoItemExtras(
            startPositionMs = seekMs,
            videoDimension = runCatching { AppGraph.api.cachedVideoDimension(resolvedBvid) }.getOrNull()
                ?.let { VideoDimension(it.width, it.height) } ?: VideoDimension(),
        ),
    ) else null
    context.teakTapHaptic()
    context.startActivity(createRouteIntent(context, Route.Video(
        resolvedBvid, aid, snapshot,
        commentRoot = rootRpid.takeIf { it > 0L } ?: targetRpid,
        commentTarget = targetRpid, seekMs = seekMs,
    )))
}
/** roomId为0时沿用main的热门房间/本地占位回退。 */
fun navigateToLiveRoom(context: Context, roomId: Long = 0L) {
    context.startActivity(Intent(context, LiveRoomActivity::class.java)
        .putExtra(LiveRoomActivity.EXTRA_ROOM_ID, roomId))
}

/** 打开专栏正文（cv 号）。 */
fun navigateToArticle(context: Context, cvId: Long) {
    if (cvId <= 0L) return
    context.teakTapHaptic()
    ArticleActivity.open(context, cvId)
}

/** 打开 opus 图文；接口若回退到 cv 文章，文章页内部会自动转成 cv 加载。 */
fun navigateToOpusArticle(context: Context, opusId: String) {
    if (opusId.isBlank()) return
    context.teakTapHaptic()
    ArticleActivity.openOpus(context, opusId)
}

/** 历史记录按业务类型跳转：番剧/影视进 PGC 详情，直播进直播间，专栏进文章页。 */
fun openHistoryEntry(context: Context, entry: HistoryItem) {
    when (entry.historyCategory()) {
        HistoryCategory.Article -> {
            val cvId = if (entry.business.equals("article-list", ignoreCase = true)) entry.cid else entry.aid
            if (cvId > 0L) navigateToArticle(context, cvId)
            else context.showToast("这条专栏记录缺少文章标识")
        }
        HistoryCategory.Live -> if (entry.liveStatus == 1) navigateToLiveRoom(context, entry.aid)
            else context.showToast("直播未开播")
        HistoryCategory.Bangumi, HistoryCategory.Cinema -> {
            val seasonId = entry.historyKid.takeIf { it > 0L } ?: historySeasonId(entry.uri)
            when {
                seasonId > 0L -> openBangumi(context, seasonId, entry.epId)
                entry.epId > 0L -> navigateToVideo(context, entry.toVideoItem())
                entry.uri.isNotBlank() -> openInAppWebPage(context, entry.uri)
                else -> context.showToast("无法打开这条记录")
            }
        }
        else -> {
            val bvid = entry.bvid.ifBlank {
                if (entry.aid in 1L..Int.MAX_VALUE.toLong()) com.aritxonly.bdfun.data.BiliApi.aidToBvid(entry.aid) else ""
            }
            when {
                bvid.isNotBlank() -> navigateToVideo(context, entry.toVideoItem().copy(bvid = bvid))
                entry.uri.isNotBlank() -> openInAppWebPage(context, entry.uri)
                else -> context.showToast("这条记录已失效")
            }
        }
    }
}

private val historySeasonUri = Regex("/bangumi/play/ss(\\d+)")

private fun historySeasonId(uri: String): Long =
    historySeasonUri.find(uri)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
