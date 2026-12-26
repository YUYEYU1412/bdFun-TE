package com.aritxonly.bdfun.ui

import androidx.compose.runtime.Composable

@Composable
internal fun CommentThreadSortRow(
    content: ThreadSheetContent,
    onToggleSort: () -> Unit,
    onToggleTree: () -> Unit,
    flatList: Boolean = false,
) {
    val treeActive = content.treeMode
    CommentSortRow(
        total = content.comment.replyCount + content.extraCount,
        sortHot = content.sortHot,
        onSort = onToggleSort,
        flatList = flatList,
        treeActive = treeActive,
        onToggleTree = onToggleTree,
    )
}
