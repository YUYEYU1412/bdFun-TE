package com.aritxonly.bdfun.infra.bili

import com.aritxonly.bdfun.core.domain.directVideoAid
import com.aritxonly.bdfun.core.domain.directVideoBvid
import com.aritxonly.bdfun.core.domain.biliLinkTokenIn
import com.aritxonly.bdfun.core.domain.normalizedShortVideoUrl
import com.aritxonly.bdfun.core.domain.parseBiliLink
import com.aritxonly.bdfun.core.domain.VideoLinkResolution
import java.net.HttpURLConnection
import java.net.URL

/**
 * 外部链接/剪贴板解析：BV、av 与短链（b23.tv / bili2233.cn）都走这里。
 * 短链最多跟 4 跳，超时 5 秒，失败静默返回 null（沿用原外部入口的边界）。
 */
fun resolveVideoLink(text: String, open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }): String? {
    directVideoBvid(text)?.let { return it }
    directVideoAid(text)?.let { return biliAidToBvid(it) }
    val short = normalizedShortVideoUrl(text) ?: return null
    return runCatching {
        var url = URL(short)
        repeat(4) {
            val conn = open(url).apply {
                instanceFollowRedirects = false
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            conn.connect()
            val location = conn.getHeaderField("Location")
            conn.disconnect()
            if (location.isNullOrBlank()) return@repeat
            url = URL(url, location)
            directVideoBvid(url.toString())?.let { return it }
            directVideoAid(url.toString())?.let { return biliAidToBvid(it) }
        }
        null
    }.getOrNull()
}

/** B 站客户端/网页「打开 App」常用 bilibili://video/{aid}、av{aid} 或 BV 号。 */
private val schemeVideoBvid = Regex("^bilibili://video/(BV[0-9A-Za-z]{10})(?:[/?#]|$)", RegexOption.IGNORE_CASE)
private val schemeVideoAid = Regex("^bilibili://video/(?:av)?(\\d+)(?:[/?#]|$)", RegexOption.IGNORE_CASE)

/** 解析任意可路由的 B 站链接：视频、番剧/影视、直播、专栏/opus、个人空间。 */
fun resolveBiliLink(text: String, open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }): VideoLinkResolution {
    directBiliResolution(text)?.let { return it }
    val short = normalizedShortVideoUrl(text) ?: return VideoLinkResolution.Unresolved
    return runCatching {
        var url = URL(short)
        repeat(4) {
            val conn = open(url).apply {
                instanceFollowRedirects = false
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            conn.connect()
            val location = conn.getHeaderField("Location")
            conn.disconnect()
            if (location.isNullOrBlank()) return@repeat
            url = URL(url, location)
            directBiliResolution(url.toString())?.let { return it }
        }
        VideoLinkResolution.Unresolved
    }.getOrDefault(VideoLinkResolution.Unresolved)
}

private fun directBiliResolution(text: String): VideoLinkResolution? {
    val token = biliLinkTokenIn(text)
    // bilibili:// 链接只看 path：h5awaken 等 query 里的 base64 可能碰巧包含 “BV+10位” 字样。
    if (token != null && token.startsWith("bilibili://", ignoreCase = true)) {
        val path = token.substringBefore('?').substringBefore('#')
        schemeVideoBvid.find(path)?.let { match ->
            return VideoLinkResolution.Resolved("BV" + match.groupValues[1].substring(2))
        }
        schemeVideoAid.find(path)?.groupValues?.get(1)?.toLongOrNull()?.let { aid ->
            val bvid = biliAidToBvid(aid)
            return if (bvid.isBlank()) VideoLinkResolution.Unresolved else VideoLinkResolution.Resolved(bvid)
        }
        return parseBiliLink(token)
    }
    // 普通网页链接同样只解析 path，避免 query 参数里的 base64 被误认成 BV 号。
    if (token != null) {
        val path = token.substringBefore('?').substringBefore('#')
        directVideoBvid(path)?.let { return VideoLinkResolution.Resolved(it) }
        directVideoAid(path)?.let { return VideoLinkResolution.Resolved(biliAidToBvid(it)) }
        parseBiliLink(token)?.let { return it }
        return null
    }
    directVideoBvid(text)?.let { return VideoLinkResolution.Resolved(it) }
    directVideoAid(text)?.let { return VideoLinkResolution.Resolved(biliAidToBvid(it)) }
    return parseBiliLink(text)
}
