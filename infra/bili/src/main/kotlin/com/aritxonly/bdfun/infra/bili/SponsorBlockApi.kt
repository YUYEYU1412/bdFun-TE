package com.aritxonly.bdfun.infra.bili

import com.aritxonly.bdfun.core.domain.normalizeSponsorServer
import com.aritxonly.bdfun.core.model.video.SponsorSegment
import com.aritxonly.bdfun.core.model.video.SponsorUserInfo
import com.aritxonly.bdfun.infra.bili.mapper.mapSponsorSegments
import com.aritxonly.bdfun.infra.bili.mapper.mapSponsorUserInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import com.aritxonly.bdfun.infra.bili.BILI_UA as UA

/**
 * 空降助手（BilibiliSponsorBlock）接口，服务器地址可在设置页修改：
 * - `GET  {server}/api/skipSegments?videoID=&cid=` 当前视频片段
 * - `GET  {server}/api/ready` 服务器状态
 * - `GET  {server}/api/userInfo?userID=&values=[...]` 个人统计
 * - `POST {server}/api/viewedVideoSponsorTime` 跳过上报（JSON `{"UUID": ...}`）
 */
internal suspend fun BiliApiContext.sponsorSegments(bvid: String, cid: Long, server: String): List<SponsorSegment> = withContext(Dispatchers.IO) {
    if (bvid.isBlank() || cid <= 0) return@withContext emptyList()
    val base = normalizeSponsorServer(server)
    val cacheKey = "$base|$bvid|$cid"
    sponsorSegments.get(cacheKey)?.let { return@withContext it }
    val result = cancellableCatching {
        val url = "$base/api/skipSegments?videoID=${URLEncoder.encode(bvid, "UTF-8")}&cid=$cid"
        val request = Request.Builder().url(url).header("User-Agent", UA).get().build()
        val text = http.await(request).use { response ->
            if (response.code == 404) return@cancellableCatching emptyList()
            if (!response.isSuccessful) error("空降助手请求失败: ${response.code}")
            response.body?.string().orEmpty()
        }
        mapSponsorSegments(text, cid)
    }.getOrNull() ?: return@withContext emptyList()
    sponsorSegments.put(cacheKey, result)
    result
}

internal suspend fun BiliApiContext.sponsorServerReady(server: String): Boolean = withContext(Dispatchers.IO) {
    val base = normalizeSponsorServer(server)
    cancellableCatching {
        val request = Request.Builder().url("$base/api/ready").header("User-Agent", UA).get().build()
        http.await(request).use { it.isSuccessful }
    }.getOrDefault(false)
}

internal suspend fun BiliApiContext.sponsorUserInfo(server: String, userId: String): SponsorUserInfo = withContext(Dispatchers.IO) {
    val base = normalizeSponsorServer(server)
    val values = URLEncoder.encode("""["viewCount","minutesSaved","segmentCount"]""", "UTF-8")
    val url = "$base/api/userInfo?userID=${URLEncoder.encode(userId, "UTF-8")}&values=$values"
    val request = Request.Builder().url(url).header("User-Agent", UA).get().build()
    http.await(request).use { response ->
        if (!response.isSuccessful) error("空降助手用户信息请求失败: ${response.code}")
        mapSponsorUserInfo(response.body?.string().orEmpty())
    }
}

internal suspend fun BiliApiContext.sponsorMarkViewed(server: String, uuid: String) {
    withContext(Dispatchers.IO) {
        val base = normalizeSponsorServer(server)
        val body = """{"UUID":${JSONObject.quote(uuid)}}""".toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url("$base/api/viewedVideoSponsorTime")
            .header("User-Agent", UA).post(body).build()
        http.await(request).use { response ->
            if (!response.isSuccessful) error("空降助手跳过上报失败: ${response.code}")
        }
    }
}
