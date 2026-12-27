package com.aritxonly.bdfun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.core.model.pgc.BangumiRecommendSeason
import com.aritxonly.bdfun.core.model.video.PgcSection
import com.aritxonly.bdfun.core.model.video.VideoDetail
import com.aritxonly.bdfun.core.model.video.VideoEpisode
import com.aritxonly.bdfun.core.model.video.VideoPage
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 番剧模块（OP / ED / SP / 花絮 …）：标题 + 横向 16:9 卡片，点卡片直接切到该集。
 * 正片为空（未开播综艺）时 section 已经作为选集展示，不再重复。
 */
internal fun LazyListScope.videoDetailPgcModules(
    detail: VideoDetail?, metaReady: Boolean, currentCid: Long, onPage: (VideoPage) -> Unit,
    cover: @Composable (String, Modifier) -> Unit,
) {
    if (detail == null || !metaReady) return
    val sections = detail.pgc?.sections.orEmpty()
    sections.forEachIndexed { index, section ->
        if (section.episodes.isEmpty()) return@forEachIndexed
        item(key = "pgc-module-$index-${section.title}") {
            PgcModuleSection(section, currentCid, onPage, cover)
        }
    }
}

@Composable
private fun PgcModuleSection(
    section: PgcSection, currentCid: Long, onPage: (VideoPage) -> Unit,
    cover: @Composable (String, Modifier) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = section.title, color = colors.onBackground, fontSize = 15.sp,
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text("${section.episodes.size} 集", color = colors.onBackgroundVariant, fontSize = 12.sp)
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(section.episodes, key = { "${it.epId}-${it.cid}" }) { episode ->
                PgcModuleCard(
                    episode = episode, active = episode.cid == currentCid, cover = cover,
                ) { onPage(episode.toVideoPage()) }
            }
        }
    }
}

/** 模块卡片：16:9 封面 + 右下角时长 + 标题。 */
@Composable
private fun PgcModuleCard(
    episode: VideoEpisode, active: Boolean, cover: @Composable (String, Modifier) -> Unit,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = Modifier.width(140.dp)
            .clickable(interactionSource = null, indication = null, onClick = onClick),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceContainerHigh),
        ) {
            cover(episode.cover, Modifier.fillMaxSize())
            if (episode.duration > 0) {
                Text(
                    text = formatPlayTime(episode.duration * 1000L),
                    color = Color.White, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = episode.title.ifBlank { episode.shortTitle },
            color = if (active) colors.primary else colors.onBackground,
            fontSize = 12.5.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 番剧推荐（`/pgc/web/recommend/related/recommend`）：16:9 封面 + 标题 + 角标 / 更新信息。 */
internal fun LazyListScope.videoDetailPgcRelated(
    metaReady: Boolean, related: List<BangumiRecommendSeason>, onOpenSeason: (Long) -> Unit,
    cover: @Composable (String, Modifier) -> Unit,
) {
    if (!metaReady || related.isEmpty()) return
    item(key = "pgc-related-title") {
        Text(
            text = "番剧推荐",
            color = MiuixTheme.colorScheme.onBackground,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
        )
    }
    items(related, key = { "pgc-related-${it.seasonId}" }) { item ->
        PgcRelatedRow(item, cover) { onOpenSeason(item.seasonId) }
    }
}

@Composable
private fun PgcRelatedRow(
    item: BangumiRecommendSeason, cover: @Composable (String, Modifier) -> Unit, onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(140.dp).aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceContainerHigh),
        ) {
            cover(item.cover, Modifier.fillMaxSize())
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.title, color = colors.onBackground, fontSize = 14.sp, lineHeight = 19.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item.badge.isNotBlank()) {
                    Text(
                        text = item.badge, color = Color.White, fontSize = 9.5.sp, lineHeight = 12.sp,
                        maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp))
                            .background(colors.primary)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                val meta = listOf(
                    item.rating.takeIf { it.isNotBlank() }?.let { "评分 $it" }.orEmpty(),
                    item.indexShow,
                ).filter { it.isNotBlank() }.joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta, color = colors.onBackgroundVariant, fontSize = 11.5.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
