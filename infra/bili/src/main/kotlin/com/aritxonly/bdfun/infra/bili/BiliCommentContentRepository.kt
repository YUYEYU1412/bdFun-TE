package com.aritxonly.bdfun.infra.bili

import com.aritxonly.bdfun.core.domain.*
import com.aritxonly.bdfun.core.model.comment.CommentPage

/**
 * 主评论分页：
 * - 未登录 / 隐私模式：走不带 Cookie 的 guest `/x/v2/reply/main`（带 buvid 的匿名请求会被限制成 3 条），
 *   按 `pagination_reply.next_offset` 翻页；上层仍按页码请求，这里把页码翻译成 offset 链。
 * - 已登录且未开隐私模式：走旧接口 `/x/v2/reply`（登录态完整 20 条/页）。
 * - 楼中楼：`/x/v2/reply/reply`，匿名/登录都完整。
 */
class BiliCommentContentRepository(private val backend: BiliBackend) : CommentContentRepository {
    private data class CursorKey(val oid: String, val type: Int, val sortHot: Boolean)

    private class CursorChain {
        val offsetByPage = mutableMapOf(1 to "")
    }

    private val chains = object : LinkedHashMap<CursorKey, CursorChain>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CursorKey, CursorChain>?) = size > 64
    }

    override suspend fun page(query: CommentQuery, page: Int) = biliOutcome {
        if (query.root > 0) {
            backend.repliesByOid(query.oid, query.type, query.root, page, query.upMid, !query.sortHot)
        } else if (backend.guestComments) {
            guestPage(query, page)
        } else {
            backend.commentsByOid(query.oid, query.type, page, query.upMid, if (query.sortHot) 2 else 0)
        }
    }

    private suspend fun guestPage(query: CommentQuery, page: Int): CommentPage {
        val key = CursorKey(query.oid, query.type, query.sortHot)
        val offset = synchronized(chains) {
            val chain = if (page <= 1) CursorChain().also { chains[key] = it } else chains[key]
            chain?.offsetByPage?.get(page)
        }
        // 链断了（中间页没成功过/缓存淘汰）：明确报错让用户下拉刷新，不能回退旧接口——
        // 匿名旧接口只有 3 条，会再次出现「评论区不完整」。
        if (offset == null) throw BiliException(-1, "评论列表已过期，请下拉刷新")
        val result = backend.guestCommentsByOid(query.oid, query.type, offset, query.sortHot, query.upMid)
        val next = result.nextCursor
        if (next.isNotBlank()) {
            synchronized(chains) { chains[key]?.offsetByPage?.put(page + 1, next) }
        }
        // 服务端说没到底却没给下一页游标：按到底处理，避免下一页撞上「链断了」报错。
        val pageResult = if (!result.isEnd && next.isBlank()) result.copy(isEnd = true) else result
        return pageResult.copy(page = page)
    }

    override suspend fun post(post: CommentPost) = biliOutcome {
        backend.addCommentByOid(
            post.query.oid, post.query.type, post.text, post.root, post.parent,
            post.pictures, post.atNameToMid, post.syncToDynamic,
        )
    }
    override suspend fun like(query: CommentQuery, rpid: Long, liked: Boolean) = biliOutcome {
        backend.likeCommentByOid(query.oid, query.type, rpid, liked); Unit
    }
    override suspend fun report(query: CommentQuery, rpid: Long) = biliOutcome {
        backend.reportCommentByOid(query.oid, query.type, rpid); Unit
    }
    override suspend fun delete(query: CommentQuery, rpid: Long) = biliOutcome {
        backend.deleteCommentByOid(query.oid, query.type, rpid); Unit
    }
    override suspend fun block(mid: Long) = biliOutcome { backend.blockUser(mid); Unit }
}
