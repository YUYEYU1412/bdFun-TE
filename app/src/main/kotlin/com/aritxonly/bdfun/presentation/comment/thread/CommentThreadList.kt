package com.aritxonly.bdfun.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.core.domain.CommentThreadTree
import com.aritxonly.teakui.chrome.TeakListDivider
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CommentThreadList(render: CommentThreadRender) {
    CompositionLocalProvider(LocalCommentExpansion provides remember { CommentExpansionState() }) {
        CommentThreadItems(render)
    }
}

@Composable
private fun CommentThreadItems(render: CommentThreadRender) {
    val content = render.content
    val headerHeight = 46.dp
    val fullscreen = LocalFullscreenCommentPanel.current
    val horizontalPadding = commentListHorizontalPadding(render.layout.flatList)
    LazyColumn(
        state = render.listState,
        modifier = Modifier
            .fillMaxSize()
            .then(if (fullscreen) Modifier.padding(top = headerHeight) else Modifier)
            .nestedScroll(render.connection),
        contentPadding = PaddingValues(
            start = horizontalPadding,
            end = horizontalPadding,
            top = if (fullscreen) 8.dp else headerHeight + 8.dp,
            // 输入框统一用主评论区那个、画在楼中楼之上：列表尾部必须始终给它让位。
            bottom = 88.dp,
        ),
    ) {
        item(key = "thread-op") {
            CompositionLocalProvider(LocalCommentIndex provides -1) {
                CommentThreadParentCard(content.comment, content.comment, render.runtime, render.callbacks)
            }
        }
        item(key = "thread-head") {
            CommentThreadSortRow(content, render.callbacks.onToggleSort, render.callbacks.onToggleTree, flatList = render.layout.flatList)
        }
        if (content.treePending) item(key = "thread-tree-hint") { CommentThreadTreeHint(content, render.callbacks) }
        val tree = content.tree
        if (tree != null) threadTreeRows(render, tree) else threadFlatRows(render)
        if (content.loading) {
            item(key = "thread-loading") {
                Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                    com.aritxonly.teakui.chrome.TeakLoadingIndicator()
                }
            }
        }
    }
}

/** 层级模式：按树的可见行渲染，每行带缩进线和折叠控制。 */
private fun LazyListScope.threadTreeRows(render: CommentThreadRender, tree: CommentThreadTree) {
    val content = render.content
    val collapsed = render.transient.collapsed
    itemsIndexed(content.treeRows, key = { _, node -> node.rpid }) { index, node ->
        val placement = if (allowCommentPlacementAnimation()) Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
            else Modifier
        val nodeCollapsed = node.rpid in collapsed
        Column(placement) {
            CompositionLocalProvider(LocalCommentIndex provides index) {
                CommentThreadTreeRow(
                    node = node, threadRoot = content.comment, runtime = render.runtime,
                    callbacks = render.callbacks, transient = render.transient,
                    collapsed = nodeCollapsed,
                    hiddenCount = if (nodeCollapsed) tree.visibleDescendantCount(node.rpid, collapsed) else 0,
                )
            }
            if (render.layout.flatList && index < content.treeRows.lastIndex) {
                TeakListDivider(Modifier.fillMaxWidth(), horizontalInset = 12.dp)
            }
        }
    }
}

/** 平铺模式（或层级数据还没齐）：按接口顺序逐条渲染。 */
private fun LazyListScope.threadFlatRows(render: CommentThreadRender) {
    val replies = render.content.allReplies
    itemsIndexed(replies, key = { _, reply -> reply.rpid }) { index, reply ->
        val placement = if (allowCommentPlacementAnimation()) Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
            else Modifier
        Column(placement) {
            CompositionLocalProvider(LocalCommentIndex provides index) {
                CommentThreadReplyCard(reply, render.content.comment, render.runtime, render.callbacks)
            }
            if (render.layout.flatList && index < replies.lastIndex) {
                TeakListDivider(Modifier.fillMaxWidth(), horizontalInset = 12.dp)
            }
        }
    }
}

/** 层级模式需要全部回复都在本地：未加载完时提示并一键加载剩余页。 */
@Composable
private fun CommentThreadTreeHint(content: ThreadSheetContent, callbacks: ThreadSheetCallbacks) {
    val colors = MiuixTheme.colorScheme
    val total = content.comment.replyCount + content.extraCount
    val loaded = content.allReplies.size
    val text = when {
        content.loading -> "正在加载全部回复以显示层级…（已加载 $loaded / 共 $total 条）"
        total > loaded -> "还有 ${total - loaded} 条回复未加载 · 点此加载全部后显示层级关系"
        else -> "点此加载全部回复后显示层级关系"
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .then(
                if (content.loading) Modifier else Modifier.clickable(
                    interactionSource = null, indication = null, onClick = callbacks.onLoadAll,
                ),
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            color = colors.primary,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        )
    }
}
