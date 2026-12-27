package com.aritxonly.bdfun.core.domain

import com.aritxonly.bdfun.core.common.trimUrlTrailing

/** 从分享文案或 Intent 文本里取出第一条 B 站链接（含 bilibili:// scheme）。 */
private val biliLinkToken = Regex(
    "(?i)(?:https?://)?(?:[a-z0-9-]+\\.)*(?:bilibili\\.com|b23\\.tv|bili2233\\.cn)/[^\\s\\u3000<>\"']*" +
        "|bilibili://[^\\s\\u3000<>\"']*",
)

private val schemeBangumi = Regex("^bilibili://(?:bangumi/play/|pgc/play/)?(ep|ss)(\\d+)", RegexOption.IGNORE_CASE)
private val schemeLive = Regex("^bilibili://live/(\\d+)", RegexOption.IGNORE_CASE)
private val schemeArticle = Regex("^bilibili://(?:article/|read/cv)(\\d+)", RegexOption.IGNORE_CASE)
private val schemeOpus = Regex("^bilibili://(?:opus|dynamic)/(?:detail/)?(\\d+)", RegexOption.IGNORE_CASE)
private val schemeSpace = Regex("^bilibili://space/(\\d+)", RegexOption.IGNORE_CASE)

private val bangumiUrl = Regex("(?i)bilibili\\.com/bangumi/play/(ep|ss)(\\d+)")
private val liveUrl = Regex("(?i)live\\.bilibili\\.com/(?:h5/|blanc/)?(\\d+)")
private val articleUrl = Regex("(?i)bilibili\\.com/read/(?:cv|mobile/?\\?id=)(\\d+)")
private val opusUrl = Regex("(?i)(?:bilibili\\.com/(?:opus|dynamic)/|t\\.bilibili\\.com/)(?:detail/)?(\\d+)")
private val spaceUrl = Regex("(?i)space\\.bilibili\\.com/(\\d+)")

fun biliLinkTokenIn(text: String): String? =
    biliLinkToken.find(text)?.value?.let(::trimUrlTrailing)

/** 解析非视频类 B 站链接；视频链接由 resolveVideoLink 负责（含 av→BV 换算）。 */
fun parseBiliLink(text: String): VideoLinkResolution? {
    val token = biliLinkTokenIn(text) ?: return null
    if (token.startsWith("bilibili://", ignoreCase = true)) return parseBiliScheme(token)
    bangumiUrl.find(token)?.let { match ->
        val isEpisode = match.groupValues[1].equals("ep", ignoreCase = true)
        val id = match.groupValues[2].toLongOrNull() ?: return null
        return VideoLinkResolution.Pgc(seasonId = if (isEpisode) 0L else id, epId = if (isEpisode) id else 0L)
    }
    liveUrl.find(token)?.groupValues?.get(1)?.toLongOrNull()?.let { return VideoLinkResolution.Live(it) }
    articleUrl.find(token)?.groupValues?.get(1)?.toLongOrNull()?.let { return VideoLinkResolution.Article(it) }
    opusUrl.find(token)?.groupValues?.get(1)?.let { return VideoLinkResolution.Opus(it) }
    spaceUrl.find(token)?.groupValues?.get(1)?.toLongOrNull()?.let { return VideoLinkResolution.Space(it) }
    return null
}

private val seasonQuery = Regex("(?i)[?&](?:season_id|sid)=(\\d+)")

private fun parseBiliScheme(token: String): VideoLinkResolution? {
    schemeBangumi.find(token)?.let { match ->
        val isEpisode = match.groupValues[1].equals("ep", ignoreCase = true)
        val id = match.groupValues[2].toLongOrNull() ?: return null
        val querySeason = seasonQuery.find(token)?.groupValues?.get(1)?.toLongOrNull()
        return VideoLinkResolution.Pgc(seasonId = if (isEpisode) querySeason ?: 0L else id, epId = if (isEpisode) id else 0L)
    }
    schemeLive.find(token)?.groupValues?.get(1)?.toLongOrNull()?.let { return VideoLinkResolution.Live(it) }
    schemeArticle.find(token)?.groupValues?.get(1)?.toLongOrNull()?.let { return VideoLinkResolution.Article(it) }
    schemeOpus.find(token)?.groupValues?.get(1)?.let { return VideoLinkResolution.Opus(it) }
    schemeSpace.find(token)?.groupValues?.get(1)?.toLongOrNull()?.let { return VideoLinkResolution.Space(it) }
    return null
}

/** Intent 入口识别：视频、短链，以及可路由的番剧/直播/专栏/空间链接。 */
fun recognizesBiliLink(text: String): Boolean {
    if (recognizesVideoLink(text)) return true
    if (parseBiliLink(text) != null) return true
    val token = biliLinkTokenIn(text) ?: return false
    return token.startsWith("bilibili://video/", ignoreCase = true)
}
