package com.aritxonly.bdfun.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.aritxonly.bdfun.core.application.PlaybackVideoOutputMode

@Composable
fun VideoPlayerEntry(
    media: VideoMediaInput, presentation: VideoPlayerPresentation,
    actions: VideoPlayerActions, modifier: Modifier = Modifier, ports: PlayerEntryPorts,
    halfMoreOpen: MutableState<Boolean>,
) {
    val ui = remember(halfMoreOpen) {
        VideoPlayerUiStateHolder(
            ports.defaultSpeed(), ports.autoPlayNext(), ports.loopMode(), presentation.fullscreen, halfMoreOpen,
        )
    }
    val slot = LocalPortraitSlot.current
    val playback = remember(slot) {
        slot?.player ?: ports.createPlayback()
    }
    // 评论区时间点需要页面级的 seek 端口；播放器组合/释放时同步登记与清理。
    val latestPresentation by androidx.compose.runtime.rememberUpdatedState(presentation)
    androidx.compose.runtime.DisposableEffect(playback, ports.engine.page) {
        ports.engine.page.seekAction = { positionMs ->
            // 画中画里看不到评论面板，任何触发都只跳进度，避免视频在后台被评论误拉起播。
            if (latestPresentation.pictureInPicture) playback.seekTo(positionMs)
            else playback.seekToAndPlay(positionMs)
        }
        onDispose { ports.engine.page.seekAction = null }
    }
    val observed = rememberPlayerObservedState(playback)
    // 发送同款弹幕确认弹窗画在页面顶层浮层里：播放器只登记发送与全屏取帧端口。
    androidx.compose.runtime.DisposableEffect(ui, ports.engine.page) {
        val page = ports.engine.page
        page.hotDanmakuSend.bind(
            owner = ui,
            send = { text -> ui.danmakuHit.sendSame?.invoke(text) == true },
            captureFrame = { ui.playerViewRef.value?.portraitTransitionFrame() },
        )
        onDispose { page.hotDanmakuSend.unbind(ui) }
    }
    BindPlayerAutoFullscreen(media.bvid, presentation, observed, actions.navigation)
    BindPlayerInitialEffects(playback, media, ui, ports.engine)
    val tracking = remember { ports.tracking() }
    val sponsor = rememberPlayerSponsor(media.bvid, presentation.fullscreenInfo.currentCid, tracking, observed,
        ports.sponsorBlock, ports.engine.diagnostics.toast)
    // 高能进度条：按当前分 P 拉取弹幕活跃度曲线；开关关闭、番剧无数据时为空，进度条上不画曲线。
    val trendHolder = remember { ports.danmakuTrend.holder() }
    val trendState by trendHolder.state.collectAsState()
    val trendCid = presentation.fullscreenInfo.currentCid
    val trendEnabled = ports.danmakuTrend.enabled()
    androidx.compose.runtime.LaunchedEffect(media.detail?.aid, media.bvid, trendCid, trendEnabled) {
        trendHolder.load(media.detail?.aid ?: 0L, media.bvid, trendCid, trendEnabled)
    }
    val danmakuTrend = trendState.trend.takeIf {
        trendEnabled && trendState.bvid == media.bvid && trendState.cid == trendCid
    }
    val story = LocalPortraitMode.current?.active == true
    BindPlayerPresentationSetup(media, presentation, ui, ports.engine, story || observed.portraitVideo.value)
    val latencyMs = ports.bluetoothLatency()
    val continuing = !story && BindPlayerContinuation(playback, presentation.fullscreenInfo, actions.transport.onPageSelected, ui,
        ports.engine.page, ports.queue, ports.engine.diagnostics.toast)
    BindPlayerEngineEffects(playback, observed, media, presentation, actions, ui, tracking, ports.engine)
    val audioOnly by ui.fsAudioOnly
    val sheetOpen = story && (LocalPortraitMode.current?.detailTab != null || LocalPortraitSheetHeight.current > 0f)
    val danmakuVisible = !sheetOpen && !audioOnly && ports.danmakuOn() && media.danmaku.isNotEmpty()
    val playing by observed.playing
    BindPlayerHotDanmaku(playback, danmakuVisible, ui)
    BindPlayerDanmakuClock(playback, playing, danmakuVisible, ui, media.danmakuCid)
    BindPlayerSystemBars(presentation.fullscreen, presentation.immersiveStatusBar, ui, story || observed.portraitVideo.value)
    val outputTarget by playback.videoOutputTarget.collectAsState()
    BindPlayerWindowBrightness(media.bvid, presentation.fullscreenInfo.currentCid, presentation.pictureInPicture)
    BindPlayerHdrWindow(outputTarget?.mode ?: PlaybackVideoOutputMode.Standard)
    val visibleQualityId = outputTarget?.qualityId
    val visiblePresentation = if (media.autoQuality || visibleQualityId == media.quality?.id) presentation else {
        presentation.withQualityLabel(media.info?.qualities?.firstOrNull { it.id == visibleQualityId }?.label)
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalSponsorSegments provides sponsor.segments,
        LocalSponsorCategoryColors provides sponsor.categoryColors,
        LocalDanmakuTrend provides danmakuTrend,
    ) {
        VideoPlayerLayout(playback, observed, media, visiblePresentation, actions, ui, danmakuVisible, latencyMs, sponsor, modifier,
            ports.render(playback, media, visiblePresentation, actions, ui), continuing)
    }
}

private fun VideoPlayerPresentation.withQualityLabel(label: String?): VideoPlayerPresentation {
    if (label == null || label == fullscreenInfo.qualityLabel) return this
    return copy(fullscreenInfo = fullscreenInfo.copy(media = fullscreenInfo.media.copy(qualityLabel = label)))
}
