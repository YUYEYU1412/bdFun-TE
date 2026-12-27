package com.aritxonly.bdfun.infra.bili

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import com.aritxonly.bdfun.core.model.article.*
import com.aritxonly.bdfun.infra.bili.mapper.*
import com.aritxonly.bdfun.infra.bili.cleanBiliHtml as cleanHtml
import com.aritxonly.bdfun.infra.bili.BILI_API as API
import com.aritxonly.bdfun.infra.bili.BILI_UA as UA

internal suspend fun BiliApiContext.articleDetail(cvId: Long): ArticleDetail? = withContext(Dispatchers.IO) {
    if (cvId <= 0L) return@withContext null
    cancellableCatching {
        val data = dataRequest(
            "/x/article/view",
            mapOf(
                "id" to cvId.toString(),
                "gaia_source" to "main_web",
                "web_location" to "333.976",
            ),
            referer = "https://www.bilibili.com/read/cv$cvId",
        )
        mapArticleDetail(data)
    }.getOrNull()
}

internal suspend fun BiliApiContext.opusArticle(opusId: String): ArticleDetail? = withContext(Dispatchers.IO) {
    if (opusId.isBlank()) return@withContext null
    cancellableCatching {
        val data = dataRequest(
            "/x/polymer/web-dynamic/v1/opus/detail",
            mapOf(
                "id" to opusId,
                "timezone_offset" to "-480",
                "features" to "itemOpusStyle,opusBigCover,onlyfansVote",
            ),
            referer = "https://www.bilibili.com/opus/$opusId",
        )
        val fallbackId = data.optJSONObject("fallback")?.s("id").orEmpty().toLongOrNull()
        if (data.optJSONObject("item") == null && fallbackId != null && fallbackId > 0L) {
            articleDetail(fallbackId)
        } else {
            mapOpusArticle(data)
        }
    }.getOrNull()
}

internal suspend fun BiliApiContext.searchArticles(keyword: String, page: Int = 1): List<SearchArticleItem> =
    withContext(Dispatchers.IO) {
        val data = dataRequest(
            "/x/web-interface/wbi/search/type",
            mapOf(
                "search_type" to "article",
                "keyword" to keyword,
                "page" to page.toString(),
                "page_size" to "20",
                "platform" to "pc",
                "web_location" to "1430654",
            ),
            signed = true,
        )
        mapSearchArticles(data, ::cleanHtml)
    }

internal suspend fun BiliApiContext.articleInfo(cvId: Long): ArticleInteractionInfo? = withContext(Dispatchers.IO) {
    if (cvId <= 0L) return@withContext null
    cancellableCatching {
        val data = dataRequest(
            "/x/article/viewinfo",
            mapOf(
                "id" to cvId.toString(),
                "mobi_app" to "pc",
                "from" to "web",
                "gaia_source" to "main_web",
            ),
            signed = true,
            referer = "https://www.bilibili.com/read/cv$cvId",
        )
        mapArticleInteractionInfo(data)
    }.getOrNull()
}

internal suspend fun BiliApiContext.articleFavorite(cvId: Long, saved: Boolean): Boolean = withContext(Dispatchers.IO) {
    if (cvId <= 0L) return@withContext false
    cancellableCatching {
        postRequest(
            if (saved) "/x/article/favorites/add" else "/x/article/favorites/del",
            mapOf("id" to cvId.toString(), "csrf" to csrf),
        )
        true
    }.getOrDefault(false)
}

/** opus 收藏走社区通用动作：action 3 收藏 / 4 取消收藏。 */
internal suspend fun BiliApiContext.communityAction(opusId: String, action: Int): Boolean = withContext(Dispatchers.IO) {
    if (opusId.isBlank()) return@withContext false
    cancellableCatching {
        ensureBuvid()
        val body = JSONObject()
            .put("entity", JSONObject().put("object_id_str", opusId).put("type", JSONObject().put("biz", 2)))
            .put("action", action)
            .toString()
        val request = Request.Builder()
            .url("$API/x/community/cosmo/interface/simple_action?csrf=$csrf")
            .header("User-Agent", UA)
            .header("Referer", "https://www.bilibili.com/")
            .header("Origin", "https://www.bilibili.com")
            .header("Content-Type", "application/json")
            .post(body.toRequestBody("application/json".toMediaTypeOrNull()))
            .build()
        http.await(request).use { response ->
            val text = response.body?.string().orEmpty()
            if (text.isBlank()) throw BiliException(-1, "服务器返回为空")
            val json = JSONObject(text)
            val code = json.optInt("code", 0)
            if (code != 0) throw BiliException(code, apiMessage(code, json.optString("message")))
        }
        true
    }.getOrDefault(false)
}
