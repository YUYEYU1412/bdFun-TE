package com.aritxonly.bdfun.infra.bili.mapper

import com.aritxonly.bdfun.core.model.video.*
import com.aritxonly.bdfun.core.model.user.*
import org.json.JSONObject
import org.json.JSONArray

internal fun mapVideoOnline(data: JSONObject): Pair<Long, String> = data.optLong("count", 0L) to data.s("total")

internal fun mapSubtitleTracks(data: JSONObject): List<SubtitleTrack> {
    val subtitle = data.optJSONObject("subtitle") ?: return emptyList()
    return subtitle.optJSONArray("subtitles").objects().mapNotNull { item ->
        val url = item.s("subtitle_url")
            .ifBlank { item.s("subtitle_url_v2") }
        if (url.isBlank()) return@mapNotNull null
        SubtitleTrack(
            id = item.s("id_str").ifBlank { item.s("id") }.ifBlank { item.s("lan") },
            label = item.s("lan_doc").ifBlank { item.s("lan") },
            url = if (url.startsWith("//")) "https:$url" else url,
            isAi = item.optInt("ai_type", 0) > 0 || item.optInt("type", 0) == 1 || item.s("lan").startsWith("ai"),
        )
    }
}

internal fun mapSubtitleCues(text: String): List<SubtitleCue> {
    val root = JSONObject(text)
    return root.optJSONArray("body").objects().mapNotNull { cue ->
        val content = cue.s("content").trim()
        if (content.isBlank()) return@mapNotNull null
        val start = cue.optDouble("from", Double.NaN)
        val end = cue.optDouble("to", Double.NaN)
        if (!start.isFinite() || !end.isFinite() || start < 0 || end <= start) return@mapNotNull null
        SubtitleCue((start * 1000).toLong(), (end * 1000).toLong(), content)
    }
}

/**
 * 解析空降助手片段列表：`actionType` 不再作为过滤条件（与 PiliPlus 一致，由类别设置决定行为）；
 * `full`（整片）与 `poi`（精彩时刻）片段的起止相同，由 `end <= start` 统一剔除；
 * 指定 [cid] 时只保留属于该分 P 的片段。
 */
internal fun mapSponsorSegments(text: String, cid: Long? = null): List<SponsorSegment> {
    val array = JSONArray(text)
    return buildList {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (cid != null && obj.optString("cid").toLongOrNull() != cid) continue
            val segment = obj.optJSONArray("segment") ?: continue
            if (segment.length() < 2) continue
            val start = (segment.optDouble(0, 0.0) * 1000.0).toLong()
            val end = (segment.optDouble(1, 0.0) * 1000.0).toLong()
            if (end <= start) continue
            add(
                SponsorSegment(
                    startMs = start,
                    endMs = end,
                    category = obj.optString("category"),
                    actionType = obj.optString("actionType", "skip"),
                    uuid = obj.optString("UUID"),
                ),
            )
        }
    }
}

/** 解析空降助手 `/api/userInfo` 返回的提交数、节省片段数与节省分钟数。 */
internal fun mapSponsorUserInfo(text: String): SponsorUserInfo {
    val obj = JSONObject(text)
    val minutes = obj.optDouble("minutesSaved", 0.0)
    return SponsorUserInfo(
        segmentCount = obj.optInt("segmentCount", 0),
        viewCount = obj.optInt("viewCount", 0),
        minutesSaved = if (minutes.isFinite() && minutes > 0.0) minutes else 0.0,
    )
}

internal fun mapCdnSampleUrl(data: JSONObject, isMcdnResource: (String) -> Boolean): String? {
    val rep = data.optJSONObject("dash")
        ?.optJSONArray("video")
        ?.objects()
        ?.firstOrNull()
        ?: return null
    val urls = buildList {
        add(rep.s("baseUrl").ifBlank { rep.s("base_url") })
        addAll(jsonStrings(rep.optJSONArray("backupUrl") ?: rep.optJSONArray("backup_url")))
    }.filter { it.isNotBlank() }
    // 优先用 /upgcxcode/ 形态的地址：mcdn 的 /vN/resource 地址换 host 会 403，不能用来测速。
    return urls.firstOrNull { it.contains("/upgcxcode/") && !isMcdnResource(it) }
        ?: urls.firstOrNull { it.contains("/upgcxcode/") }
        ?: urls.firstOrNull()
}
