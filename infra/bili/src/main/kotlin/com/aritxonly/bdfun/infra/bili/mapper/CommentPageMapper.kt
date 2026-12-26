package com.aritxonly.bdfun.infra.bili.mapper

import com.aritxonly.bdfun.core.model.comment.*
import org.json.JSONObject

internal fun mapCommentPage(data: JSONObject, page: Int, upMid: Long, includeTop: Boolean = true): CommentPage {
    val list = mutableListOf<CommentItem>()
    if (includeTop) data.optJSONArray("top")?.objects()?.forEach { list += parseComment(it, upMid, true) }
    data.optJSONArray("replies")?.objects()?.forEach { list += parseComment(it, upMid, false) }
    val pageData = data.optJSONObject("page")
    val count = pageData?.optInt("count") ?: 0
    return CommentPage(
        items = list.distinctBy { it.rpid },
        page = page,
        isEnd = page >= count,
        threadRoot = if (includeTop || page != 1) null else data.optJSONObject("root")
            ?.takeIf { it.optLong("rpid") > 0L }?.let { parseComment(it, upMid, false) },
        total = pageData?.optInt("acount") ?: 0,
    )
}

/**
 * 主评论接口 `/x/v2/reply/main`（未登录/隐私模式的无 Cookie 请求）：
 * 按 `cursor.pagination_reply.next_offset` 翻页，`cursor.is_end` 表示结束。
 * 置顶评论在 `top_replies`（数组）和 `top.upper`（UP 主置顶），旧接口的 `top` 数组在这里不再出现。
 */
internal fun mapCommentMainPage(data: JSONObject, cursor: String, upMid: Long): CommentPage {
    val list = mutableListOf<CommentItem>()
    data.optJSONArray("top_replies")?.objects()?.forEach { list += parseComment(it, upMid, true) }
    data.optJSONObject("top")?.optJSONObject("upper")
        ?.takeIf { it.optLong("rpid") > 0L }
        ?.let { list += parseComment(it, upMid, true) }
    data.optJSONArray("replies")?.objects()?.forEach { list += parseComment(it, upMid, false) }
    val cursorData = data.optJSONObject("cursor")
    val next = cursorData?.optJSONObject("pagination_reply")?.optString("next_offset").orEmpty()
    return CommentPage(
        items = list.distinctBy { it.rpid },
        page = 0,
        isEnd = cursorData?.optBoolean("is_end") ?: true,
        total = cursorData?.optInt("all_count") ?: 0,
        nextCursor = if (next.isNotBlank() && next != cursor) next else "",
    )
}
