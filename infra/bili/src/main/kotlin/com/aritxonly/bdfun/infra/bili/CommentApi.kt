package com.aritxonly.bdfun.infra.bili

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import com.aritxonly.bdfun.core.domain.*
import com.aritxonly.bdfun.core.model.video.*
import com.aritxonly.bdfun.core.model.comment.*
import com.aritxonly.bdfun.core.model.user.*
import com.aritxonly.bdfun.core.model.feed.*
import com.aritxonly.bdfun.core.model.message.*
import com.aritxonly.bdfun.core.model.library.*
import com.aritxonly.bdfun.infra.bili.mapper.*
import com.aritxonly.bdfun.infra.bili.BILI_API as API
import com.aritxonly.bdfun.infra.bili.BILI_UA as UA
import com.aritxonly.bdfun.infra.bili.encodeBiliParameter as encode
import com.aritxonly.bdfun.infra.bili.biliImage as image

internal suspend fun BiliApiContext.comments(
    aid: Long,
    page: Int,
    upMid: Long = 0,
    sort: Int = 2,
): CommentPage = commentsByOid(aid.toString(), 1, page, upMid, sort)

/**
 * 通用评论区：视频用 type=1 + aid，动态用 type=17 + id_str。
 * 两条路只是 oid/type 不同，解析和分页完全一致。
 */

internal suspend fun BiliApiContext.commentsByOid(
    oid: String,
    type: Int,
    page: Int,
    upMid: Long = 0,
    sort: Int = 2,
): CommentPage = withContext(Dispatchers.IO) {
    val data = dataRequest(
        "/x/v2/reply",
        mapOf(
            "type" to type.toString(),
            "oid" to oid,
            "pn" to page.toString(),
            "ps" to "20",
            "sort" to sort.toString(),
        ),
    )
    mapCommentPage(data, page, upMid)
}

/**
 * 未登录/隐私模式的评论列表（`/x/v2/reply/main` + `pagination_str` 游标）。
 *
 * B 站现在对带 Cookie（buvid）的匿名主评论请求只返回 3 条并直接 `is_end=true`；
 * 按 PiliPlus 的匿名请求做法：完全不带 Cookie、用 Dart UA 与基础头，才能拿到完整 20 条/页。
 * mode=3 按热度、mode=2 按时间；翻页用上一页 `cursor.pagination_reply.next_offset` 作为 offset。
 */
internal const val GUEST_COMMENT_UA = "Dart/3.5 (dart:io)"
/** 匿名评论的 UA 候选：B 站按 UA 放行（3.5/3.6 可，3.7/curl/okhttp 会被 -352），首个被风控时换下一个重试。 */
private val GUEST_COMMENT_UAS = listOf(GUEST_COMMENT_UA, "Dart/3.6 (dart:io)")

internal suspend fun BiliApiContext.guestCommentsByOid(
    oid: String,
    type: Int,
    offset: String,
    sortHot: Boolean,
    upMid: Long = 0,
): CommentPage = withContext(Dispatchers.IO) {
    val pagination = JSONObject().put("offset", offset).toString()
    val query = listOf(
        "oid" to oid,
        "type" to type.toString(),
        "pagination_str" to pagination,
        "mode" to if (sortHot) "3" else "2",
    ).joinToString("&") { (key, value) -> "${encode(key)}=${encode(value)}" }
    var riskError: BiliException? = null
    for (userAgent in GUEST_COMMENT_UAS) {
        val request = Request.Builder()
            .url("$API/x/v2/reply/main?$query")
            .header("User-Agent", userAgent)
            .header("Referer", "https://www.bilibili.com/")
            .header("env", "prod")
            .header("app-key", "android64")
            .header("x-bili-aurora-zone", "sh001")
            .header("Accept", "application/json, text/plain, */*")
            .get()
            .build()
        try {
            val root = guestHttp.execute(request, "GET", tolerateEmptyBody = false)
            val code = root.optInt("code", 0)
            if (code != 0) throw BiliException(code, apiMessage(code, root.optString("message")))
            return@withContext mapCommentMainPage(root.optJSONObject("data") ?: JSONObject(), offset, upMid)
        } catch (e: BiliException) {
            if (e.code != -352 && e.code != -412) throw e
            riskError = e
        }
    }
    throw riskError ?: BiliException(-1, "评论加载失败")
}

internal suspend fun BiliApiContext.replies(aid: Long, root: Long, page: Int = 1, upMid: Long = 0): CommentPage =
    repliesByOid(aid.toString(), 1, root, page, upMid)

internal suspend fun BiliApiContext.repliesByOid(
    oid: String,
    type: Int,
    root: Long,
    page: Int = 1,
    upMid: Long = 0,
    @Suppress("UNUSED_PARAMETER") sortTime: Boolean = false,
): CommentPage = withContext(Dispatchers.IO) {
    val data = dataRequest(
        "/x/v2/reply/reply",
        mapOf(
            "oid" to oid,
            "type" to type.toString(),
            "root" to root.toString(),
            "pn" to page.toString(),
            "ps" to "20",
        ),
    )
    mapCommentPage(data, page, upMid, includeTop = false)
}

internal suspend fun BiliApiContext.addComment(
    aid: Long,
    message: String,
    root: Long = 0,
    parent: Long = 0,
    pictures: String? = null,
    atNameToMid: Map<String, Long> = emptyMap(),
): Long? = addCommentByOid(aid.toString(), 1, message, root, parent, pictures, atNameToMid)

internal suspend fun BiliApiContext.addCommentByOid(
    oid: String,
    type: Int,
    message: String,
    root: Long = 0,
    parent: Long = 0,
    pictures: String? = null,
    atNameToMid: Map<String, Long> = emptyMap(),
    syncToDynamic: Boolean = false,
): Long? = withContext(Dispatchers.IO) {
    val params = mutableMapOf(
        "oid" to oid,
        "type" to type.toString(),
        "message" to message,
        "plat" to "1",
        "csrf" to csrf,
    )
    if (syncToDynamic) params["sync_to_dynamic"] = "1"
    if (root > 0) params["root"] = root.toString()
    if (parent > 0) params["parent"] = parent.toString()
    if (!pictures.isNullOrBlank()) params["pictures"] = pictures
    // 回复楼里的某个人时，让正文里的「@某人」变成真正的提及：对方会收到 @ 通知，
    // 客户端里这段文字也能点进对方主页。官方网页和 PiliPlus 都带这个字段。
    if (atNameToMid.isNotEmpty()) {
        params["at_name_to_mid"] = JSONObject(atNameToMid.filterValues { it > 0L }).toString()
    }
    val data = postRequest("/x/v2/reply/add", params, tolerateEmptyBody = false)
    data.l("rpid").takeIf { it > 0 }
        ?: data.optJSONObject("reply")?.l("rpid")?.takeIf { it > 0 }
        ?: 0L
}

/** 上传评论图片，返回可直接塞进 `pictures` 的 JSON；失败返回 null。 */

internal suspend fun BiliApiContext.uploadCommentImage(uri: android.net.Uri): String? = withContext(Dispatchers.IO) {
    cancellableCatching {
        val resolver = appContext.contentResolver
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@cancellableCatching null
        val mime = resolver.getType(uri) ?: "image/jpeg"
        val extension = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "jpg"
        // 只读图片头拿宽高：整张解码一张几十兆的照片只为两个数字，很容易 OOM。
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val width = bounds.outWidth.coerceAtLeast(0)
        val height = bounds.outHeight.coerceAtLeast(0)
        val body = okhttp3.MultipartBody.Builder()
            .setType(okhttp3.MultipartBody.FORM)
            .addFormDataPart(
                "file_up",
                "image.$extension",
                bytes.toRequestBody(mime.toMediaTypeOrNull()),
            )
            .addFormDataPart("csrf", csrf)
            .addFormDataPart("category", "daily")
            .addFormDataPart("biz", "new_dyn")
            .build()
        val request = Request.Builder()
            .url("$API/x/dynamic/feed/draw/upload_bfs")
            .header("User-Agent", UA)
            .header("Referer", "https://www.bilibili.com/")
            .header("Origin", "https://www.bilibili.com")
            .post(body)
            .build()
        val json = http.await(request).use { response ->
            val text = response.body?.string().orEmpty()
            if (text.isBlank()) return@use null
            JSONObject(text)
        } ?: return@cancellableCatching null
        if (json.optInt("code", 0) != 0) return@cancellableCatching null
        val data = json.optJSONObject("data") ?: return@cancellableCatching null
        val url = data.s("image_url").ifBlank { data.s("url") }
        if (url.isBlank()) return@cancellableCatching null
        org.json.JSONArray().put(JSONObject().apply {
            put("img_src", url)
            put("img_width", data.optInt("image_width", width))
            put("img_height", data.optInt("image_height", height))
            put("img_size", data.optDouble("img_size", bytes.size / 1024.0))
        }).toString()
    }.getOrNull()
}

/** 发送弹幕（videoup 的普通滚动弹幕）。 */

internal suspend fun BiliApiContext.likeComment(aid: Long, rpid: Long, like: Boolean): Boolean =
    likeCommentByOid(aid.toString(), 1, rpid, like)

internal suspend fun BiliApiContext.likeCommentByOid(
    oid: String,
    type: Int,
    rpid: Long,
    like: Boolean,
): Boolean = withContext(Dispatchers.IO) {
    postRequest(
        "/x/v2/reply/action",
        mapOf(
            "oid" to oid,
            "type" to type.toString(),
            "rpid" to rpid.toString(),
            "action" to if (like) "1" else "0",
            "csrf" to csrf,
        ),
    )
    true
}

internal suspend fun BiliApiContext.reportComment(aid: Long, rpid: Long, reason: Int = 1): Boolean =
    reportCommentByOid(aid.toString(), 1, rpid, reason)

internal suspend fun BiliApiContext.reportCommentByOid(
    oid: String,
    type: Int,
    rpid: Long,
    reason: Int = 1,
): Boolean = withContext(Dispatchers.IO) {
    postRequest(
        "/x/v2/reply/report",
        mapOf(
            "oid" to oid,
            "type" to type.toString(),
            "rpid" to rpid.toString(),
            "reason" to reason.toString(),
            "csrf" to csrf,
        ),
    )
    true
}

/** 删除自己发出的评论。 */

internal suspend fun BiliApiContext.deleteComment(aid: Long, rpid: Long): Boolean =
    deleteCommentByOid(aid.toString(), 1, rpid)

internal suspend fun BiliApiContext.deleteCommentByOid(oid: String, type: Int, rpid: Long): Boolean =
    withContext(Dispatchers.IO) {
    postRequest(
        "/x/v2/reply/del",
        mapOf(
            "oid" to oid,
            "type" to type.toString(),
            "rpid" to rpid.toString(),
            "csrf" to csrf,
        ),
    )
    true
}

/** 拉黑（加入黑名单）。 */

internal suspend fun BiliApiContext.blockUser(mid: Long): Boolean = withContext(Dispatchers.IO) {
    postRequest(
        "/x/relation/modify",
        mapOf(
            "fid" to mid.toString(),
            "act" to "5",
            "re_src" to "11",
            "csrf" to csrf,
        ),
    )
    true
}

/** 评论表情面板（需要登录；失败时返回空列表，界面回退到系统 emoji）。 */

internal suspend fun BiliApiContext.replyEmotes(): List<EmoteItem> = withContext(Dispatchers.IO) {
    cancellableCatching {
        val data = dataRequest(
            "/x/emote/user/panel/web",
            mapOf("business" to "reply"),
        )
        mapReplyEmotes(data)
    }.getOrDefault(emptyList())
}
