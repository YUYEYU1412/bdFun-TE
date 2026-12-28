package com.aritxonly.bdfun.ui

import com.aritxonly.teakui.chrome.TeakScrollContainer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.data.SearchUser
import com.aritxonly.bdfun.data.VideoItem
import com.aritxonly.bdfun.core.model.article.SearchArticleItem
import com.aritxonly.bdfun.feature.search.application.SearchUiState
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SearchResultList(
    page: Int, presentation: SearchResultsPresentation,
    content: com.aritxonly.bdfun.feature.search.application.SearchUiState,
    onOpenVideo: (VideoItem) -> Unit, onOpenUser: (SearchUser) -> Unit,
    onOpenArticle: (SearchArticleItem) -> Unit = {},
    onLoadMore: () -> Unit = {},
    onLoadMoreUsers: () -> Unit = {},
    onLoadMoreLive: () -> Unit = {},
    onLoadMoreArticles: () -> Unit = {},
) {
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
    val pageColors = MiuixTheme.colorScheme
    val listState = presentation.listStates[page.coerceIn(0, presentation.listStates.lastIndex)]
    val currentContent by androidx.compose.runtime.rememberUpdatedState(content)
    val loadMore by androidx.compose.runtime.rememberUpdatedState(onLoadMore)
    val loadMoreLive by androidx.compose.runtime.rememberUpdatedState(onLoadMoreLive)
    val loadMoreUsers by androidx.compose.runtime.rememberUpdatedState(onLoadMoreUsers)
    val loadMoreArticles by androidx.compose.runtime.rememberUpdatedState(onLoadMoreArticles)
    if (page == 0 || page == 1 || page == 2 || page == 5) {
        LaunchedEffect(listState, page) {
            snapshotFlow {
                val layout = listState.layoutInfo
                Triple(layout.visibleItemsInfo.lastOrNull()?.index ?: -1, layout.totalItemsCount,
                    pageSize(page, currentContent) to pageLoading(page, currentContent))
            }.collect { (last, total, data) ->
                val (size, loading) = data
                if (!loading && size > 0 && total > 0 && last >= total - 4) {
                    when (page) {
                        0 -> loadMore()
                        1 -> loadMoreArticles()
                        2 -> loadMoreLive()
                        else -> loadMoreUsers()
                    }
                }
            }
        }
    }
    val firstLoading = when (page) {
        0 -> content.loading && !content.loadedOnce
        1 -> !content.articles.loaded && content.articles.error == null && content.articles.items.isEmpty()
        2 -> !content.live.loaded && content.live.error == null && content.live.rooms.isEmpty()
        3 -> content.pgc.loading && content.pgc.bangumi.isEmpty()
        4 -> content.pgc.loading && content.pgc.films.isEmpty()
        else -> content.loading && content.users.isEmpty()
    }
    if (firstLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            com.aritxonly.teakui.chrome.TeakLoadingIndicator(label = "正在加载…")
        }
        return
    }
    TeakScrollContainer(listState, Modifier.fillMaxSize(), maxWidth = videoListMaxWidth()) {
    LazyVerticalGrid(
        columns = videoListGridCells(wide, if (page == 2) 2 else 1),
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            // 顶栏 + Tab 栏 + 一点间距
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() +
                HomeTopBarHeight + if (useSingleRowSearchResults()) 6.dp else 54.dp,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        if (page == 0) searchResultStatusItems(content, pageColors)
        when (page) {
            0 -> {
                popularSearchUserItems(content.popularUsers, onOpenUser, onOpenVideo)
                searchVideoResultItems(content, pageColors, onOpenVideo)
                searchVideoPageFooter(content, pageColors)
            }
            1 -> searchArticleResultItems(content.articles, pageColors, onOpenArticle)
            2 -> searchLiveResultItems(content, pageColors, onLoadMoreLive)
            3 -> searchPgcResultItems(content.pgc.bangumi, content, pageColors, "番剧")
            4 -> searchPgcResultItems(content.pgc.films, content, pageColors, "影视")
            else -> searchUserResultItems(content, pageColors, onOpenUser)
        }

    }
    }
}

private fun pageSize(page: Int, content: SearchUiState): Int = when (page) {
    0 -> content.results.size
    1 -> content.articles.items.size
    2 -> content.live.rooms.size
    else -> content.users.size
}

private fun pageLoading(page: Int, content: SearchUiState): Boolean = when (page) {
    1 -> content.articles.loading || content.articles.error != null
    2 -> content.live.loading || content.live.error != null
    else -> content.loading
}
