package com.aritxonly.bdfun

import androidx.compose.runtime.Composable
import com.aritxonly.bdfun.feature.settings.presentation.SettingsBindings

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.MainHomeChrome(
    settings: SettingsBindings,
    shell: MainShellState,
    pageFloat: () -> Float,
) {
    val ui = shell.ui
    val channels = androidx.compose.runtime.remember(settings.homeChannels, settings.homeChannelOrder) {
        com.aritxonly.bdfun.core.domain.HomeChannelPolicy.ordered(settings.homeChannels, settings.homeChannelOrder)
    }
    // 首页左右划时，顶栏模糊按手指所在的相邻两段插值：
    // 已上滑段划向平铺段时逐渐变无，反向则逐渐变模糊，落页瞬间无跳变。
    val position = ui.homeSectionPosition.floatValue
    val nearest = kotlin.math.round(position).toInt().coerceIn(0, channels.lastIndex)
    val sectionProgress = if (channels.size < 2 || kotlin.math.abs(position - nearest) < 0.002f) {
        shell.chromeForHomeChannel(channels[nearest].ordinal).materialProgress
    } else {
        val lower = position.toInt().coerceIn(0, channels.lastIndex - 1)
        val upper = lower + 1
        val fraction = (position - lower).coerceIn(0f, 1f)
        val start = shell.chromeForHomeChannel(channels[lower].ordinal).materialProgress
        val end = shell.chromeForHomeChannel(channels[upper].ordinal).materialProgress
        blendTopBarMaterialProgress(start, end, fraction)
    }
    val switchingMainPage = kotlin.math.abs(pageFloat()) > 0.001f
    if (!(ui.showSearch && (ui.searchSubmitted != null || ui.searchReturnTarget != null) && com.aritxonly.bdfun.ui.useSingleRowSearchResults())) MainTopBarChrome(
        shell = shell,
        pageIndex = 0,
        pageFloat = pageFloat,
        materialContentHeightLimit = null,
        materialScrollProgress = if (switchingMainPage) null else sectionProgress,
    ) {
        MainHomeBarContent(settings, shell)
    }
}
