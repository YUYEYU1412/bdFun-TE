package com.aritxonly.bdfun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.aritxonly.bdfun.core.domain.DynamicTabPolicy
import com.aritxonly.bdfun.feature.settings.presentation.LocalSettingsBindings
import com.aritxonly.bdfun.ui.FeedCardMenuHost
import com.aritxonly.bdfun.ui.FeedTopBar
import com.aritxonly.bdfun.ui.showToast

/**
 * 动态页固定顶栏：只有「全部 / 视频 / 番剧」玻璃分段栏。
 * 头像行固定在分段栏下方、各分类共用一份（见 FeedScreen）。
 *
 * 进入 UP 页后这条顶栏整条让位（淡出）：那一页的顶栏是头像行本身，
 * 分类分段不再存在。退出 UP 页时同一条时间线淡回来。
 *
 * 搜索过渡与首页三段共用 [MainTopBarChrome]，不再单独维护一份参数。
 */
@Composable
internal fun androidx.compose.foundation.layout.BoxScope.MainFeedChrome(
    shell: MainShellState,
    pageFloat: () -> Float,
) {
    val session = shell.feeds.session ?: return
    val settings = LocalSettingsBindings.current
    val tabs = DynamicTabPolicy.ordered(settings.dynamicFeedTabs, settings.dynamicFeedTabOrder)
    val selected = tabs.indexOfFirst { it.key == shell.ui.dynamicTab }.coerceAtLeast(0)
    // 和 UP 页共用同一份一镜到底进度：进页、退页、手指下拉倒放都同步淡出/缩小，
    // 不再单独跑一条 140ms 的补间（那条会让下拉时 segment 停在原地）。
    val barAlpha = remember(shell.ui) {
        {
            val remaining = 1f - shell.ui.dynamicUpProgress.floatValue.coerceIn(0f, 1f)
            remaining * remaining
        }
    }
    val showSegments by remember(barAlpha) { derivedStateOf { barAlpha() > 0.01f } }
    // 动态分类左右划时，顶栏模糊按手指所在的相邻两段插值，
    // 和首页频道横划共用 blendTopBarMaterialProgress 的非对称阈值：
    // 模糊 → 清晰划到 2/3 才开始褪玻璃，清晰 → 模糊划到 1/3 开始起玻璃。
    val position = shell.ui.dynamicTabPosition.floatValue
    val nearest = kotlin.math.round(position).toInt().coerceIn(0, tabs.lastIndex)
    val tabProgress = if (tabs.size < 2 || kotlin.math.abs(position - nearest) < 0.002f) {
        shell.chromeForDynamicTab(tabs[nearest].key).materialProgress
    } else {
        val lower = position.toInt().coerceIn(0, tabs.lastIndex - 1)
        val upper = lower + 1
        val fraction = (position - lower).coerceIn(0f, 1f)
        val start = shell.chromeForDynamicTab(tabs[lower].key).materialProgress
        val end = shell.chromeForDynamicTab(tabs[upper].key).materialProgress
        blendTopBarMaterialProgress(start, end, fraction)
    }
    // 只有底栏主 tab 在换页时才交回主壳的 blended 进度；这里必须减去自身页索引 1，
    // 否则动态页静止时也被误判为「正在切主页面」，分类横划就完全用不上上面的插值。
    val switchingMainPage = kotlin.math.abs(pageFloat() - 1f) > 0.001f
    MainTopBarChrome(
        shell = shell,
        pageIndex = 1,
        pageFloat = pageFloat,
        // 动态页顶栏没有搜索框，搜索页盖上来时跟着搜索进度淡掉，不要硬切。
        fadesWhenSearchOpens = true,
        extraAlpha = barAlpha,
        materialScrollProgress = if (switchingMainPage) null else tabProgress,
    ) {
        // 完全淡透后把分段栏整条撤掉：graphicsLayer 的 alpha 不影响命中测试，
        // 留着它的话，UP 页顶栏那颗头像的点击会被这条看不见的分段吃掉。
        if (showSegments) {
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier
                    .graphicsLayer {
                        val scale = 1f - 0.1f * shell.ui.dynamicUpProgress.floatValue.coerceIn(0f, 1f)
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0.5f, 0.35f)
                    },
            ) {
                FeedTopBar(
                    tabs = tabs,
                    selectedIndex = selected,
                    onSelect = { index ->
                        tabs.getOrNull(index)?.let {
                            // 点任意分段（包括当前项）都算一次明确操作：动态页据此退出 UP 模式。
                            shell.ui.dynamicTabClickTick++
                            shell.ui.dynamicTab = it.key
                        }
                    },
                    modifier = androidx.compose.ui.Modifier,
                    position = shell.ui.dynamicTabPosition,
                )
            }
        }
    }

    // 动态卡片省略号/长按的形变菜单：和首页一样挂在玻璃采样树外，避免 RenderNode 自采样。
    val menuContext = androidx.compose.ui.platform.LocalContext.current
    FeedCardMenuHost(AppGraph.dynamicFeedStateFor(shell.ui.dynamicTab)) {
        menuContext.showToast(it)
    }
}
