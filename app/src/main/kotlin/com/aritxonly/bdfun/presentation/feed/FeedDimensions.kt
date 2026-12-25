package com.aritxonly.bdfun.ui

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.AppGraph
import com.aritxonly.bdfun.core.domain.DynamicFeedTab

/** 固定顶栏高度（不含状态栏）：动态分类玻璃分段栏。 */
val FeedTopBarHeight: Dp = 56.dp

/** 固定在分段栏下方的头像行卡片高度：46dp 头像 + 3dp + 12dp 名称 + 上下 14dp 内边距。 */
val FeedAvatarCardHeight: Dp = 89.dp

/** 头像行卡片距分段栏、距列表的间距。 */
val FeedAvatarCardGap: Dp = 8.dp

/** 按 pager 连续位置在相邻两分类间插值当前折叠量，和列表滚动严格同帧。 */
@Composable
internal fun rememberAvatarCollapse(
    pager: PagerState,
    tabs: List<DynamicFeedTab>,
    maxCollapsePx: Float,
): () -> Float = remember(pager, tabs, maxCollapsePx) {
    {
        val position = (pager.currentPage + pager.currentPageOffsetFraction)
            .coerceIn(0f, maxOf(0f, tabs.lastIndex.toFloat()))
        val from = position.toInt().coerceIn(0, tabs.lastIndex)
        val to = minOf(from + 1, tabs.lastIndex)
        val fraction = position - from
        val a = tabCollapsePx(tabs[from].key, maxCollapsePx)
        val b = tabCollapsePx(tabs[to].key, maxCollapsePx)
        (a + (b - a) * fraction).coerceIn(0f, maxCollapsePx)
    }
}

/** 单个分类的头像栏折叠量（px）：与列表滚动同帧读取，不做异步缓存。 */
private fun tabCollapsePx(tabKey: String, maxCollapsePx: Float): Float {
    val list = AppGraph.dynamicFeedStateFor(tabKey).listState
    val scrolled = if (list.firstVisibleItemIndex == 0) {
        list.firstVisibleItemScrollOffset.toFloat()
    } else {
        maxCollapsePx
    }
    return scrolled.coerceIn(0f, maxCollapsePx)
}
