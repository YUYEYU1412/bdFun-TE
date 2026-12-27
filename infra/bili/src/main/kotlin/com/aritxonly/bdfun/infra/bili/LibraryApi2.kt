package com.aritxonly.bdfun.infra.bili

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import com.aritxonly.bdfun.core.domain.*
import com.aritxonly.bdfun.core.model.video.*
import com.aritxonly.bdfun.core.model.comment.*
import com.aritxonly.bdfun.core.model.user.*
import com.aritxonly.bdfun.core.model.feed.*
import com.aritxonly.bdfun.core.model.message.*
import com.aritxonly.bdfun.core.model.library.*
import com.aritxonly.bdfun.infra.bili.mapper.*

internal suspend fun BiliApiContext.enrichHistoryStats(items: List<HistoryItem>): List<HistoryItem> {
    if (items.isEmpty()) return items
    val missing = items.map { it.bvid }.filter { it.isNotBlank() }.distinct().filter { cachedVideoStat(it) == null }
    if (missing.isNotEmpty()) {
        val limiter = Semaphore(6)
        kotlinx.coroutines.coroutineScope {
            missing.forEach { bvid ->
                launch {
                    limiter.withPermit {
                        cancellableCatching {
                            val root = rawRequest(
                                "/x/web-interface/view",
                                mapOf("bvid" to bvid),
                            )
                            val stat = mapLibraryVideoStats(root)
                            if (stat != null) {
                                putVideoStat(bvid, stat)
                            }
                        }
                    }
                }
            }
        }
    }
    return items.map { item ->
        if (item.bvid.isBlank()) return@map item
        val cached = cachedVideoStat(item.bvid)
        if (cached == null) {
            item
        } else {
            item.copy(metrics = item.metrics.copy(
                play = cached.first.toInt(), danmaku = cached.second.toInt(), isCharge = item.isCharge || cached.third,
            ))
        }
    }
}

/** 稍后再看：/x/v2/history/toview，字段结构与历史记录接近。 */

internal suspend fun BiliApiContext.watchLater(): List<HistoryItem> = withContext(Dispatchers.IO) {
    val data = dataRequest("/x/v2/history/toview", emptyMap())
    mapWatchLater(data).also(::prefetchHistoryDimensions)
}

internal suspend fun BiliApiContext.favoriteFolders(): List<FavoriteFolder> = withContext(Dispatchers.IO) {
    val data = dataRequest(
        "/x/v3/fav/folder/created/list-all",
        mapOf("up_mid" to mid.toString()),
    )
    mapFavoriteFolders(data)
}

internal suspend fun BiliApiContext.favoriteVideos(folderId: Long): List<VideoItem> =
    favoriteVideosPage(folderId, 1).first

internal suspend fun BiliApiContext.favoriteVideosPage(folderId: Long, page: Int): Pair<List<VideoItem>, Boolean> =
    withContext(Dispatchers.IO) {
        val data = dataRequest(
            "/x/v3/fav/resource/list",
            mapOf(
                "media_id" to folderId.toString(),
                "pn" to page.toString(),
                "ps" to "20",
                "order" to "mtime",
                "type" to "0",
                "tid" to "0",
                "platform" to "web",
            ),
        )
        mapFavoriteVideos(data).also { (videos, _) -> prefetchVideoDimensions(videos) }
    }

internal suspend fun BiliApiContext.relationStat(mid: Long): Pair<Long, Long> = withContext(Dispatchers.IO) {
    val data = dataRequest("/x/relation/stat", mapOf("vmid" to mid.toString()))
    mapRelationStat(data)
}

/** 用户获赞总数（官方空间统计）。 */

internal suspend fun BiliApiContext.followings(): List<FollowedUser> = withContext(Dispatchers.IO) {
    val data = dataRequest(
        "/x/relation/followings",
        mapOf(
            "vmid" to mid.toString(),
            "pn" to "1",
            "ps" to "50",
            "order" to "desc",
            "order_type" to "attention",
        ),
    )
    mapFollowings(data)
}

/** 视频字幕列表：`/x/player/v2` 的 `subtitle.subtitles`（含 AI 字幕）。 */
