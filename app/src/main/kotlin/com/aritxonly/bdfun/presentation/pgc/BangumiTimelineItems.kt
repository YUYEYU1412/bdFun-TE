package com.aritxonly.bdfun.presentation.pgc

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aritxonly.bdfun.BrandPink
import com.aritxonly.bdfun.core.model.pgc.BangumiTimelineDay
import com.aritxonly.bdfun.core.model.pgc.BangumiTimelineEpisode
import com.aritxonly.bdfun.presentation.common.FullBleedRow
import com.aritxonly.bdfun.ui.FeedCardShape
import com.aritxonly.bdfun.ui.TeakLoading
import com.aritxonly.bdfun.ui.rememberImageRequest
import com.aritxonly.bdfun.ui.reuseMediaCardLayer
import com.aritxonly.teakui.navigation.TeakChip
import com.aritxonly.teakui.navigation.TeakSlidingChipRow
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 追番时间表（对齐 PiliPlus 番剧页）：日期胶囊 + 当天更新的番剧横排。
 * 默认停在「今天」，点某部番直接进对应集；影视没有时间表，整节不显示。
 */
internal fun LazyGridScope.bangumiTimelineSection(
    state: BangumiPageStateHolder,
    onOpen: (BangumiTimelineEpisode) -> Unit,
    sidePadding: Dp = 10.dp,
    endPadding: Dp = sidePadding,
) {
    val days = state.timelineDays
    if (days.isEmpty()) return
    item(key = "pgc-timeline", span = { GridItemSpan(maxLineSpan) }) {
        Column(Modifier.fillMaxWidth()) {
            BangumiSectionTitle("追番时间表")
            TimelineDayChips(state, days, sidePadding)
            Spacer(Modifier.height(8.dp))
            val day = days.firstOrNull { it.key == state.selectedDay } ?: days.first()
            FullBleedRow(
                sidePadding = sidePadding,
                endPadding = endPadding,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalPadding = 1.dp,
            ) {
                items(
                    day.episodes,
                    key = { "${it.seasonId}-${it.episodeId}-${it.pubIndex}" },
                ) { episode ->
                    Box(Modifier.width(104.dp)) {
                        BangumiTimelineCardItem(episode) { onOpen(episode) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** 日期胶囊：和收藏夹 / 直播分区同一套滑动选中底色，滚动区左右多出内容边距直接铺到屏幕边缘。 */
@Composable
private fun TimelineDayChips(state: BangumiPageStateHolder, days: List<BangumiTimelineDay>, sidePadding: Dp) {
    val chips = remember(days) { days.map { TeakChip(it.key, it.label) } }
    val selected = days.firstOrNull { it.key == state.selectedDay }?.key ?: days.first().key
    val scrollState = rememberChipScrollToSelected(chips, selected, sidePadding)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fullWidth = maxWidth + sidePadding * 2
        TeakSlidingChipRow(
            chips = chips,
            selectedKey = selected,
            onSelect = { chip -> state.selectDay(chip.key as String) },
            contentStartPadding = sidePadding * 2,
            verticalPadding = 4.dp,
            scrollState = scrollState,
            modifier = Modifier.offset(x = -sidePadding).requiredWidth(fullWidth),
        )
    }
}

/**
 * 首次进入时把选中的「今天」滚到左侧可视区（对齐 PiliPlus 时间表的 initialIndex = 今天）：
 * 时间表按日期从早到晚排，「今天」通常在第 7 枚，不滚过去会停在屏幕外。
 */
@Composable
private fun rememberChipScrollToSelected(
    chips: List<TeakChip>,
    selected: Any?,
    sidePadding: Dp,
): androidx.compose.foundation.ScrollState {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelStyle = LocalTextStyle.current.merge(TextStyle(fontSize = 13.sp))
    val chipPaddingPx = with(density) { 16.dp.roundToPx() }
    val gapPx = with(density) { 8.dp.roundToPx() }
    val initialOffset = remember(chips, selected, labelStyle, density) {
        val index = chips.indexOfFirst { it.key == selected }.coerceAtLeast(0)
        var offset = 0
        for (i in 0 until index) {
            val width = measurer.measure(AnnotatedString(chips[i].label), labelStyle, maxLines = 1).size.width
            offset += width + chipPaddingPx * 2 + gapPx
        }
        offset
    }
    return rememberScrollState(initialOffset)
}

/** 追番时间表卡片：3:4 封面 + 右上「已追番」+ 左下更新时间 + 标题 + 更新话数（对齐 PiliPlus 的 PgcCardVTimeline）。 */
@Composable
internal fun BangumiTimelineCardItem(episode: BangumiTimelineEpisode, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = Modifier
            .reuseMediaCardLayer()
            .clip(FeedCardShape)
            .background(colors.surfaceContainer)
            .clickable(interactionSource = null, indication = null, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .background(colors.surfaceContainerHigh),
        ) {
            AsyncImage(
                model = rememberImageRequest(episode.cover),
                contentDescription = episode.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))),
            )
            if (episode.pubTime.isNotBlank()) {
                Text(
                    text = episode.pubTime,
                    color = Color.White,
                    fontSize = 10.sp,
                    lineHeight = 11.sp,
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 6.dp, bottom = 5.dp),
                )
            }
            if (episode.followed) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(BrandPink)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text("已追番", color = Color.White, fontSize = 8.5.sp, lineHeight = 11.sp, maxLines = 1)
                }
            }
        }
        Column(Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)) {
            Text(
                text = episode.title,
                color = colors.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontSize = 12.5.sp,
                lineHeight = 16.5.sp,
                modifier = Modifier.heightIn(min = 33.dp),
            )
            Spacer(Modifier.height(2.dp))
            Box(Modifier.height(18.dp), contentAlignment = Alignment.CenterStart) {
                if (episode.pubIndex.isNotBlank()) {
                    Text(
                        text = episode.pubIndex,
                        color = colors.onBackgroundVariant,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** 推荐网格底部的预取哨兵：滚到它就拉下一页；排行榜在它后面，不会在榜单上误触发。 */
internal fun LazyGridScope.bangumiLoadMoreItem(state: BangumiPageStateHolder) {
    if (state.cards.isEmpty()) return
    item(key = "pgc-load-more", span = { GridItemSpan(maxLineSpan) }) {
        if (state.canLoadMore) {
            LaunchedEffect(state.cards.size) { state.loadMore() }
        }
        if (state.loading) {
            Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.Center) {
                TeakLoading(size = 20.dp)
            }
        } else {
            Spacer(Modifier.height(1.dp))
        }
    }
}
