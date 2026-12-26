package com.aritxonly.bdfun.ui

import com.aritxonly.bdfun.design.Motion
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.core.domain.buildCommentThreadTree
import com.aritxonly.bdfun.core.model.comment.CommentItem
import com.aritxonly.teakui.chrome.TeakMotion
import com.aritxonly.teakui.modal.AlertDialog
import com.aritxonly.teakui.modal.TextButton
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun rememberCommentThreadProgress(visible: Boolean, animationsEnabled: Boolean = TeakMotion.enabled): State<Float> =
    animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (!animationsEnabled) snap() else if (visible) {
            Motion.tween(288, easing = CubicBezierEasing(0.22f, 0.56f, 0.28f, 1f))
        } else {
            Motion.tween(248, easing = CubicBezierEasing(0.38f, 0f, 0.34f, 1f))
        },
        label = "commentThreadProgress",
    )

/** 展开窗口继续跟随播放器底边。 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun CommentThreadSheet(
    input: CommentThreadInput, viewport: CommentThreadViewport, navigation: CommentThreadNavigation,
    runtime: CommentPageRuntime,
    /** 和主评论区同一套左右留白：视频详情是平铺列表（4dp），其它入口 12dp。 */
    flatList: Boolean = false,
    animationsEnabled: Boolean = true,
    fullscreenProgress: State<Float>? = null,
) {
    val thread = rememberCommentThreadRuntime(input)
    DisposableEffect(runtime, thread.controller) {
        runtime.threadController = thread.controller
        onDispose { if (runtime.threadController === thread.controller) runtime.threadController = null }
    }
    val state by key(thread.controller) { thread.controller.state.collectAsState() }
    val page = LocalVideoPageState.current
    val navBottom = rememberNavigationBarBottom()
    // 只有输入法真的占了高度才算「键盘弹起」：部分 ROM/模拟器会报 isImeVisible=true 但 inset 为 0，
    // 这时若按键盘态去掉导航栏留白，输入框会压到导航栏底下（楼中楼改成页内覆盖层后尤其明显）。
    val imeVisible = WindowInsets.isImeVisible &&
        WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val overlayHost = LocalCommentThreadOverlayHost.current
    val mount = remember { CommentThreadMountStateHolder() }
    LaunchedEffect(Unit) { mount.mounted = true }
    val progress = (fullscreenProgress ?: rememberCommentThreadProgress(input.visible && mount.mounted, animationsEnabled)).value
    // 让玻璃采样层保持到楼中楼完全移出可见区域。
    SideEffect {
        page.commentThreadVisible = input.visible || progress > 0.005f
        overlayHost?.backdropProgress = progress
    }
    DisposableEffect(page, overlayHost) {
        onDispose {
            page.commentThreadVisible = false
            overlayHost?.backdropProgress = 0f
        }
    }
    if (!input.visible && progress <= 0.005f) return
    val connection = rememberCommentThreadCollapseConnection(page)
    val allReplies = remember(input.replies, input.sortHot, state.extra, state.deleted) {
        mergeThreadReplies(orderThreadReplies(input.replies, input.sortHot), state.extra, state.deleted)
    }
    val tree = rememberThreadTree(input, allReplies, thread.transient)
    CommentThreadEffects(thread, input, viewport, allReplies, tree.listKeys, state.latestLocalRpid, state.localRevision, navigation)
    ThreadSheetBody(
        thread = thread, input = input, viewport = viewport, navigation = navigation, runtime = runtime,
        allReplies = allReplies, extraCount = state.extra.size, tree = tree, connection = connection,
        layout = ThreadSheetLayout(progress, viewport.minTopPx, viewport.playerBottomDp, viewport.paneWidth,
            imeVisible, navBottom, flatList),
        animationsEnabled = animationsEnabled,
    )
}

/** 层级模式运行期数据：树本体、当前可见行、是否等待加载全部回复、列表 key 顺序。 */
private class ThreadTreeState(
    val mode: Boolean,
    val tree: com.aritxonly.bdfun.core.domain.CommentThreadTree?,
    val rows: List<com.aritxonly.bdfun.core.domain.CommentTreeNode>,
    val pending: Boolean,
    val listKeys: List<Any>,
)

@Composable
private fun rememberThreadTree(
    input: CommentThreadInput, allReplies: List<CommentItem>, transient: CommentThreadPresentationStateHolder,
): ThreadTreeState {
    val mode = transient.treeMode
    // 层级树需要全部回复都在本地：加载完（end）才构建；未加载完时列表仍平铺并提示一键加载。
    val tree = remember(allReplies, input.comment.rpid, input.end, mode) {
        if (mode && input.end && allReplies.isNotEmpty()) buildCommentThreadTree(allReplies, input.comment.rpid) else null
    }
    val collapsed = transient.collapsed
    val rows = remember(tree, collapsed) { tree?.visibleNodes(collapsed).orEmpty() }
    val pending = mode && tree == null && !input.end && allReplies.isNotEmpty()
    val keys = remember(allReplies, tree, rows, pending) {
        when {
            tree != null -> threadTreeListKeys(rows.map { it.rpid }, hint = false)
            pending -> threadTreeListKeys(allReplies.map { it.rpid }, hint = true)
            else -> threadListKeys(allReplies)
        }
    }
    return ThreadTreeState(mode, tree, rows, pending, keys)
}

@Composable
private fun ThreadSheetBody(
    thread: CommentThreadRuntime, input: CommentThreadInput, viewport: CommentThreadViewport,
    navigation: CommentThreadNavigation, runtime: CommentPageRuntime, allReplies: List<CommentItem>,
    extraCount: Int, tree: ThreadTreeState, connection: androidx.compose.ui.input.nestedscroll.NestedScrollConnection,
    layout: ThreadSheetLayout, animationsEnabled: Boolean,
) {
    val transient = thread.transient
    val scope = rememberCoroutineScope()
    var confirmLoadAll by remember(thread.controller) { mutableStateOf(false) }
    val totalReplies = input.comment.replyCount + extraCount
    val remainingPages = ((totalReplies - allReplies.size).coerceAtLeast(0) + 19) / 20
    val requestLoadAll: () -> Unit = {
        if (!input.loading && remainingPages >= 5) confirmLoadAll = true
        else scope.launch { runtime.loadAllReplyPages() }
    }
    // 展开页里的根评论、回复行共用同一个高亮目标；定位失败时也能退化到根评论。
    androidx.compose.runtime.CompositionLocalProvider(
        LocalCommentParticles provides runtime.menu.particle,
        LocalCommentFlashTarget provides CommentFlashTarget(transient.flashRpid, transient.flashSeq),
    ) {
        CommentThreadDialog(
            runtime = runtime,
            content = ThreadSheetContent(
                input.comment, allReplies, extraCount, input.loading, input.end, input.sortHot,
                tree = tree.tree, treeRows = tree.rows, treePending = tree.pending, treeMode = tree.mode,
            ),
            layout = layout, transient = transient, listState = thread.listState,
            playerCollapseConnection = connection,
            callbacks = ThreadSheetCallbacks(
                onDismiss = {
                    transient.consumedFocusRpid = 0L
                    navigation.onDismiss()
                },
                onToggleSort = navigation.onToggleSort,
                onLike = thread::toggleLike,
                onToggleTree = {
                    val turningOn = !transient.treeMode
                    transient.treeMode = turningOn
                    if (turningOn && !input.end) requestLoadAll()
                },
                onLoadAll = requestLoadAll,
            ),
            animationsEnabled = animationsEnabled,
        )
        if (confirmLoadAll) {
            ThreadLoadAllDialog(
                remainingPages = remainingPages,
                onDismiss = { confirmLoadAll = false },
                onConfirm = {
                    confirmLoadAll = false
                    scope.launch { runtime.loadAllReplyPages() }
                },
            )
        }
    }
}

/** 层级模式需要拉完剩余回复：页数较多时先确认，对齐 PiliPlus 的「是否加载全部评论以显示线程化评论？」。 */
@Composable
private fun ThreadLoadAllDialog(remainingPages: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = { Text("显示层级关系？", fontSize = 17.sp, fontWeight = FontWeight.Medium) },
        text = {
            Text(
                text = "需要先加载剩余约 $remainingPages 页回复（共 ${remainingPages * 20} 条左右）。\n" +
                    "这会消耗一定流量，回复很多时也可能触发风控，是否继续？",
                fontSize = 14.sp,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, primary = true, miuixText = "继续加载") { Text("继续加载") }
        },
        dismissButton = { TextButton(onClick = onDismiss, miuixText = "取消") { Text("取消") } },
    )
}
