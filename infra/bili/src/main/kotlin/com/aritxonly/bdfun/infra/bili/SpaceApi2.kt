package com.aritxonly.bdfun.infra.bili

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import com.aritxonly.bdfun.core.domain.*
import com.aritxonly.bdfun.core.model.video.*
import com.aritxonly.bdfun.core.model.comment.*
import com.aritxonly.bdfun.core.model.user.*
import com.aritxonly.bdfun.core.model.feed.*
import com.aritxonly.bdfun.core.model.message.*
import com.aritxonly.bdfun.core.model.library.*
import com.aritxonly.bdfun.infra.bili.mapper.*
import com.aritxonly.bdfun.infra.bili.BILI_APP_UA as APP_UA
import com.aritxonly.bdfun.infra.bili.encodeBiliParameter as encode

internal fun spaceVideoOrder(byPlay: Boolean) = if (byPlay) "click" else "pubdate"

internal suspend fun BiliApiContext.spaceVideos(mid: Long, page: Int, byPlay: Boolean): List<VideoItem> = withContext(Dispatchers.IO) {
    cancellableCatching {
        val data = dataRequest(
            "/x/space/wbi/arc/search",
            mapOf(
                "mid" to mid.toString(),
                "pn" to page.toString(),
                "ps" to "30",
                "order" to spaceVideoOrder(byPlay),
                "web_location" to "1550101",
                "dm_img_list" to "[]",
                "dm_img_str" to "V2ViR0wgMS4wIChPcGVuR0wgRVMgMi4wIENocm9taXVtKQ",
                "dm_cover_img_str" to "QU5HTEUgKE5WSURJQSwgTlZJRElBIEdlRm9yY2UgR1RYIDEwNjAgNkdCIERpcmVjdDNEMTEp",
                "dm_img_inter" to "{\"ds\":[],\"wh\":[0,0,0],\"of\":[0,0,0]}",
            ),
            signed = true,
            referer = "https://space.bilibili.com/$mid",
        )
        mapSpaceVideos(data, this@spaceVideos::parseSpaceVideo).also(::prefetchVideoDimensions)
    }.getOrThrow()
}

/** 空间图文投稿。 */

internal suspend fun BiliApiContext.spaceArticles(mid: Long, page: Int): List<SpaceArticle> =
    withContext(Dispatchers.IO) {
        cancellableCatching {
            val data = dataRequest(
                "/x/space/wbi/article",
                mapOf(
                    "mid" to mid.toString(),
                    "pn" to page.toString(),
                    "ps" to "20",
                    "sort" to "publish_time",
                ),
                signed = true,
                referer = "https://space.bilibili.com/$mid",
            )
            mapSpaceArticles(data)
        }.getOrDefault(emptyList())
    }

/** 空间追番。 */

internal suspend fun BiliApiContext.spaceBangumi(mid: Long, page: Int): List<SpaceBangumi> =
    withContext(Dispatchers.IO) {
        cancellableCatching {
            val data = dataRequest(
                "/x/space/bangumi",
                mapOf(
                    "mid" to mid.toString(),
                    "pn" to page.toString(),
                    "ps" to "30",
                ),
                referer = "https://space.bilibili.com/$mid",
            )
            mapSpaceBangumi(data)
        }.getOrDefault(emptyList())
    }

/** UP 主小店：mall.bilibili.com 的 App 签名 POST 接口，先取第一页 8 个。 */

internal suspend fun BiliApiContext.spaceShop(mid: Long): List<SpaceShopItem> = withContext(Dispatchers.IO) {
    cancellableCatching {
        val extras = mutableMapOf(
            "actionKey" to "appkey",
            "build" to "8430300",
            "mVersion" to "309",
            "mallVersion" to "8430300",
            "statistics" to
                "{\"appId\":1,\"platform\":3,\"version\":\"8.43.0\",\"abtest\":\"\"}",
        )
        signAppParams(extras)
        val query = extras.entries.joinToString("&") { (key, value) ->
            "${android.net.Uri.encode(key)}=${android.net.Uri.encode(value)}"
        }
        val body = JSONObject()
            .put("from", "cps_productTab_$mid")
            .put("searchAfter", 0)
            .put("msource", "cps_productTab_$mid")
            .put("pageSize", 8)
            .put("upMid", mid.toString())
            .toString()
        val request = Request.Builder()
            .url("https://mall.bilibili.com/community-hub/small_shop/feed/tab/item?$query")
            .post(body.toRequestBody("application/json".toMediaTypeOrNull()))
            .header("User-Agent", APP_UA)
            .header("Referer", "https://mall.bilibili.com/")
            .header("Origin", "https://mall.bilibili.com")
            .build()
        val root = http.executeOnce(request, tolerateEmptyBody = true)
        if (root.optInt("code", 0) != 0) return@cancellableCatching emptyList()
        val data = root.optJSONObject("data") ?: return@cancellableCatching emptyList()
        mapSpaceShop(data)
    }.getOrDefault(emptyList())
}

// ---------------------------------------------------------------- search

/**
 * 搜索词联想：PiliPlus 同款 s.search.bilibili.com/main/suggest。
 * 返回 term 作为真正提交的词，name 里可能带高亮 HTML，这里清洗掉。
 */

internal suspend fun BiliApiContext.userBrief(mid: Long): Pair<String, String>? = withContext(Dispatchers.IO) {
    cancellableCatching {
        val data = dataRequest(
            "/x/space/wbi/acc/info",
            mapOf("mid" to mid.toString()),
            signed = true,
        )
        readSpaceBrief(data)
    }.getOrNull()
}

internal suspend fun BiliApiContext.userIpLocation(mid: Long): String = withContext(Dispatchers.IO) {
    cancellableCatching {
        val data = dataRequest(
            "/x/space/wbi/acc/info",
            mapOf(
                "mid" to mid.toString(),
                "web_location" to "1550101",
            ),
            signed = true,
            referer = "https://space.bilibili.com/$mid",
        )
        readSpaceIpLocation(data)
    }.getOrDefault("")
}
