package com.aritxonly.bdfun.ui

import com.aritxonly.bdfun.presentation.common.PageClickSpec
import com.aritxonly.teakui.chrome.TrackTeakPageScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class SearchResultsPresentation(
    val pager: androidx.compose.foundation.pager.PagerState, val position: androidx.compose.runtime.State<Float>,
    val videos: androidx.compose.foundation.lazy.grid.LazyGridState,
    val articles: androidx.compose.foundation.lazy.grid.LazyGridState,
    val bangumi: androidx.compose.foundation.lazy.grid.LazyGridState,
    val films: androidx.compose.foundation.lazy.grid.LazyGridState,
    val users: androidx.compose.foundation.lazy.grid.LazyGridState,
    val live: androidx.compose.foundation.lazy.grid.LazyGridState,
    /**
     * 每个 Tab 一份页面滚动状态。以前四个列表共用一个状态、只跟踪当前页，
     * 切 Tab 时新列表的位置会和上一条列表的 lastScrollPosition 相比，被误判成
     * 「向上滚」→ scrollAway=1，分段整条收起（切回视频就看不到 Tab 了）。
     */
    val scrollStates: List<com.aritxonly.teakui.chrome.TeakPageScrollState>,
    val backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop,
) {
    /** Tab 顺序：视频 / 专栏 / 直播 / 番剧 / 影视 / 用户。 */
    val listStates get() = listOf(videos, articles, live, bangumi, films, users)
    fun scrollState(tab: Int) = scrollStates[tab.coerceIn(0, scrollStates.lastIndex)]
}

@Composable
internal fun rememberSearchResultsPresentation(tab: Int, onTabChange: (Int) -> Unit): SearchResultsPresentation {
    val pagerState = rememberPagerState(pageCount = { 6 })
    val latestOnTabChange by rememberUpdatedState(onTabChange)
    // 点击 tab 是唯一驱动：tab 变则取消上一段翻页动画并滑向新目标。
    // 不能只比 currentPage：取消动画后可能停在两页之间（currentPage 已是目标但偏移未归零），
    // 必须连 currentPageOffsetFraction 一起判，否则页面会卡在半路。
    var animating by remember { mutableStateOf(false) }
    LaunchedEffect(tab) {
        if (pagerState.currentPage == tab && abs(pagerState.currentPageOffsetFraction) < .001f) return@LaunchedEffect
        animating = true
        try {
            pagerState.animateScrollToPage(tab, animationSpec = PageClickSpec)
        } finally {
            animating = false
        }
    }
    // 只在非程序动画触发的滚动结束时回写 tab：用户手横滑分页时同步选中项；
    // 快速连点取消上一段动画产生的 currentPage/settledPage 绝不回写，避免覆盖刚点的选项。
    LaunchedEffect(pagerState) {
        var trackingUserScroll = false
        snapshotFlow { pagerState.isScrollInProgress }.distinctUntilChanged().collect { scrolling ->
            if (scrolling && !animating) trackingUserScroll = true
            if (!scrolling && trackingUserScroll) {
                trackingUserScroll = false
                latestOnTabChange(pagerState.currentPage)
            }
        }
    }
    // 指示器跟随手指：左右滑时不是等松手才跳过去。
    val position = remember {
        derivedStateOf { pagerState.currentPage + pagerState.currentPageOffsetFraction }
    }
    val videoListState = rememberLazyGridState()
    val articleListState = rememberLazyGridState()
    val bangumiListState = rememberLazyGridState()
    val filmsListState = rememberLazyGridState()
    val userListState = rememberLazyGridState()
    val liveListState = rememberLazyGridState()
    val states = listOf(videoListState, articleListState, liveListState, bangumiListState, filmsListState, userListState)
    // 每个列表各自跟踪自己的滚动状态：切 Tab 时不会把上一页的滚动位置当成方向变化，
    // 也就不会再出现「切回视频整条分段被收起」。
    val scrollStates = remember { List(6) { com.aritxonly.teakui.chrome.TeakPageScrollState() } }
    states.forEachIndexed { index, state -> TrackTeakPageScroll(state, scrollStates[index]) }
    // 顶栏的渐进模糊 / 大标题折叠仍然读页面级滚动状态：只喂当前页那一条。
    // 不能只保留上面按 Tab 的状态，否则页面级材质进度永远是 0，模糊就消失了。
    TrackTeakPageScroll(states[pagerState.currentPage.coerceIn(0, states.lastIndex)])
    // 给结果内容单独录一层：Tab 栏是它的兄弟节点，不在录制范围内，
    // 因此 Tab 的玻璃可以安全采样，不会形成自引用。
    val colors = MiuixTheme.colorScheme
    val tabBackdrop = rememberLayerBackdrop {
        drawRect(colors.background)
        drawContent()
    }

    return SearchResultsPresentation(
        pagerState, position, videoListState, articleListState, bangumiListState, filmsListState, userListState,
        liveListState, scrollStates, tabBackdrop,
    )
}
