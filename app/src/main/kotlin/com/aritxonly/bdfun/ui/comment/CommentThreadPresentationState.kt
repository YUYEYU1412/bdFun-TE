package com.aritxonly.bdfun.ui

import androidx.compose.runtime.*

/**
 * 楼中楼窗口的瞬时编辑/高亮状态。
 *
 * 输入框与草稿已统一到主评论区的输入栏（`page.replyTarget` + 页面 composer），
 * 这里只保留楼中楼自己的高亮与菜单无关的展示状态。
 */
internal class CommentThreadPresentationStateHolder(initialTreeMode: Boolean = false) {
    var flashRpid by mutableLongStateOf(0L)
    /** 高亮序号；同一条回复再次定位/发送时也要重新闪灰。 */
    var flashSeq by mutableIntStateOf(0)
    var consumedFocusRpid by mutableLongStateOf(0L)
    /** 层级（线程化）展示开关：默认跟随「评论区模式」设置（原本=平铺），排序行的「层级/平铺」可临时切换。 */
    var treeMode by mutableStateOf(initialTreeMode)
    /** 已折叠的节点 rpid；折叠后其整棵子树不显示。 */
    var collapsed by mutableStateOf(emptySet<Long>())

    fun toggleCollapsed(rpid: Long) {
        collapsed = if (rpid in collapsed) collapsed - rpid else collapsed + rpid
    }
}

internal class CommentThreadMountStateHolder { var mounted by mutableStateOf(false) }
