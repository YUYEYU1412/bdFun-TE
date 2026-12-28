package com.aritxonly.bdfun.infra.bili

import com.aritxonly.bdfun.core.model.pgc.CollectedSeason
import com.aritxonly.bdfun.core.model.pgc.CollectedSeasonPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 追更「合集」分类：收藏的合集列表（`/x/v3/fav/folder/collected/list`）。
 * 必须带 `platform=web`，否则只返回收藏夹、不含合集；合集条目的 `type` 为 21。
 */
internal suspend fun BiliApiContext.collectedSeasons(page: Int = 1, pageSize: Int = 20): CollectedSeasonPage =
    withContext(Dispatchers.IO) {
        if (!isLoggedIn || mid <= 0L) return@withContext CollectedSeasonPage()
        cancellableCatching {
            val data = dataRequest(
                "/x/v3/fav/folder/collected/list",
                mapOf(
                    "up_mid" to mid.toString(),
                    "pn" to page.toString(),
                    "ps" to pageSize.toString(),
                    "platform" to "web",
                ),
                referer = "https://www.bilibili.com/",
            )
            val list = data.optJSONArray("list") ?: return@cancellableCatching CollectedSeasonPage()
            val items = (0 until list.length()).mapNotNull { index ->
                val item = list.optJSONObject(index) ?: return@mapNotNull null
                if (item.optInt("type") != COLLECTED_SEASON_TYPE) return@mapNotNull null
                val id = item.optLong("id")
                if (id <= 0L) return@mapNotNull null
                val upper = item.optJSONObject("upper")
                CollectedSeason(
                    id = id,
                    mid = upper?.optLong("mid") ?: 0L,
                    title = item.optString("title"),
                    cover = item.optString("cover"),
                    count = item.optInt("media_count"),
                    upperName = upper?.optString("name").orEmpty(),
                )
            }
            CollectedSeasonPage(items = items, total = data.optInt("count", 0), hasMore = data.optBoolean("has_more", false))
        }.getOrDefault(CollectedSeasonPage())
    }

private const val COLLECTED_SEASON_TYPE = 21
