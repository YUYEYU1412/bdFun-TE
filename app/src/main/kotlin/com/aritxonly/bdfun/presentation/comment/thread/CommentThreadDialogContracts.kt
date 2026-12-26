package com.aritxonly.bdfun.ui

import com.aritxonly.bdfun.core.model.comment.CommentItem

internal data class ThreadSheetContent(
    val comment: CommentItem, val allReplies: List<CommentItem>, val extraCount: Int,
    val loading: Boolean, val end: Boolean, val sortHot: Boolean,
    /** 层级树：仅在开启层级模式且回复全部加载完时存在。 */
    val tree: com.aritxonly.bdfun.core.domain.CommentThreadTree? = null,
    /** 当前折叠状态下可见的层级行（tree 为空时为空）。 */
    val treeRows: List<com.aritxonly.bdfun.core.domain.CommentTreeNode> = emptyList(),
    /** 已开启层级模式但回复还没加载完，列表顶部显示「加载全部回复」提示。 */
    val treePending: Boolean = false,
    /** 层级模式开关（即使回复为空也按用户选择显示切换文案）。 */
    val treeMode: Boolean = false,
)
internal data class ThreadSheetLayout(
    val progress: Float, val minTopPx: Float, val playerBottomDp: androidx.compose.ui.unit.Dp?,
    val paneWidth: androidx.compose.ui.unit.Dp?, val imeVisible: Boolean, val navBottom: androidx.compose.ui.unit.Dp,
    /** 主评论区是否是「视频详情平铺」布局；展开页左右留白要跟着它走。 */
    val flatList: Boolean = false,
)
internal class ThreadSheetCallbacks(
    val onDismiss: () -> Unit, val onToggleSort: () -> Unit,
    val onLike: (CommentItem) -> Unit,
    /** 层级 / 平铺切换；开启层级且回复未加载完时由页面决定是否先确认并加载全部。 */
    val onToggleTree: () -> Unit = {},
    /** 加载剩余全部回复（可能多页）；页面负责确认弹窗与加载循环。 */
    val onLoadAll: () -> Unit = {},
)

internal data class CommentThreadRender(
    val runtime: CommentPageRuntime,
    val content: ThreadSheetContent, val layout: ThreadSheetLayout,
    val transient: CommentThreadPresentationStateHolder,
    val listState: androidx.compose.foundation.lazy.LazyListState,
    val connection: androidx.compose.ui.input.nestedscroll.NestedScrollConnection,
    val callbacks: ThreadSheetCallbacks,
)
