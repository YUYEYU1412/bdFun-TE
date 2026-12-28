package com.aritxonly.bdfun.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.aritxonly.bdfun.core.model.video.VideoItem
import com.aritxonly.bdfun.navigateToSpace
import kotlinx.coroutines.launch

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.VideoScreenPager(
    request: VideoScreenRequest, presentation: VideoScreenPresentation,
    pager: androidx.compose.foundation.pager.PagerState, inlineLayout: VideoInlineLayout,
    pageUi: VideoDetailUiStateHolder, description: VideoDescriptionStateHolder,
    content: VideoScreenContent, actions: VideoDetailViewActions, onRelated: (VideoItem) -> Unit,
) {
    val page = LocalVideoPageState.current
    val context = androidx.compose.ui.platform.LocalContext.current
    // AI 总结：入口是否显示由设置控制；每个视频页一个状态容器，点入口时才请求，分 P 切换会重新拉取。
    val aiEnabled = page.settings.aiSummaryEnabled
    val aiHolder = remember(page) { page.dependencies.controllers.aiConclusion() }
    val aiState by aiHolder.state.collectAsState()
    var aiSheetVisible by remember { mutableStateOf(false) }
    val aiScope = rememberCoroutineScope()
    val aiBvid = content.read.detail?.bvid?.takeIf { it.isNotBlank() } ?: content.video.bvid
    val aiCid = content.selection.cid
    val aiUpMid = content.read.detail?.ownerMid ?: content.video.ownerMid
    val renderActions = VideoDetailRenderActions(
        VideoMetadataActions(actions::toggleFollow, actions::toggleLike, actions::toggleDislike,
            actions::giveCoin, actions::toggleFavorite,
            VideoShareButton(watchLater = page.settings.shareButtonMode == 1) {
                if (page.settings.shareButtonMode == 1) actions.addWatchLater() else actions.shareVideo()
            }, actions::tripleAction,
            onOpenSpace = {
                page.pauseAll()
                navigateToSpace(context, content.read.detail?.ownerMid ?: content.video.ownerMid)
            },
            openAiSummary = {
                aiSheetVisible = true
                aiScope.launch { aiHolder.load(aiBvid, aiCid, aiUpMid) }
            },
            aiSummaryEnabled = aiEnabled && content.read.detail?.isPgc != true,
            toggleSeasonFollow = actions::toggleSeasonFollow),
        onPage = actions::switchPage,
        onRelated = onRelated,
        onToggleSeasonFavorite = actions::toggleSeasonFavorite,
        onSwitchSeason = actions::switchSeason,
        onOpenSeason = { seasonId -> com.aritxonly.bdfun.presentation.pgc.openBangumi(context, seasonId) },
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalCollectionPlaying provides pageUi.playing) {
        VideoDetailContentPager(request, presentation, pager, inlineLayout, pageUi, description,
            content, renderActions, VideoDetailPagerSlots(
                metadata = {
                    val metadata = rememberVideoMetadataAssembly()
                    VideoMetadataVisuals(metadata.appearance, metadata.slots)
                },
                tail = rememberVideoDetailTailSlots(), comments = { pane ->
                    VideoScreenComments(pane, scrollTop = pager.currentPage == 1)
                },
            ))
    }
    if (aiSheetVisible) {
        AiSummarySheet(
            state = aiState,
            onDismiss = { aiSheetVisible = false },
            onRetry = { aiScope.launch { aiHolder.load(aiBvid, aiCid, aiUpMid, force = true) } },
            onSeek = { seconds ->
                page.seekAction?.invoke(seconds * 1000L)
                aiSheetVisible = false
            },
            maxBodyHeight = rememberVideoSheetMaxHeight(
                playerBottomPx = if (presentation.fullscreen) 0f else page.playerBottomPx,
                fullscreen = presentation.fullscreen,
            ),
        )
    }
}

@Composable
internal fun VideoScreenComments(pane: VideoCommentPane, scrollTop: Boolean) {
    val d = pane.detail
    // PGC 评论挂在 epId 上；换集后 bvid/aid/oid 都会变，显式换 key，评论列表、滚动位置、楼中楼全部从新集重建。
    val target = com.aritxonly.bdfun.core.domain.videoCommentTarget(d)
    key(d.bvid, d.aid, target.oid, target.type) {
        CommentScreen(
            request = CommentScreenRequest(aid = d.aid, upMid = if (d.isPgc) 0L else d.ownerMid,
                title = d.title, bvid = d.bvid,
                commentOid = target.oid, commentType = target.type,
                focusRootRpid = pane.root, focusTargetRpid = pane.target),
            onBack = {},
            showCommentCount = false,
            layout = CommentScreenLayout(bare = true, flatList = true,
                insets = CommentScreenInsets(top = pane.topInset, pullRefreshEnabled = pane.playerFullyExpanded),
                trackBackProgress = pane.trackBackProgress, threadPlayerBottom = pane.threadPlayerBottom,
                threadPaneWidth = pane.threadPaneWidth, playerFullscreen = pane.fullscreen,
                scrollTop = scrollTop, compactHeaderSpacing = pane.compactHeaderSpacing),
        )
    }
}
