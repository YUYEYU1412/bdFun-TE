package com.aritxonly.bdfun

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue

internal data class SpaceScreenRuntime(
    val content: SpaceScreenContent,
    val controller: com.aritxonly.bdfun.feature.space.application.SpaceStateHolder,
    val scope: kotlinx.coroutines.CoroutineScope,
    val dependencies: com.aritxonly.bdfun.ui.LibraryDependencies,
)

@Composable
internal fun rememberSpaceScreenRuntime(
    mid: Long, session: com.aritxonly.bdfun.core.model.user.UserProfile?,
    controller: com.aritxonly.bdfun.feature.space.application.SpaceStateHolder,
    dependencies: com.aritxonly.bdfun.ui.LibraryDependencies,
    submissions: Boolean = false,
    /** 追更「合集」点进来：直接进投稿页并定位到该合集。 */
    initialSeason: com.aritxonly.bdfun.core.model.user.SpaceSeason? = null,
): SpaceScreenRuntime {
    val scope = rememberCoroutineScope()
    androidx.compose.runtime.DisposableEffect(Unit) {
        if (com.aritxonly.bdfun.BuildConfig.DEBUG) {
            com.aritxonly.bdfun.data.LiveCounters.spaceInstances++
        }
        onDispose {
            if (com.aritxonly.bdfun.BuildConfig.DEBUG) {
                com.aritxonly.bdfun.data.LiveCounters.spaceInstances--
            }
        }
    }
    val isSelf = session?.mid == mid
    val loggedIn = session != null
    val snapshot by controller.state.collectAsState()
    // 头图解码和亮度属于视图状态，不进入纯应用层。
    val banner = remember(mid) { SpaceBannerStateHolder() }

    val showShop = com.aritxonly.bdfun.feature.settings.presentation.LocalSettingsBindings.current.showSpaceShop
    val showShopState = rememberUpdatedState(showShop)
    val ui = remember {
        SpaceSelectionStateHolder().apply {
            if (submissions || initialSeason != null) selectedTab = 2
            if (initialSeason != null) {
                submissionMode = 2
                selectedCollection = initialSeason
            }
        }
    }
    LaunchedEffect(initialSeason) { if (initialSeason != null) controller.loadCollection(initialSeason) }
    // 每个内容分类保留独立列表；宽屏资料单独放在左栏。
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = ui.selectedTab,
        pageCount = { spaceTabCount(showShopState.value) },
    )
    // 运行中关掉小店时，若正停在小店页则退回主页，避免 pager 越界。
    LaunchedEffect(showShop) {
        if (!showShop && (ui.selectedTab >= 3 || pagerState.currentPage >= 3)) {
            ui.selectedTab = 0
            pagerState.scrollToPage(0)
        }
    }
    val pagePosition = remember(pagerState) {
        derivedStateOf { pagerState.currentPage + pagerState.currentPageOffsetFraction }
    }
    // 0 = 视频，1 = 图文，2 = 某个合集/系列

    return SpaceScreenRuntime(
        SpaceScreenContent(mid, isSelf, loggedIn, snapshot, ui, banner, pagerState, pagePosition), controller, scope, dependencies,
    )
}
