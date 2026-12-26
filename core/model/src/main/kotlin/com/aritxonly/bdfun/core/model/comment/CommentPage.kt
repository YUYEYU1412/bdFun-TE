package com.aritxonly.bdfun.core.model.comment

data class CommentPage(
    val items: List<CommentItem>,
    val page: Int,
    val isEnd: Boolean,
    val total: Int,
    val threadRoot: CommentItem? = null,
    /** 主评论游标分页的下一页游标（`pagination_reply.next_offset`）；空串表示没有下一页。 */
    val nextCursor: String = "",
)
