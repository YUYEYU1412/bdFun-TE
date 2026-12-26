package com.aritxonly.bdfun.infra.bili

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.aritxonly.bdfun.core.domain.*
import com.aritxonly.bdfun.core.model.video.*
import com.aritxonly.bdfun.core.model.comment.*
import com.aritxonly.bdfun.core.model.user.*
import com.aritxonly.bdfun.core.model.feed.*
import com.aritxonly.bdfun.core.model.message.*
import com.aritxonly.bdfun.core.model.library.*
import com.aritxonly.bdfun.infra.bili.mapper.*

internal suspend fun BiliApiContext.dynamicComments(id: String, page: Int = 1): CommentPage =
    withContext(Dispatchers.IO) {
        val data = dataRequest(
            "/x/v2/reply",
            mapOf(
                "type" to "17",
                "oid" to id,
                "pn" to page.toString(),
                "ps" to "20",
                "sort" to "2",
            ),
        )
        mapCommentPage(data, page, 0)
    }

internal suspend fun BiliApiContext.sendFeedComment(id: String, message: String): Boolean =
    withContext(Dispatchers.IO) {
        cancellableCatching {
            postRequest(
                "/x/v2/reply/add",
                mapOf(
                    "oid" to id,
                    "type" to "17",
                    "message" to message,
                    "plat" to "1",
                    "csrf" to csrf,
                ),
            )
            true
        }.getOrDefault(false)
    }

/**
 * App 聚合接口 /x/v2/space。
 * 头图、充电人数、IP 属地都在这一份返回里，避免为每个字段各发一次请求。
 */
