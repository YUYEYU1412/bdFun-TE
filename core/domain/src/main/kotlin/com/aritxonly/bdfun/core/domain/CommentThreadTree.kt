package com.aritxonly.bdfun.core.domain

import com.aritxonly.bdfun.core.model.comment.CommentExtras
import com.aritxonly.bdfun.core.model.comment.CommentItem

/**
 * 楼中楼层级树（对齐 PiliPlus `reply_reply/tree.dart`）。
 *
 * 服务端返回的回复是平铺的，只能靠 `parent`（被回复的评论 id）还原谁回复谁；
 * 父评论已删除时接口里不会再出现它，这里会合成一个「该评论已删除」占位节点，
 * 让它的子回复仍然缩进在原来的层级上，而不是散落到根层。
 */
data class CommentTreeNode(
    val item: CommentItem,
    /** 0 = 直接回复楼中楼根评论；每深一层 +1。 */
    val depth: Int,
    /** 父节点 rpid；0 表示挂在根评论下。 */
    val parentRpid: Long,
    /** 父评论缺失时合成的占位行（原评论已删除）。 */
    val placeholder: Boolean,
    /** 子节点 rpid，按（时间，rpid）升序。 */
    val children: List<Long>,
) {
    val rpid: Long get() = item.rpid
    val hasChildren: Boolean get() = children.isNotEmpty()
}

class CommentThreadTree internal constructor(
    val rootId: Long,
    /** 深度优先前序的全部节点（含占位节点）。 */
    val nodes: List<CommentTreeNode>,
) {
    private val index: Map<Long, Int> = nodes.withIndex().associate { (i, node) -> node.rpid to i }

    fun node(rpid: Long): CommentTreeNode? = index[rpid]?.let(nodes::get)

    fun hasChildren(rpid: Long): Boolean = node(rpid)?.hasChildren == true

    /** 当前展开状态下 [rpid] 下面可见的后代行数（不含自己）；折叠行据此显示「展开 N 条回复」。 */
    fun visibleDescendantCount(rpid: Long, collapsed: Set<Long>): Int {
        val start = index[rpid] ?: return 0
        val depth = nodes[start].depth
        var count = 0
        var i = start + 1
        while (i < nodes.size && nodes[i].depth > depth) {
            val node = nodes[i]
            count++
            i++
            if (node.hasChildren && node.rpid in collapsed) {
                while (i < nodes.size && nodes[i].depth > node.depth) i++
            }
        }
        return count
    }

    /**
     * 按折叠集合投影出当前可见行：折叠节点的整棵子树被摘掉。
     *
     * 节点是 DFS 前序，所以折叠节点后面紧跟它的全部后代（depth 更深），
     * 跳过它们直到遇到 depth 不大于它的下一行即可。
     */
    fun visibleNodes(collapsed: Set<Long>): List<CommentTreeNode> {
        if (collapsed.isEmpty()) return nodes
        val out = ArrayList<CommentTreeNode>(nodes.size)
        var i = 0
        while (i < nodes.size) {
            val node = nodes[i]
            out += node
            i++
            if (node.hasChildren && node.rpid in collapsed) {
                while (i < nodes.size && nodes[i].depth > node.depth) i++
            }
        }
        return out
    }

    companion object {
        /** 超过这个深度不再继续下钻，防止异常数据把层级撑爆。 */
        private const val MaxDepth = 64

        private val ReplyOrder = compareBy<CommentItem>({ it.ctime }, { it.rpid })

        fun build(replies: List<CommentItem>, rootId: Long): CommentThreadTree {
            val items = collectReplies(replies, rootId)
            if (items.isEmpty()) return CommentThreadTree(rootId, emptyList())
            val synthetic = synthesizeMissingParents(items, rootId)
            val children = attachChildren(items, rootId)
            return CommentThreadTree(rootId, flatten(children, synthetic, rootId))
        }

        /** 去重（保留首次出现），去掉根评论自身与非法 rpid。 */
        private fun collectReplies(replies: List<CommentItem>, rootId: Long): LinkedHashMap<Long, CommentItem> {
            val items = LinkedHashMap<Long, CommentItem>(replies.size)
            for (reply in replies) {
                if (reply.rpid <= 0L || reply.rpid == rootId) continue
                items.putIfAbsent(reply.rpid, reply)
            }
            return items
        }

        /**
         * 为被引用但不在列表里的 parent 合成占位节点，返回占位节点的 rpid 集合。
         *
         * 占位节点优先挂到子回复的 `dialog`（根评论下第一条回复）下面，
         * 没有可用的 dialog 时挂到根层；ctime 取最早子回复的时间，保证排序仍在子回复之前。
         */
        private fun synthesizeMissingParents(items: LinkedHashMap<Long, CommentItem>, rootId: Long): Set<Long> {
            val earliest = LinkedHashMap<Long, Long>()
            val anchors = HashMap<Long, Long>()
            for (reply in items.values) {
                val parent = reply.parent
                if (parent == 0L || parent == reply.rpid || parent == rootId || items.containsKey(parent)) continue
                val known = earliest[parent]
                if (known == null || reply.ctime < known) earliest[parent] = reply.ctime
                val dialog = reply.dialog
                if (dialog > 0L && dialog != parent && dialog != rootId && items.containsKey(dialog)) {
                    anchors.putIfAbsent(parent, dialog)
                }
            }
            for ((parent, ctime) in earliest) {
                val anchor = anchors[parent] ?: rootId
                items[parent] = placeholderItem(parent, rootId, anchor, ctime)
            }
            return earliest.keys
        }

        /** 按 parent 挂到各自父节点下；parent 缺失或自引用时退回根层，避免节点凭空消失。 */
        private fun attachChildren(
            items: Map<Long, CommentItem>,
            rootId: Long,
        ): HashMap<Long, MutableList<CommentItem>> {
            val children = HashMap<Long, MutableList<CommentItem>>()
            for (item in items.values) {
                val parent = item.parent
                val target = if (parent != item.rpid && items.containsKey(parent)) parent else rootId
                children.getOrPut(target) { ArrayList() } += item
            }
            return children
        }

        /** DFS 前序拍平；环上的节点（从根走不到）直接丢弃。 */
        private fun flatten(
            children: Map<Long, MutableList<CommentItem>>,
            synthetic: Set<Long>,
            rootId: Long,
        ): List<CommentTreeNode> {
            val visited = HashSet<Long>()
            val nodes = ArrayList<CommentTreeNode>()
            fun walk(item: CommentItem, depth: Int, parentRpid: Long) {
                if (depth > MaxDepth || !visited.add(item.rpid)) return
                val kids = children[item.rpid].orEmpty().sortedWith(ReplyOrder)
                nodes += CommentTreeNode(
                    item = item,
                    depth = depth,
                    parentRpid = parentRpid,
                    placeholder = item.rpid in synthetic,
                    children = kids.map { it.rpid },
                )
                for (kid in kids) walk(kid, depth + 1, item.rpid)
            }
            children[rootId].orEmpty().sortedWith(ReplyOrder).forEach { walk(it, 0, 0L) }
            return nodes
        }

        private fun placeholderItem(rpid: Long, rootId: Long, parent: Long, ctime: Long) = CommentItem(
            rpid = rpid,
            uname = "",
            avatar = "",
            message = "",
            like = 0,
            ctime = ctime,
            level = 0,
            replyCount = 0,
            isUp = false,
            isTop = false,
            extras = CommentExtras(root = rootId, parent = parent, dialog = parent),
        )
    }
}

fun buildCommentThreadTree(replies: List<CommentItem>, rootId: Long): CommentThreadTree =
    CommentThreadTree.build(replies, rootId)
