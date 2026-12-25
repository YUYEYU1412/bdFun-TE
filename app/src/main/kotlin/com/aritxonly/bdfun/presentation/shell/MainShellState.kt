package com.aritxonly.bdfun

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aritxonly.teakui.AdaptiveDockItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal class MainShellUiStateHolder {
    private var tabTransition: Job? = null
    val tabTransitionInProgress: Boolean get() = tabTransition?.isActive == true

    fun animateTab(scope: CoroutineScope, pager: MainTabMotion, index: Int) {
        // 回点原页可能发生在旧动画的首帧之前；先取消旧请求。
        cancelTabTransition()
        tabTransition = scope.launch { pager.animateScrollToPage(index) }
    }

    fun cancelTabTransition() { tabTransition?.cancel() }

    var showSearch by mutableStateOf(false)
    var searchQuery by mutableStateOf("")
    var searchReturnTarget by mutableStateOf<Pair<String, String>?>(null)
    var searchHadResults by mutableStateOf(false)
    var searchFocusRequested by mutableStateOf(false)
    val searchEditTransition = com.aritxonly.bdfun.ui.SearchEditTransition()
    var searchSubmitted by mutableStateOf<String?>(null)
    var dynamicTabRequested by mutableStateOf(false)
    var dynamicRefreshTick by mutableIntStateOf(0)
    // 首页顶部分段：0 推荐 / 1 直播 / 2 热门 / 3 番剧 / 4 影视（HomeChannel 枚举顺序）。
    // 放在 shell 而不是 feature:home，是因为顶栏（shell chrome）和页面内容（pager）分属两层，
    // 中间隔了一次组合，没有共同的父级可以提升状态。
    var homeSection by mutableIntStateOf(0)
    /** 首页内部分页的连续位置（0.0 推荐，1.0 直播，2.0 热门，3.0 番剧，4.0 影视）；顶栏指示器跟手指走。 */
    val homeSectionPosition = mutableFloatStateOf(0f)
    // 动态页顶部分类：shell 顶栏和 pager 内容同样分属两层，状态放这里。
    // 空串表示尚未初始化，由 shell 按用户排序落到第一个可见分类。
    var dynamicTab by mutableStateOf("")
    /** 顶部分段被点了一次（含点当前项）：动态页据此退出 UP 模式。 */
    var dynamicTabClickTick by mutableIntStateOf(0)
    /**
     * UP 页一镜到底的实时进度：0 = 动态页，1 = UP 页完整在场。
     *
     * 动态页内容、下拉退出手势和主壳的「全部/视频/番剧」分段必须共用这一份进度，
     * 否则下拉时内容在动、顶部 segment 却停在原地。正常进出和手指拖拽都写这里。
     */
    val dynamicUpProgress = mutableFloatStateOf(0f)
    val dynamicTabPosition = mutableFloatStateOf(0f)

    /**
     * 只关页面，不立即清空输入/结果状态：收起动画期间查询内容还要继续绘制，
     * 否则会先闪一下空白的搜索页再退出。下次打开时入口会主动重置。
     */
    fun closeSearch() { showSearch = false; searchReturnTarget = null; searchHadResults = false; searchFocusRequested = false }
}
internal data class MainShellNavigation(
    val pager: MainTabMotion, val destinations: List<Destination>,
    val items: List<AdaptiveDockItem>, val scope: kotlinx.coroutines.CoroutineScope,
)
internal data class MainShellChrome(
    val home: com.aritxonly.teakui.chrome.TeakPageScrollState,
    val live: com.aritxonly.teakui.chrome.TeakPageScrollState,
    val bangumi: com.aritxonly.teakui.chrome.TeakPageScrollState,
    val cinema: com.aritxonly.teakui.chrome.TeakPageScrollState,
    val popular: com.aritxonly.teakui.chrome.TeakPageScrollState,
    val dynamic: com.aritxonly.teakui.chrome.TeakPageScrollState,
    /** 动态页各分类各自一份滚动进度：切分类时顶栏模糊要立刻跟对应分类的滚动位置。 */
    val dynamicTabs: Map<String, com.aritxonly.teakui.chrome.TeakPageScrollState>,
    val search: com.aritxonly.teakui.chrome.TeakPageScrollState,
    val mine: com.aritxonly.teakui.chrome.TeakPageScrollState,
    val mineList: androidx.compose.foundation.lazy.LazyListState,
)
internal data class MainShellFeeds(
    val session: com.aritxonly.bdfun.core.model.user.UserProfile?,
    val home: com.aritxonly.bdfun.feature.home.presentation.HomeFeedState,
    val dynamic: com.aritxonly.bdfun.feature.feed.presentation.FeedState,
    val unreadMessageCount: Int,
)
internal data class MainShellBackdrops(
    val main: top.yukonga.miuix.kmp.blur.LayerBackdrop,
    val search: top.yukonga.miuix.kmp.blur.LayerBackdrop, val wideNavigation: Boolean,
)
internal data class MainShellState(
    val ui: MainShellUiStateHolder, val navigation: MainShellNavigation, val chrome: MainShellChrome,
    val feeds: MainShellFeeds, val backdrops: MainShellBackdrops, val searchReveal: Float,
    val bottom: BottomSearchShellStateHolder,
    val searchFactory: () -> com.aritxonly.bdfun.feature.search.application.SearchStateHolder,
)

/** 首页某个频道 ordinal 对应的顶栏滚动状态。 */
internal fun MainShellState.chromeForHomeChannel(ordinal: Int): com.aritxonly.teakui.chrome.TeakPageScrollState =
    when (ordinal) {
        1 -> chrome.live
        2 -> chrome.popular
        3 -> chrome.bangumi
        4 -> chrome.cinema
        else -> chrome.home
    }

/** 动态页某个分类对应的顶栏滚动状态。 */
internal fun MainShellState.chromeForDynamicTab(key: String): com.aritxonly.teakui.chrome.TeakPageScrollState =
    chrome.dynamicTabs[key] ?: chrome.dynamic

/** 当前主 pager 第几页对应的顶栏滚动状态（搜索页另有自己的进度）。 */
internal fun MainShellState.chromeForPage(page: Int): com.aritxonly.teakui.chrome.TeakPageScrollState =
    when (page) {
        1 -> chromeForDynamicTab(ui.dynamicTab)
        2 -> chrome.mine
        else -> chromeForHomeChannel(ui.homeSection)
    }

/**
 * 横滑时模糊进度的非对称插值。
 *
 * 模糊 → 透明：划到 2/3 才开始变透明，最后 1/3 收尾；
 * 透明 → 模糊：划到 1/3 才开始起玻璃，后 2/3 快速到位。
 */
internal fun blendTopBarMaterialProgress(start: Float, end: Float, fraction: Float): Float {
    val f = fraction.coerceIn(0f, 1f)
    val shaped = if (start > end) {
        ((f - 2f / 3f) / (1f / 3f)).coerceIn(0f, 1f)
    } else {
        ((f - 1f / 3f) / (2f / 3f)).coerceIn(0f, 1f)
    }
    return start + (end - start) * shaped
}

/**
 * 左右切页期间，把顶栏模糊进度在离开页和进入页之间插值。
 *
 * 各页顶栏随页面横移并交叉淡变；如果每页各自用固定进度，从已上滑页切到平铺页时
 * 就是「带模糊的顶栏滑走、无模糊的顶栏滑进来」，观感上像一下擦掉。两页共用这份
 * 插值进度后，整条顶栏会随切页从模糊慢慢变无（反向则慢慢变模糊）。
 */
internal fun MainShellState.blendedTopBarMaterialProgress(): Float {
    val pager = navigation.pager
    val from = pager.settledPage
    val to = pager.targetPage
    val start = chromeForPage(from).materialProgress
    if (from == to) return start
    val end = chromeForPage(to).materialProgress
    // 双向切页都要从 0 走到 1；用目标差值归一化，回退方向也能在过程中同步渐变。
    val fraction = ((pager.position - from) / (to - from).toFloat()).coerceIn(0f, 1f)
    return blendTopBarMaterialProgress(start, end, fraction)
}
