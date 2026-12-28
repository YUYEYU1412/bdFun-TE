package com.aritxonly.bdfun.ui

import androidx.compose.foundation.pager.PagerState
import com.aritxonly.bdfun.core.model.video.VideoDetail
import com.aritxonly.bdfun.feature.video.application.VideoPlaybackSelection
import com.aritxonly.bdfun.feature.video.presentation.observeVideoFeatureState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect

@Composable
fun VideoDetailEntry(
    isLoggedIn: () -> Boolean, request: VideoScreenRequest, presentation: VideoScreenPresentation, events: VideoScreenEvents,
    pager: PagerState, ports: VideoDetailScreenPorts,
) {
    val holders = rememberVideoScreenStateHolders(request, ports.state, ports.effects.publishFullscreen)
    // 稍后再看入口：按当前 bvid 取本地合集，塞进详情后选集/连播都走合集系统。
    val localCollection = ports.localCollectionFor(request.video.bvid)
    androidx.compose.runtime.LaunchedEffect(request.video.bvid, localCollection.first) {
        holders.controllers.detail.setLocalCollection(localCollection.first, localCollection.second)
    }
    val collected = key(request.video.bvid) {
        observeVideoFeatureState(holders.controllers.detail, holders.controllers.selection,
            holders.controllers.interaction, holders.metadata)
    }
    val (detail, selection, interaction, metadata) = collected
    val portraitMode = LocalPortraitMode.current
    LaunchedEffect(request.video.bvid, detail.error, detail.playError) {
        if (portraitMode?.active == true && (detail.error != null || detail.playError != null)) {
            portraitMode.failedVideo = request.video.bvid
        }
    }
    // 只更新当前标识；真正退出时仍由 Activity 清理读取缓存。
    LaunchedEffect(selection.bvid) { ports.publishBvid(selection.bvid) }
    // Tab 在 Activity 覆盖层里，拿不到 read.detail，评论数只能单向发布出去。
    // 换集/PGC 换集/缓存恢复都会替换 detail，这里跟着刷。
    val commentCount = detail.detail?.reply ?: 0L
    LaunchedEffect(commentCount) { events.onCommentCount(commentCount) }
    val playing by holders.ui.playing
    // 超分辨率开启时过滤掉 HDR / 杜比视界档位：Media3 的 GL 效果管线不能在同一播放器里切 HDR/SDR 输入。
    val allQualities = detail.playInfo?.qualities.orEmpty()
    val qualities = if (ports.superResolution()) {
        allQualities.filterNot { com.aritxonly.bdfun.core.domain.isHdrOrDolbyQuality(it) }.ifEmpty { allQualities }
    } else allQualities
    val selectedQuality = if (selection.autoQuality) {
        ports.automaticQuality.select(qualities)
    } else {
        qualities.firstOrNull { it.id == selection.quality } ?: qualities.firstOrNull()
    }
    // 半屏不再压清晰度：设置里选多少就是多少，「自动」档则由自动选档器按网络决定。
    // 之前「半屏先 720P、全屏再升级」的策略会让手动选的最高档在小窗里被悄悄降掉。
    val quality = selectedQuality
    // 用当前清晰度/详情/入口快照的真实宽高比判断竖屏视频；都读不到才按原来的 16:9 处理。
    val videoAspectRatio = rememberStableVideoAspectRatio(quality, detail.detail, request.video,
        key = request.video.bvid to request.seasonId)
    val inlineLayout = rememberVideoInlineLayout(selection.bvid, playing, pager.currentPage,
        presentation.paneLayout, presentation.immersiveStatusBar, presentation.statusBarTop, ports.collapse,
        videoAspectRatio)
    val scope = rememberCoroutineScope()
    val actions = rememberVideoDetailActions(isLoggedIn, request, holders, scope, events.onBack, ports.actionHost)
    // 番剧/影视竖屏模式：把本季正片剧集与切集动作交给竖屏播放器（上下滑切集，不接 UGC 信息流）。
    BindPgcPortraitEpisodes(portraitMode, detail.detail, selection, actions,
        metadata.followers, metadata.videos, metadata.onlineText,
        prefetch = { holders.controllers.detail.prefetchPgcEpisode(it) })
    val content = VideoScreenContent(request.video, detail, selection, interaction, metadata, quality, isLoggedIn())
    BindVideoDetailEffects(request, content, holders, actions, pager, ports.load, ports.effects,
        presentation.autoRotate, autoFullscreen = presentation.autoFullscreen)
    ports.slots.layout(VideoDetailLayoutContent(request, presentation, events, pager, inlineLayout,
        holders, content, actions, scope))
    ports.slots.sheets(holders.ui, interaction, actions)
}

@Composable
private fun BindPgcPortraitEpisodes(
    mode: PortraitMode?, detail: VideoDetail?, selection: VideoPlaybackSelection,
    actions: VideoDetailViewActions, followers: Long, videos: Long, onlineText: String,
    prefetch: suspend (Long) -> VideoDetail?,
) {
    val pgcDetail = detail?.takeIf { it.isPgc }
    SideEffect {
        if (mode == null) return@SideEffect
        if (detail != null && mode.pgcContent != detail.isPgc) mode.pgcContent = detail.isPgc
        val episodes = pgcDetail?.let(::pgcEpisodeList).orEmpty()
        if (mode.pgcEpisodes != episodes) mode.pgcEpisodes = episodes
        if (mode.pgcCurrentCid != selection.cid) mode.pgcCurrentCid = selection.cid
        if (mode.pgcCurrentBvid != selection.bvid) mode.pgcCurrentBvid = selection.bvid
        mode.onSelectPgcEpisode = if (pgcDetail != null) { ep -> actions.switchPage(ep.toVideoPage()) } else null
        if (pgcDetail != null && mode.pgcPreviewDetails[pgcDetail.cid] != pgcDetail) {
            mode.pgcPreviewDetails[pgcDetail.cid] = pgcDetail
        }
        if (mode.pgcAuthorFollowers != followers) mode.pgcAuthorFollowers = followers
        if (mode.pgcAuthorVideos != videos) mode.pgcAuthorVideos = videos
        if (mode.pgcOnlineText != onlineText) mode.pgcOnlineText = onlineText
    }
    // 竖屏里预取相邻两集详情：滑到下一集时标题、作者、互动栏立刻完整显示，不用等详情接口。
    val active = mode?.active == true && pgcDetail != null
    val episodes = pgcDetail?.let(::pgcEpisodeList).orEmpty()
    val index = episodes.indexOfFirst { it.cid == pgcDetail?.cid }
    LaunchedEffect(active, pgcDetail?.cid, episodes) {
        if (!active || mode == null || index < 0) return@LaunchedEffect
        for (step in intArrayOf(1, -1)) {
            val ep = episodes.getOrNull(index + step) ?: continue
            if (ep.epId <= 0L || mode.pgcPreviewDetails.containsKey(ep.cid)) continue
            prefetch(ep.epId)?.let { mode.pgcPreviewDetails[ep.cid] = it }
        }
    }
}
