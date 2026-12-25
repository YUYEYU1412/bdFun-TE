package com.aritxonly.bdfun.ui

import com.aritxonly.bdfun.presentation.common.PageClickSpec
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.AppGraph
import com.aritxonly.teakui.interaction.blockTouches
import com.aritxonly.teakui.theme.TeakUiStyle
import com.aritxonly.bdfun.core.common.messageOr
import com.aritxonly.bdfun.core.domain.DynamicTabPolicy
import com.aritxonly.bdfun.core.model.feed.FeedItem
import com.aritxonly.bdfun.core.model.video.VideoItem
import com.aritxonly.bdfun.feature.settings.presentation.LocalSettingsBindings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 动态页：和首页完全同一套结构——顶栏胶囊 + HorizontalPager。
 *
 * 每个分类拥有独立 [FeedState]（列表/滚动/分页/下拉互不影响），
 * 手指左右滑动与顶栏点选共用同一个 pager 状态，选中态写回 shell 供顶栏使用。
 *
 * 选中某个 UP 后进入「UP 模式」：顶部 pager 锁住，横向滑动改为切换上一个/下一个 UP，
 * 返回键、点顶部分段、点「全部动态」都会退出。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FeedScreen(
    loggedIn: Boolean, onNeedLogin: () -> Unit,
    onOpenVideo: (VideoItem) -> Unit, onOpenFeed: (FeedItem) -> Unit, refreshTick: Int = 0,
    initialTab: String = "all",
    tabClickTick: Int = 0,
    onTabChange: (String) -> Unit = {},
    onTabPositionChange: (Float) -> Unit = {},
    /** UP 页一镜到底进度：主壳顶部「全部/视频/番剧」分段要跟同一条时间线淡出。 */
    onUpProgress: (Float) -> Unit = {},
    sessionLoading: Boolean = false,
    visibleInShell: Boolean = true,
) {
    val settings = LocalSettingsBindings.current
    val tabs = remember(settings.dynamicFeedTabs, settings.dynamicFeedTabOrder) {
        DynamicTabPolicy.ordered(settings.dynamicFeedTabs, settings.dynamicFeedTabOrder)
    }
    if (tabs.isEmpty()) return
    val initialIndex = tabs.indexOfFirst { it.key == initialTab }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = initialIndex, pageCount = { tabs.size })
    // 横划途中 currentPage 会在半程切换；锁手势只由已落定的分类决定。
    val currentKey = tabs.getOrNull(pager.settledPage)?.key ?: tabs.first().key
    val upFocus = AppGraph.dynamicFeedStateFor(currentKey).filterMid != null
    FeedPagerSync(pager, tabs, initialTab, tabClickTick, loggedIn, onTabChange, onTabPositionChange)
    PrefetchNeighborTabs(pager, tabs, visibleInShell, loggedIn, upFocus)
    val statusTop = rememberStatusBarTop()
    val wide = LocalConfiguration.current.screenWidthDp >= 736
    val upActions = remember { FeedUpCallbackSlot() }
    val sharedRing = remember { FeedAvatarRingState() }
    val avatarStrip = remember { FeedAvatarStripState() }
    // 头像栏折叠量直接读各分类列表当帧滚动偏移，不经过协程/map 中转：
    // 快速下滑 fling 时和列表严格同帧进出，既不会慢半拍「顿一下」，也不会丢帧闪现。
    val maxCollapsePx = with(LocalDensity.current) {
        (FeedAvatarCardGap + FeedAvatarCardHeight + FeedAvatarCardGap).toPx()
    }
    val avatarCollapse = rememberAvatarCollapse(pager, tabs, maxCollapsePx)
    var upProgress by remember { mutableFloatStateOf(0f) }
    val reportUpProgress by rememberUpdatedState(onUpProgress)
    val onUp: (Float) -> Unit = { value ->
        upProgress = value
        reportUpProgress(value)
    }
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            // UP 模式下横向滑动归头像栏（切上一个/下一个 UP），不再切顶部分类。
            userScrollEnabled = !upFocus,
            overscrollEffect = null,
        ) { page ->
            val tab = tabs.getOrNull(page) ?: return@HorizontalPager
            androidx.compose.runtime.key(tab.key) {
                FeedTabPage(
                    tabKey = tab.key,
                    state = AppGraph.dynamicFeedStateFor(tab.key),
                    loggedIn = loggedIn,
                    sessionLoading = sessionLoading,
                    onNeedLogin = onNeedLogin,
                    onOpenVideo = onOpenVideo,
                    onOpenFeed = onOpenFeed,
                    refreshTick = refreshTick,
                    onUpProgress = onUp,
                    upActions = upActions,
                    active = visibleInShell && pager.settledPage == page,
                )
            }
        }
        // 头像行固定在分段栏下方、三个分类共用一份：切分类不再各切一套，也不随列表滚走。
        // 1:1 跟列表滚动收起/回顶展示；进 UP 页时和顶部分段按同一条进度淡出。
        if (!wide && loggedIn) {
            FeedFixedAvatarStrip(
                state = AppGraph.dynamicFeedState,
                ring = sharedRing,
                stripState = avatarStrip,
                statusTop = statusTop,
                upProgress = upProgress,
                maxCollapsePx = maxCollapsePx,
                collapsePx = avatarCollapse,
                onSelectUp = { mid -> upActions.enterUp?.invoke(mid) },
                onExitUp = { upActions.exitUp?.invoke() },
            )
        }
    }
}

/** 相邻分类只预取数据，不启动自动播放、回顶或刷新动画。 */
@Composable
private fun PrefetchNeighborTabs(
    pager: PagerState,
    tabs: List<com.aritxonly.bdfun.core.domain.DynamicFeedTab>,
    visibleInShell: Boolean,
    loggedIn: Boolean,
    upFocus: Boolean,
) {
    LaunchedEffect(pager, tabs, visibleInShell, loggedIn, upFocus) {
        if (!visibleInShell || !loggedIn || upFocus) return@LaunchedEffect
        snapshotFlow { pager.settledPage }.collectLatest { index ->
            kotlinx.coroutines.delay(180)
            for (neighbor in listOf(index + 1, index - 1)) {
                val tab = tabs.getOrNull(neighbor) ?: continue
                AppGraph.dynamicFeedStateFor(tab.key).ensureLoaded(true)
            }
        }
    }
}

/**
 * 固定在分类栏下方的共用头像栏。
 *
 * 折叠量由上滑距离驱动（0..整块头像栏高度）：上滑多少就向上收起多少，
 * 列表卡片同步顶上来填补，回顶时同帧滑回来；收起后撤出组合，避免吃掉列表点击。
 * 进 UP 页的淡出仍与顶部分类分段共用 upProgress 这一条时间线。
 */
@Composable
private fun BoxScope.FeedFixedAvatarStrip(
    state: FeedState,
    ring: FeedAvatarRingState,
    stripState: FeedAvatarStripState,
    statusTop: Dp,
    upProgress: Float,
    maxCollapsePx: Float,
    collapsePx: () -> Float,
    onSelectUp: (Long) -> Unit,
    onExitUp: () -> Unit,
) {
    val collapse = collapsePx()
    val reveal = 1f - collapse / maxCollapsePx
    val remaining = 1f - upProgress.coerceIn(0f, 1f)
    if (reveal <= .01f || remaining <= .01f) return
    Box(
        Modifier.align(Alignment.TopCenter)
            .fillMaxWidth()
            .padding(top = statusTop + FeedTopBarHeight + FeedAvatarCardGap)
            .graphicsLayer {
                val current = collapsePx()
                translationY = -current
                alpha = (1f - current / maxCollapsePx) * remaining * remaining
            }
            .blockTouches(collapse > maxCollapsePx * .45f || upProgress > .01f),
    ) {
        FeedAvatarCard(
            state = state,
            ring = ring,
            stripState = stripState,
            onSelectUp = onSelectUp,
            onExitUp = onExitUp,
            modifier = Modifier
                .padding(
                    start = TeakUiStyle.design.contentInset(8.dp),
                    end = TeakUiStyle.design.contentInset(8.dp),
                    bottom = FeedAvatarCardGap,
                )
                .height(FeedAvatarCardHeight),
        )
    }
}

/** 当前分类的 UP 进出回调：固定头像行在 pager 外，点击时转交给正在显示的那一份转场状态。 */
internal class FeedUpCallbackSlot {
    var enterUp: ((Long) -> Unit)? = null
    var exitUp: (() -> Unit)? = null
}

/** pager 与顶栏、shell 之间的双向同步；单独拆出来避免主函数超过尺寸门槛。 */
@Composable
private fun FeedPagerSync(
    pager: PagerState,
    tabs: List<com.aritxonly.bdfun.core.domain.DynamicFeedTab>,
    initialTab: String,
    tabClickTick: Int,
    loggedIn: Boolean,
    onTabChange: (String) -> Unit,
    onPositionChange: (Float) -> Unit,
) {
    // 顶栏分类是唯一驱动：分类变则取消上一段翻页动画并滑向新目标（与搜索结果页同一套单向同步）。
    // 不能只比 settledPage：取消动画后可能停在两页之间（currentPage 已是目标但偏移未归零），
    // 必须连 currentPageOffsetFraction 一起判，否则页面会卡在半路。
    var animating by remember { mutableStateOf(false) }
    val latestTabs by rememberUpdatedState(tabs)
    LaunchedEffect(initialTab, tabs) {
        val target = latestTabs.indexOfFirst { it.key == initialTab }.coerceAtLeast(0)
        // 换分段前先退出上一段的 UP 模式，回来时是干净的列表。
        val leaving = latestTabs.getOrNull(pager.currentPage)?.key
        if (leaving != null && leaving != initialTab) {
            AppGraph.dynamicFeedStateFor(leaving).exitUpFocus(leaving, loggedIn)
        }
        // 切顶部分类时菜单挂在主壳上，不会跟着列表离开，先收掉。
        leaving?.let { AppGraph.dynamicFeedStateFor(it).dismissMenu() }
        if (pager.currentPage == target && kotlin.math.abs(pager.currentPageOffsetFraction) < .001f) {
            return@LaunchedEffect
        }
        animating = true
        try {
            pager.animateScrollToPage(target, animationSpec = PageClickSpec)
        } finally {
            animating = false
        }
    }
    // 点顶部分段（包括已经选中的那一段）= 退出 UP 模式。
    var lastTabClick by remember { mutableIntStateOf(tabClickTick) }
    LaunchedEffect(tabClickTick) {
        if (tabClickTick == lastTabClick) return@LaunchedEffect
        lastTabClick = tabClickTick
        val key = latestTabs.getOrNull(pager.currentPage)?.key ?: return@LaunchedEffect
        AppGraph.dynamicFeedStateFor(key).exitUpFocus(key, loggedIn)
    }
    // 只在用户手横滑结束时回写分类；快速连点取消旧动画产生的 settledPage 绝不回写，
    // 避免覆盖刚点的分类（顶栏、回到顶部、刷新入口都读它）。
    val latestOnTabChange by rememberUpdatedState(onTabChange)
    LaunchedEffect(pager, tabs) {
        var trackingUserScroll = false
        snapshotFlow { pager.isScrollInProgress }.distinctUntilChanged().collect { scrolling ->
            if (scrolling && !animating) trackingUserScroll = true
            if (!scrolling && trackingUserScroll) {
                trackingUserScroll = false
                latestTabs.getOrNull(pager.currentPage)?.let { latestOnTabChange(it.key) }
            }
        }
    }
    val latestOnPositionChange by rememberUpdatedState(onPositionChange)
    LaunchedEffect(pager, tabs) {
        snapshotFlow {
            (pager.currentPage + pager.currentPageOffsetFraction)
                .coerceIn(0f, latestTabs.lastIndex.toFloat())
        }.collect { latestOnPositionChange(it) }
    }
}

@Composable
private fun FeedTabPage(
    tabKey: String,
    state: FeedState, loggedIn: Boolean, onNeedLogin: () -> Unit,
    onOpenVideo: (VideoItem) -> Unit, onOpenFeed: (FeedItem) -> Unit, refreshTick: Int,
    onUpProgress: (Float) -> Unit,
    upActions: FeedUpCallbackSlot,
    active: Boolean,
    sessionLoading: Boolean,
) {
    val scope = rememberFeedTaskScope(state)
    val context = LocalContext.current
    val emotes = LocalRichTextDependencies.current.emotes
    LaunchedEffect(Unit) { emotes.ensure() }
    val showRefresh = remember(state) { mutableStateOf(false) }
    FeedRefreshEffect(state, loggedIn, refreshTick, active, showRefresh)
    val statusTop = rememberStatusBarTop()
    FeedPaginationEffects(state, loggedIn, active)
    // 省略号/长按共用一份页面级菜单锚点；宿主挂在主壳采样树外的 MainFeedChrome。
    val menuUi = remember(state) { FeedCardMenuUi() }
    val actions = rememberFeedActions(
        state, scope, context, loggedIn, menuUi, onOpenVideo, onOpenFeed,
    )
    val media = rememberFeedMedia(state, active && loggedIn)
    val up = rememberFeedUpTransition(state, tabKey, loggedIn, scope, onUpProgress)
    SideEffect {
        if (active) {
            upActions.enterUp = up.enterUp
            upActions.exitUp = up.exitUp
        }
    }
    Box(Modifier.fillMaxSize()) {
        FeedCardMenuAnchorHost(menuUi)
        if (!loggedIn && !sessionLoading) {
            EmptyHint(
                title = "动态",
                subtitle = "登录后可查看关注 UP 主的动态",
                action = "登录",
                onAction = onNeedLogin,
            )
        } else if (loggedIn) {
            // 底层列表 + UP 页两层的转场（退让 / 上移 / 淡入）都在 FeedUpTransition.kt。
            LivePulseHost(active) {
                FeedUpLayers(state, statusTop, actions, media, up, loggedIn, showRefresh)
            }
            FeedIndicators(state, statusTop)
        }
        FeedReportHost(state, scope, context)
    }
}

/** 长按锚点先组合一帧，再让形变面板从手指位置展开（和首页同一时序）。 */
@Composable
private fun FeedCardMenuAnchorHost(menuUi: FeedCardMenuUi) {
    if (menuUi.point != androidx.compose.ui.geometry.Offset.Zero) {
        com.aritxonly.teakui.navigation.TeakMorphPointAnchor(
            menuUi.pointMenu,
            menuUi.point,
        )
    }
    LaunchedEffect(menuUi.pendingOpen) {
        if (menuUi.pendingOpen) {
            withFrameNanos { }
            withFrameNanos { }
            menuUi.pointMenu.openWithAnchorCopy(false)
            menuUi.pendingOpen = false
        }
    }
}

/** 举报弹窗：菜单收起后仍由页面持有目标，独立于菜单宿主。 */
@Composable
private fun FeedReportHost(state: FeedState, scope: CoroutineScope, context: android.content.Context) {
    val item = state.reportItem ?: return
    DynamicReportDialog(
        item = item,
        onDismiss = { state.reportItem = null },
        onSubmit = { reason ->
            scope.launch {
                when (val result = state.reportDynamic(item, reason)) {
                    is com.aritxonly.bdfun.core.common.Outcome.Success ->
                        context.showToast("举报已提交")
                    is com.aritxonly.bdfun.core.common.Outcome.Failure ->
                        context.showToast(result.error.messageOr("举报失败"))
                    null -> Unit
                }
                state.reportItem = null
            }
        },
    )
}
