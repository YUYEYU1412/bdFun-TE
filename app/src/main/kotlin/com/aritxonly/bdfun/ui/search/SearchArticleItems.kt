package com.aritxonly.bdfun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aritxonly.bdfun.core.model.article.SearchArticleItem
import com.aritxonly.bdfun.feature.search.application.SearchArticleState
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 专栏搜索结果：与视频结果同一套行布局，封面缺失时保留灰色占位。 */
internal fun LazyGridScope.searchArticleResultItems(
    state: SearchArticleState, pageColors: Colors, onOpenArticle: (SearchArticleItem) -> Unit,
) {
    val items = state.items
    itemsIndexed(items = items, key = { index, item -> "article-$index-${item.id}" }) { _, item ->
        SearchArticleRow(item) { onOpenArticle(item) }
    }
    if (state.loaded && !state.loading && items.isEmpty() && state.error == null) {
        item(key = "empty-articles", span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = "没有找到相关专栏",
                color = pageColors.onBackgroundVariant,
                fontSize = 16.sp,
                modifier = Modifier.fillMaxWidth()
                    .height((androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp - 180.dp).coerceAtLeast(200.dp))
                    .wrapContentSize(Alignment.Center),
            )
        }
    }
    state.error?.let { message ->
        if (items.isEmpty()) {
            item(key = "article-error", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = message,
                    color = pageColors.onBackgroundVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                )
            }
        }
    }
    if (items.isNotEmpty()) {
        videoResultFooter(loadingMore = state.paging.loadingMore, end = state.paging.end, colors = pageColors, showLoadingText = false)
    }
}

@Composable
private fun SearchArticleRow(item: SearchArticleItem, onClick: () -> Unit) {
    val anchor = rememberOneTakeAnchor()
    val context = androidx.compose.ui.platform.LocalContext.current
    val colors = MiuixTheme.colorScheme
    val coverWidth = 150.dp
    val coverHeight = coverWidth * 9f / 16f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(anchor.modifier)
            .reuseMediaCardLayer()
            .clickable(interactionSource = null, indication = null, onClick = { anchor.openArticle(context, item.id, onClick) })
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(coverWidth)
                .height(coverHeight)
                .clip(ContinuousCornerShape(10.dp))
                .background(colors.surfaceContainerHigh),
        ) {
            if (item.cover.isNotBlank()) {
                AsyncImage(
                    model = rememberImageRequest(item.cover),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(30.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)))),
            )
            Text(
                text = "专栏",
                color = Color.White,
                fontSize = 10.sp,
                lineHeight = 11.sp,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 5.dp, bottom = 4.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(
            modifier = Modifier.weight(1f).heightIn(min = coverHeight),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = item.title,
                color = colors.onBackground,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val date = com.aritxonly.bdfun.core.common.formatVideoPublishTime(item.pubTime)
                if (date.isNotBlank()) {
                    Text(date, color = colors.onBackgroundVariant, fontSize = 10.sp, maxLines = 1)
                }
                val meta = buildList {
                    if (item.author.isNotBlank()) add(item.author)
                    if (item.view > 0L) add("${formatCount(item.view)} 阅读")
                    if (item.reply > 0L) add("${formatCount(item.reply)} 评论")
                }.joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        color = colors.onBackgroundVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
