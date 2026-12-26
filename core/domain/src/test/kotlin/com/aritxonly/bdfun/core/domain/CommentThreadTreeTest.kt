package com.aritxonly.bdfun.core.domain

import com.aritxonly.bdfun.core.model.comment.CommentExtras
import com.aritxonly.bdfun.core.model.comment.CommentItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentThreadTreeTest {
    private val root = 1L

    private fun reply(
        id: Long, parent: Long, ctime: Long = id, dialog: Long = 0L, like: Int = 0,
    ) = CommentItem(
        rpid = id, uname = "u$id", avatar = "", message = "m$id", like = like, ctime = ctime,
        level = 0, replyCount = 0, isUp = false, isTop = false,
        extras = CommentExtras(root = root, parent = parent, dialog = dialog),
    )

    @Test fun flatRepliesAllSitAtDepthZeroInTimeOrder() {
        val tree = buildCommentThreadTree(
            listOf(reply(30, root, ctime = 3), reply(10, root, ctime = 1), reply(20, root, ctime = 2)),
            root,
        )
        assertEquals(listOf(10L, 20L, 30L), tree.nodes.map { it.rpid })
        assertTrue(tree.nodes.all { it.depth == 0 && it.parentRpid == 0L && !it.placeholder })
    }

    @Test fun nestedReplyGoesUnderTheReplyItAnswers() {
        val tree = buildCommentThreadTree(
            listOf(
                reply(10, root, ctime = 1),
                reply(20, root, ctime = 2),
                reply(11, 10, ctime = 3, dialog = 10),
                reply(12, 11, ctime = 4, dialog = 10),
            ),
            root,
        )
        // DFS 前序：10 及其子树，再到 20。
        assertEquals(listOf(10L, 11L, 12L, 20L), tree.nodes.map { it.rpid })
        assertEquals(listOf(0, 1, 2, 0), tree.nodes.map { it.depth })
        assertEquals(listOf(0L, 10L, 11L, 0L), tree.nodes.map { it.parentRpid })
        assertEquals(listOf(11L), tree.node(10)!!.children)
        assertEquals(listOf(12L), tree.node(11)!!.children)
        assertTrue(tree.node(20)!!.children.isEmpty())
    }

    @Test fun missingParentBecomesDeletedPlaceholderUnderItsDialog() {
        val tree = buildCommentThreadTree(
            listOf(
                reply(10, root, ctime = 1, dialog = 10),
                reply(11, 10, ctime = 2, dialog = 10),
                // 父评论 50 已删除，但它的 dialog 仍是 10。
                reply(51, 50, ctime = 3, dialog = 10),
            ),
            root,
        )
        val placeholder = tree.node(50)!!
        assertTrue(placeholder.placeholder)
        assertEquals(1, placeholder.depth)
        assertEquals(10L, placeholder.parentRpid)
        assertEquals(listOf(51L), placeholder.children)
        // 占位行排在真实子回复 11 之前（ctime 取最早子回复 51 的时间 3 与 11 的时间 2 比较后 11 在前）。
        assertEquals(listOf(10L, 11L, 50L, 51L), tree.nodes.map { it.rpid })
        assertEquals(listOf(0, 1, 1, 2), tree.nodes.map { it.depth })
    }

    @Test fun missingParentWithoutDialogFallsBackToRoot() {
        val tree = buildCommentThreadTree(
            listOf(reply(10, root, ctime = 1), reply(51, 50, ctime = 2)),
            root,
        )
        assertEquals(listOf(10L, 50L, 51L), tree.nodes.map { it.rpid })
        assertEquals(listOf(0, 0, 1), tree.nodes.map { it.depth })
        assertTrue(tree.node(50)!!.placeholder)
    }

    @Test fun placeholderTimeIsEarliestChildSoItSortsBeforeItsChildren() {
        val tree = buildCommentThreadTree(
            listOf(reply(10, root, ctime = 1), reply(51, 50, ctime = 5), reply(52, 50, ctime = 3)),
            root,
        )
        val placeholder = tree.node(50)!!
        assertEquals(3L, placeholder.item.ctime)
        assertEquals(listOf(52L, 51L), placeholder.children)
        assertEquals(listOf(10L, 50L, 52L, 51L), tree.nodes.map { it.rpid })
    }

    @Test fun collapseHidesWholeSubtreeAndExpandRestoresIt() {
        val tree = buildCommentThreadTree(
            listOf(
                reply(10, root, ctime = 1),
                reply(11, 10, ctime = 2, dialog = 10),
                reply(12, 11, ctime = 3, dialog = 10),
                reply(20, root, ctime = 4),
            ),
            root,
        )
        assertEquals(listOf(10L, 11L, 12L, 20L), tree.visibleNodes(emptySet()).map { it.rpid })
        assertEquals(listOf(10L, 20L), tree.visibleNodes(setOf(10L)).map { it.rpid })
        // 折叠 11 只摘掉 12，10 下的 11 仍然可见。
        assertEquals(listOf(10L, 11L, 20L), tree.visibleNodes(setOf(11L)).map { it.rpid })
        // 外层折叠时内层折叠状态不影响结果。
        assertEquals(listOf(10L, 20L), tree.visibleNodes(setOf(10L, 11L)).map { it.rpid })
        assertEquals(2, tree.visibleDescendantCount(10, emptySet()))
        assertEquals(1, tree.visibleDescendantCount(10, setOf(11L)))
        assertEquals(0, tree.visibleDescendantCount(20, emptySet()))
    }

    @Test fun duplicateAndSelfReferencingRepliesAreDroppedOrAttachedToRoot() {
        val tree = buildCommentThreadTree(
            listOf(
                reply(10, root, ctime = 1),
                reply(10, root, ctime = 9),
                reply(20, 20, ctime = 2),
                reply(root, root, ctime = 3),
            ),
            root,
        )
        assertEquals(listOf(10L, 20L), tree.nodes.map { it.rpid })
        assertEquals("m10", tree.node(10)!!.item.message)
        assertEquals(0, tree.node(20)!!.depth)
    }

    @Test fun cyclicParentLinksNeverHangAndOrphansAreDropped() {
        val tree = buildCommentThreadTree(
            listOf(
                reply(10, root, ctime = 1),
                reply(30, 31, ctime = 2),
                reply(31, 30, ctime = 3),
            ),
            root,
        )
        // 30/31 互相引用，从根走不到：整组丢弃，不挂到根层。
        assertEquals(listOf(10L), tree.nodes.map { it.rpid })
        assertNull(tree.node(30))
        assertNull(tree.node(31))
        assertTrue(tree.node(10)!!.children.isEmpty())
    }

    @Test fun childrenUseLikeOnlyForOrderingInsideTheSameParent() {
        val tree = buildCommentThreadTree(
            listOf(
                reply(10, root, ctime = 1, like = 1),
                reply(20, root, ctime = 2, like = 9),
                reply(11, 10, ctime = 3, dialog = 10),
            ),
            root,
        )
        // 层级树固定按时间排，不按热度重排，保证「谁回复谁」的顺序稳定。
        assertEquals(listOf(10L, 11L, 20L), tree.nodes.map { it.rpid })
        assertFalse(tree.node(20)!!.hasChildren)
    }

    @Test fun emptyReplyListProducesEmptyTree() {
        val tree = buildCommentThreadTree(emptyList(), root)
        assertTrue(tree.nodes.isEmpty())
        assertNull(tree.node(10))
        assertTrue(tree.visibleNodes(emptySet()).isEmpty())
        assertEquals(0, tree.visibleDescendantCount(10, emptySet()))
    }
}
