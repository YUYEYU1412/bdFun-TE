package com.aritxonly.bdfun.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalViewConfiguration
import com.aritxonly.bdfun.data.SearchUser
import com.aritxonly.bdfun.data.VideoItem
import com.aritxonly.bdfun.core.model.article.SearchArticleItem

@Composable
internal fun SearchResultPager(
    presentation: SearchResultsPresentation,
    content: com.aritxonly.bdfun.feature.search.application.SearchUiState,
    onOpenVideo: (VideoItem) -> Unit, onOpenUser: (SearchUser) -> Unit,
    onOpenArticle: (SearchArticleItem) -> Unit = {},
    onLoadMore: () -> Unit = {},
    onLoadMoreUsers: () -> Unit = {},
    onLoadMoreLive: () -> Unit = {},
    onLoadMoreArticles: () -> Unit = {},
) {
    CompositionLocalProvider(
        LocalViewConfiguration provides rememberStricterSwipeConfiguration(),
    ) {
        HorizontalPager(
            state = presentation.pager,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            overscrollEffect = null,
        ) { page ->
            SearchResultList(page, presentation, content, onOpenVideo, onOpenUser, onOpenArticle,
                onLoadMore, onLoadMoreUsers, onLoadMoreLive, onLoadMoreArticles)
        }
    }
}
