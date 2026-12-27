package com.aritxonly.bdfun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.core.model.video.PgcDetailInfo
import com.aritxonly.bdfun.core.model.video.PgcSeasonRef
import com.aritxonly.bdfun.core.model.video.VideoDetail
import com.aritxonly.bdfun.core.model.video.VideoEpisode
import com.aritxonly.bdfun.core.model.video.VideoPage
import com.aritxonly.teakui.TeakIconButton
import com.aritxonly.teakui.icons.AdaptiveTeakUIIcons.Companion.current as teakIcons
import com.aritxonly.teakui.icons.AppGlyph
import com.aritxonly.teakui.modal.MiuixBottomSheet
import com.aritxonly.teakui.modal.SheetHeight
import com.aritxonly.teakui.navigation.TeakChip
import com.aritxonly.teakui.navigation.TeakSlidingChipRow
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 选集里的剧集：正片为空时（未开播的综艺等）退回全部剧集（section 已经并在 episodes 里）。 */
internal fun pgcEpisodeList(detail: VideoDetail): List<VideoEpisode> {
    val pgc = detail.pgc ?: return emptyList()
    return if (pgc.mainEpisodeCount > 0) detail.episodes.take(pgc.mainEpisodeCount) else detail.episodes
}

/** 选集标题右侧的更新说明，例如「连载中，更新至第1285话，每周六19:30更新」。 */
internal fun pgcEpisodesStatus(pgc: PgcDetailInfo, count: Int): String {
    val title = pgc.newEpTitle.trim()
    val rawDesc = pgc.newEpDesc.trim()
    // 接口的 desc 有时就是「连载中」，避免拼出「连载中，更新至第660话，连载中」。
    val desc = rawDesc.removePrefix("连载中").trim().trimStart('，', ',', '、', ' ')
    return when {
        pgc.isFinished && title.isNotBlank() -> "已完结，全 $title 话"
        pgc.isFinished -> rawDesc.ifBlank { "已完结" }
        title.isNotBlank() && desc.isNotBlank() -> "连载中，更新至第${title}话，$desc"
        title.isNotBlank() -> "连载中，更新至第${title}话"
        desc.isNotBlank() -> rawDesc
        count > 0 -> "共 $count 话"
        else -> ""
    }
}

internal fun VideoEpisode.toVideoPage(): VideoPage = VideoPage(
    cid = cid, page = 1, part = title, duration = duration, firstFrame = cover,
)

/**
 * 番剧/影视选集（对齐原版 B 站）：标题 + 更新说明 + 版本标签 + 横向剧集卡片，
 * 点标题展开完整选集面板；普通稿件与 UGC 合集仍走原来的合集卡片。
 */
internal fun androidx.compose.foundation.lazy.LazyListScope.videoDetailPgcEpisodes(
    detail: VideoDetail?, metaReady: Boolean, currentCid: Long,
    onPage: (VideoPage) -> Unit, maxSheetHeight: Dp, onSwitchSeason: (Long) -> Unit,
) {
    if (detail == null || !metaReady) return
    val pgc = detail.pgc ?: return
    val episodes = pgcEpisodeList(detail)
    if (episodes.isEmpty() && pgc.seasons.size <= 1) return
    item(key = "pgc-episodes") {
        PgcEpisodesSection(pgc, episodes, currentCid, maxSheetHeight, onPage, onSwitchSeason)
    }
}

@Composable
private fun PgcEpisodesSection(
    pgc: PgcDetailInfo, episodes: List<VideoEpisode>, currentCid: Long, maxSheetHeight: Dp,
    onPage: (VideoPage) -> Unit, onSwitchSeason: (Long) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val currentIndex = pgcCurrentIndex(episodes, currentCid, pgc.lastEpId)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        PgcEpisodesHeader(pgcEpisodesStatus(pgc, episodes.size)) { open = true }
        if (pgc.seasons.size > 1) {
            Spacer(Modifier.height(2.dp))
            PgcSeasonChips(pgc.seasons, pgc.seasonId, startPadding = 16.dp, onSwitchSeason)
        }
        if (episodes.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            PgcEpisodeRow(episodes, currentIndex) { episode -> onPage(episode.toVideoPage()) }
        }
    }
    // 一直保留组合，关闭时面板才能播完收起动画（和分 P / 合集面板同一套）。
    VideoPgcEpisodesSheet(
        show = open, pgc = pgc, episodes = episodes, currentIndex = currentIndex,
        maxBodyHeight = maxSheetHeight, onDismiss = { open = false },
        onPage = { episode ->
            open = false
            onPage(episode.toVideoPage())
        },
        onSwitchSeason = onSwitchSeason,
    )
}

internal fun pgcCurrentIndex(episodes: List<VideoEpisode>, currentCid: Long, lastEpId: Long): Int {
    val byCid = episodes.indexOfFirst { it.cid == currentCid }
    if (byCid >= 0) return byCid
    val byEp = episodes.indexOfFirst { it.epId == lastEpId }
    return byEp.coerceAtLeast(0)
}

@Composable
private fun PgcEpisodesHeader(status: String, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val tapFeedback = com.aritxonly.teakui.theme.rememberTeakTapFeedback()
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(interactionSource = null, indication = null) { tapFeedback(); onClick() }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("选集", color = colors.onBackground, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(10.dp))
        Text(
            text = status, color = colors.onBackgroundVariant, fontSize = 12.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(4.dp))
        AppGlyph(teakIcons.ChevronForward, colors.onBackgroundVariant, size = 17.dp)
    }
}

/** 版本标签（TV 版 / 中配版 …）：和收藏夹 / 直播分区同一套滑动选中底色。 */
@Composable
private fun PgcSeasonChips(
    seasons: List<PgcSeasonRef>, selectedId: Long, startPadding: Dp, onSwitchSeason: (Long) -> Unit,
) {
    val chips = remember(seasons) { seasons.map { TeakChip(it.seasonId, it.title) } }
    val selected = seasons.firstOrNull { it.seasonId == selectedId }?.seasonId ?: seasons.first().seasonId
    val scrollState = rememberPgcChipScroll(chips, selected, startPadding)
    TeakSlidingChipRow(
        chips = chips, selectedKey = selected,
        onSelect = { chip -> (chip.key as? Long)?.takeIf { it != selected }?.let(onSwitchSeason) },
        contentStartPadding = startPadding,
        verticalPadding = 4.dp,
        scrollState = scrollState,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** 首枚选中的版本可能不在最左边，进页面时把它滚进可视区。 */
@Composable
private fun rememberPgcChipScroll(chips: List<TeakChip>, selected: Any?, startPadding: Dp) =
    rememberChipScrollState(chips, selected, startPadding, fontSize = 13.sp)

@Composable
internal fun rememberChipScrollState(
    chips: List<TeakChip>, selected: Any?, startPadding: Dp, fontSize: androidx.compose.ui.unit.TextUnit,
): androidx.compose.foundation.ScrollState {
    val initial = rememberChipInitialOffset(chips, selected, startPadding, fontSize)
    return rememberScrollState(initial)
}

@Composable
private fun rememberChipInitialOffset(
    chips: List<TeakChip>, selected: Any?, startPadding: Dp, fontSize: androidx.compose.ui.unit.TextUnit,
): Int {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelStyle = LocalTextStyle.current.merge(TextStyle(fontSize = fontSize))
    val padPx = with(density) { 16.dp.roundToPx() }
    val gapPx = with(density) { 8.dp.roundToPx() }
    val startPx = with(density) { startPadding.roundToPx() }
    return remember(chips, selected, labelStyle, density) {
        val index = chips.indexOfFirst { it.key == selected }.coerceAtLeast(0)
        var offset = startPx
        for (i in 0 until index) {
            offset += measurer.measure(AnnotatedString(chips[i].label), labelStyle, maxLines = 1).size.width + padPx * 2 + gapPx
        }
        offset
    }
}

@Composable
private fun PgcEpisodeRow(episodes: List<VideoEpisode>, currentIndex: Int, onSelect: (VideoEpisode) -> Unit) {
    val listState = rememberLazyListState()
    LaunchedEffect(episodes, currentIndex) {
        if (episodes.isNotEmpty()) listState.scrollToItem((currentIndex - 1).coerceIn(0, episodes.lastIndex))
    }
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        itemsIndexed(episodes, key = { _, ep -> "${ep.epId}-${ep.cid}" }) { index, episode ->
            PgcEpisodeCard(
                episode = episode, active = index == currentIndex,
                modifier = Modifier.width(148.dp),
                onClick = { onSelect(episode) },
            )
        }
    }
}

/** 选集卡片：第一行「第 1248 话」/「OP4」，第二行分集标题，右上角会员角标，播放中高亮。 */
@Composable
internal fun PgcEpisodeCard(
    episode: VideoEpisode, active: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, minHeight: Dp = 64.dp,
) {
    val colors = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .heightIn(min = minHeight)
            .clip(shape)
            .background(if (active) colors.primary.copy(alpha = 0.12f) else colors.surfaceContainer)
            .clickable(interactionSource = null, indication = null, onClick = onClick),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (active) {
                    CollectionPulse(colors.primary)
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    text = episode.shortTitle.ifBlank { episode.title },
                    color = if (active) colors.primary else colors.onBackground,
                    fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = if (episode.badge.isNotBlank()) 26.dp else 0.dp),
                )
            }
            if (episode.subtitle.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = episode.subtitle,
                    color = if (active) colors.primary.copy(alpha = 0.85f) else colors.onBackgroundVariant,
                    fontSize = 11.5.sp, lineHeight = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (episode.badge.isNotBlank()) {
            Box(
                modifier = Modifier.align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(topEnd = 12.dp, bottomStart = 10.dp))
                    .background(colors.primary)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(episode.badge, color = Color.White, fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1)
            }
        }
    }
}

/** 展开后的选集面板：版本标签 + 更新说明 + 每 50 话分段 + 两列剧集网格（对齐原版 B 站）。 */
@Composable
private fun VideoPgcEpisodesSheet(
    show: Boolean, pgc: PgcDetailInfo, episodes: List<VideoEpisode>, currentIndex: Int,
    maxBodyHeight: Dp, onDismiss: () -> Unit, onPage: (VideoEpisode) -> Unit,
    onSwitchSeason: (Long) -> Unit,
) {
    MiuixBottomSheet(
        show = show,
        title = "选集",
        onDismissRequest = onDismiss,
        sheetHeight = SheetHeight.MEDIUM,
        maxBodyHeight = maxBodyHeight,
        endAction = {
            TeakIconButton(onClick = onDismiss) {
                Icon(teakIcons.Close, contentDescription = "关闭")
            }
        },
    ) { padding ->
        PgcEpisodesSheetBody(pgc, episodes, currentIndex, show, padding, onPage, onSwitchSeason)
    }
}

@Composable
private fun PgcEpisodesSheetBody(
    pgc: PgcDetailInfo, episodes: List<VideoEpisode>, currentIndex: Int, show: Boolean,
    padding: PaddingValues, onPage: (VideoEpisode) -> Unit, onSwitchSeason: (Long) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val ranges = ((episodes.size + PGC_RANGE_SIZE - 1) / PGC_RANGE_SIZE).coerceAtLeast(1)
    var rangeIndex by remember(pgc.seasonId, episodes.size) {
        mutableIntStateOf((currentIndex / PGC_RANGE_SIZE).coerceIn(0, ranges - 1))
    }
    val gridState = rememberLazyGridState()
    LaunchedEffect(show, pgc.seasonId, episodes.size) {
        if (!show || episodes.isEmpty()) return@LaunchedEffect
        rangeIndex = (currentIndex / PGC_RANGE_SIZE).coerceIn(0, ranges - 1)
        gridState.scrollToItem((currentIndex - rangeIndex * PGC_RANGE_SIZE).coerceAtLeast(0))
    }
    Column(Modifier.fillMaxWidth().padding(padding)) {
        // 版本标签、更新说明与区间胶囊固定在顶部，只有下面的剧集网格滚动。
        if (pgc.seasons.size > 1) PgcSeasonChips(pgc.seasons, pgc.seasonId, startPadding = 16.dp, onSwitchSeason)
        val status = pgcEpisodesStatus(pgc, episodes.size)
        if (status.isNotBlank()) {
            Text(
                text = status, color = colors.onBackgroundVariant, fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 8.dp),
            )
        }
        if (ranges > 1) {
            PgcRangeChips(ranges, episodes.size, rangeIndex, startPadding = 16.dp) { rangeIndex = it }
            Spacer(Modifier.height(4.dp))
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = gridState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            pgcEpisodeRangeItems(episodes, currentIndex, rangeIndex, onPage)
        }
    }
}

private fun LazyGridScope.pgcEpisodeRangeItems(
    episodes: List<VideoEpisode>, currentIndex: Int, rangeIndex: Int, onPage: (VideoEpisode) -> Unit,
) {
    val start = rangeIndex * PGC_RANGE_SIZE
    val end = minOf(episodes.size, start + PGC_RANGE_SIZE)
    if (start >= end) return
    gridItemsIndexed(
        items = episodes.subList(start, end),
        key = { _, ep -> "pgc-sheet-${ep.epId}-${ep.cid}" },
    ) { offset, episode ->
        PgcEpisodeCard(
            episode = episode, active = start + offset == currentIndex,
            onClick = { onPage(episode) }, modifier = Modifier.fillMaxWidth(), minHeight = 68.dp,
        )
    }
}

/** 每 50 话一段的区间标签，如「1-50」「1251-1288」。 */
@Composable
private fun PgcRangeChips(
    count: Int, total: Int, selected: Int, startPadding: Dp, onSelect: (Int) -> Unit,
) {
    val chips = remember(count, total) {
        (0 until count).map { index ->
            val start = index * PGC_RANGE_SIZE + 1
            val end = minOf(total, (index + 1) * PGC_RANGE_SIZE)
            TeakChip(index, "$start-$end")
        }
    }
    val scrollState = rememberPgcChipScroll(chips, selected, startPadding)
    TeakSlidingChipRow(
        chips = chips, selectedKey = selected,
        onSelect = { chip -> (chip.key as? Int)?.let(onSelect) },
        contentStartPadding = startPadding,
        verticalPadding = 2.dp,
        scrollState = scrollState,
        modifier = Modifier.fillMaxWidth(),
    )
}

private const val PGC_RANGE_SIZE = 50
