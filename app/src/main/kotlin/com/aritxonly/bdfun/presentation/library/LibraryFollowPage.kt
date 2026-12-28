package com.aritxonly.bdfun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aritxonly.bdfun.BrandPink
import com.aritxonly.bdfun.core.model.pgc.BangumiCard
import com.aritxonly.bdfun.core.model.pgc.CollectedSeason
import com.aritxonly.bdfun.feature.library.application.FollowFilter
import com.aritxonly.bdfun.feature.library.application.FollowRow
import com.aritxonly.bdfun.feature.library.application.LibraryFollowState
import com.aritxonly.bdfun.navigateToSpaceCollection
import com.aritxonly.bdfun.presentation.pgc.openBangumi
import com.aritxonly.teakui.chrome.TeakChromeDefaults
import com.aritxonly.teakui.chrome.TrackTeakPageScroll
import com.aritxonly.teakui.navigation.TeakChip
import com.aritxonly.teakui.navigation.TeakSlidingChipRow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 收藏页「追更」：追番 / 追剧 / 合集，分类为 全部 / 追番 / 追剧 / 合集。 */
@Composable
internal fun LibraryFollowPage(runtime: LibraryRuntime) {
    val holder = runtime.follow
    val state by holder.state.collectAsState()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    TrackTeakPageScroll(listState)
    // 追更页也要有悬浮「回到顶部」按钮，并消费收藏页「更多 → 回到顶部」下发的滚动请求。
    RegisterScrollTop(listState, "library")
    val scrollTopTick = runtime.presentation.scrollTopTick
    val seenScrollTop = remember { mutableIntStateOf(scrollTopTick) }
    LaunchedEffect(scrollTopTick) {
        if (scrollTopTick == seenScrollTop.intValue) return@LaunchedEffect
        seenScrollTop.intValue = scrollTopTick
        if (scrollTopTick > 0) listState.animateScrollToItem(0)
    }
    LaunchedEffect(holder) { holder.ensureLoaded() }
    LaunchedEffect(listState, holder, state.filter) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last ->
                val total = listState.layoutInfo.totalItemsCount
                if (total > 0 && last >= total - 3 && state.canLoadMore && !state.loading) holder.loadMore()
            }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState, modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 12.dp, end = 12.dp,
                // 收藏/追更切换在顶栏分段栏里，列表直接从顶栏下方开始。
                top = statusBarTop + TeakChromeDefaults.TopOverlayHeight + 8.dp,
                bottom = TeakChromeDefaults.ContentBottomPadding,
            ),
        ) { followListItems(runtime, state, context) }
        if (state.loading && state.visible.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                com.aritxonly.teakui.chrome.TeakLoadingIndicator(label = "正在加载…")
            }
        }
    }
}

private fun LazyListScope.followListItems(
    runtime: LibraryRuntime, state: LibraryFollowState, context: android.content.Context,
) {
    val holder = runtime.follow
    item(key = "follow-filters") {
        val chips = remember { FollowFilter.entries.map { TeakChip(it.name, it.label) } }
        TeakSlidingChipRow(chips = chips, selectedKey = state.filter.name,
            onSelect = { chip -> FollowFilter.entries.firstOrNull { it.name == chip.key }?.let(holder::setFilter) },
            contentStartPadding = 0.dp, verticalPadding = 6.dp)
    }
    items(state.visible, key = { row ->
        when (row) {
            is FollowRow.Pgc -> "follow-pgc-${row.card.seasonId}"
            is FollowRow.Collection -> "follow-season-${row.season.id}"
        }
    }) { row ->
        when (row) {
            is FollowRow.Pgc -> FollowUpdateRow(row.card) { openBangumi(context, row.card.seasonId) }
            is FollowRow.Collection -> FollowSeasonRow(row.season) {
                navigateToSpaceCollection(context, row.season.mid, row.season.id, row.season.title)
            }
        }
    }
    followFooter(runtime, state)
}

private fun LazyListScope.followFooter(runtime: LibraryRuntime, state: LibraryFollowState) {
    if (state.loadingMore) {
        item(key = "follow-loading-more") {
            Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                MiuixLoadingRow(verticalPadding = 0.dp, label = null)
            }
        }
    } else if (state.loaded && state.visible.isEmpty() && state.error == null) {
        item(key = "follow-empty") {
            Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = when (state.filter) {
                        FollowFilter.Anime -> "还没有追番"
                        FollowFilter.Cinema -> "还没有追剧"
                        FollowFilter.Collection -> "还没有收藏合集"
                        FollowFilter.All -> "还没有追番、追剧或合集"
                    },
                    color = MiuixTheme.colorScheme.onBackgroundVariant, fontSize = 13.sp,
                )
            }
        }
    }
    if (state.error != null && state.visible.isEmpty()) {
        item(key = "follow-error") {
            Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "${state.error}，点击重试",
                    color = MiuixTheme.colorScheme.onBackgroundVariant, fontSize = 13.sp,
                    modifier = Modifier.clickable { runtime.scope.launch { runtime.follow.refresh() } }.padding(16.dp),
                )
            }
        }
    }
}

@Composable
private fun FollowUpdateRow(card: BangumiCard, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    FollowRowShell(
        cover = card.cover, title = card.title, onClick = onClick,
        badge = card.badge.ifBlank { if (card.vip) "大会员" else "" },
    ) {
        Text(
            text = card.indexShow.ifBlank { card.followText },
            color = colors.onBackgroundVariant, fontSize = 12.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
        if (card.vip && card.badge.isNotBlank()) {
            Text(
                text = "大会员", color = BrandPink, fontSize = 10.sp,
                modifier = Modifier.clip(RoundedCornerShape(4.dp))
                    .background(BrandPink.copy(alpha = 0.14f)).padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun FollowSeasonRow(season: CollectedSeason, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    FollowRowShell(cover = season.cover, title = season.title, onClick = onClick, badge = "合集") {
        Text(
            text = "${season.count}个内容",
            color = colors.onBackgroundVariant, fontSize = 12.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
        if (season.upperName.isNotBlank()) {
            Text(
                text = season.upperName, color = colors.onBackgroundVariant, fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 追更列表一行：左侧封面 + 角标，右侧标题与底部一行信息（由 [bottom] 提供）。 */
@Composable
private fun FollowRowShell(
    cover: String, title: String, badge: String, onClick: () -> Unit,
    bottom: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val coverWidth = 150.dp
    val coverHeight = coverWidth * 9f / 16f
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier.width(coverWidth).height(coverHeight).clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceContainerHigh),
        ) {
            if (cover.isNotBlank()) {
                AsyncImage(
                    model = rememberImageRequest(cover), contentDescription = title,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                )
            }
            if (badge.isNotBlank()) {
                Text(
                    text = badge, color = Color.White, fontSize = 10.sp, lineHeight = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                        .clip(RoundedCornerShape(4.dp)).background(BrandPink.copy(alpha = 0.92f))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).height(coverHeight), verticalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = title, color = colors.onBackground, fontSize = 15.sp, lineHeight = 20.sp,
                fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = bottom,
            )
        }
    }
}
