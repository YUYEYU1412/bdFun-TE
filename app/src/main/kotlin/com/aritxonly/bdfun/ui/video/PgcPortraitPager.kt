package com.aritxonly.bdfun.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.core.model.video.VideoDetail
import com.aritxonly.bdfun.core.model.video.VideoEpisode
import com.aritxonly.bdfun.design.Motion
import com.aritxonly.bdfun.feature.settings.presentation.SettingsBindings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign

/**
 * 番剧/影视专用竖屏模式：沿用竖屏播放器的界面（右侧互动栏、底部栏、详情页按钮、简介/评论面板），
 * 但上下滑切换的是本季正片剧集，不接 UGC 信息流。
 * 当前集内容始终在同一个组合位置，切集只换详情数据，不重建详情页。
 */
@Composable
internal fun PgcPortraitPager(
    mode: PortraitMode, pip: Boolean, settings: SettingsBindings, content: @Composable () -> Unit,
) {
    val episodes = mode.pgcEpisodes
    val currentIndex = remember(episodes, mode.pgcCurrentCid) {
        episodes.indexOfFirst { it.cid == mode.pgcCurrentCid }.coerceAtLeast(0)
    }
    val active = mode.active && !pip
    val canSwipe = active && mode.detailTab == null && !mode.blocked && episodes.size > 1
    val swipe = remember { PgcSwipeState() }
    val scope = rememberCoroutineScope()
    // 外部切集（选集列表/自动连播）时位移归零；滑动切集由切换协程在新一集详情就位后自己归位。
    LaunchedEffect(currentIndex) { if (!swipe.switching) swipe.reset() }
    LaunchedEffect(canSwipe) { if (!canSwipe) swipe.reset() }
    DisposableEffect(swipe) { onDispose { swipe.cancel() } }
    val swipeModifier = if (canSwipe) Modifier.pgcSwipe(swipe, mode, scope) else Modifier
    val step by remember {
        derivedStateOf {
            if (swipe.pending != null) swipe.pendingStep
            else { val v = swipe.offset; if (v < -1f) 1 else if (v > 1f) -1 else 0 }
        }
    }
    Box(
        Modifier.fillMaxSize().clipToBounds()
            .onSizeChanged { swipe.height = it.height.toFloat() }
            .then(swipeModifier),
    ) {
        // 当前集跟手上下移动；它始终在同一个组合位置，滑动过程不会重建详情页。
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = swipe.offset }) {
            PortraitPage(item = null, mode = mode, active = active, current = true,
                bvid = mode.pgcCurrentBvid, settings = settings, content = content)
        }
        // 切集等待期间预览固定显示目标集，不随 currentIndex 变化跳成别的集。
        val preview = swipe.pending ?: episodes.getOrNull(currentIndex + step).takeIf { step != 0 }
        if (preview != null) {
            // 相邻集预览紧贴在当前集的上/下方一起移动：有预取详情时直接画完整界面，视频区保持黑屏。
            val previewDetail = mode.pgcPreviewDetails[preview.cid]
            val seasonDetail = mode.pgcPreviewDetails[mode.pgcCurrentCid]
            Box(Modifier.fillMaxSize().graphicsLayer {
                translationY = if (step > 0) size.height + swipe.offset else -size.height + swipe.offset
            }) {
                // 预览页复用了和原竖屏信息流邻页相同的整套竖屏控件，必须套上 TeakBareTheme。
                TeakBareTheme(settings) { _, _ ->
                    PgcPortraitEpisodePreview(preview, previewDetail, seasonDetail, mode,
                        settings.danmakuOn, settings.danmakuTrendEnabled)
                }
            }
        }
    }
}

/** 上下滑共享位移：跟手拖动只改这里的 offset，松手后由单个协程负责回弹或切集。 */
@Stable
private class PgcSwipeState {
    var offset by mutableFloatStateOf(0f)
    var raw by mutableFloatStateOf(0f)
    var height by mutableFloatStateOf(0f)
    var pending by mutableStateOf<VideoEpisode?>(null)
    var pendingStep by mutableIntStateOf(0)
    var job: Job? = null

    val switching: Boolean get() = job?.isActive == true

    fun drag(delta: Float, currentCid: Long, episodes: List<VideoEpisode>) {
        val h = height
        if (h <= 0f || switching) return
        val next = raw + delta
        val clamped = clampPgcDrag(next, h, currentCid, episodes)
        // 有相邻集时到满页就停住，不再累积多余距离；没有相邻集时保留原始距离做橡皮筋回弹。
        raw = if (abs(clamped) >= h) clamped else next
        offset = clamped
    }

    fun apply(value: Float) {
        offset = value
        raw = value
    }

    fun finish() {
        pending = null
        pendingStep = 0
        raw = 0f
        offset = 0f
        job = null
    }

    fun reset() {
        cancel()
        pending = null
        pendingStep = 0
        raw = 0f
        offset = 0f
    }

    fun cancel() {
        job?.cancel()
        job = null
    }
}

@Composable
private fun Modifier.pgcSwipe(
    state: PgcSwipeState, mode: PortraitMode, scope: CoroutineScope,
): Modifier {
    val flingPx = with(LocalDensity.current) { 650.dp.toPx() }
    val dragState = rememberDraggableState { delta ->
        if (state.switching) return@rememberDraggableState
        state.job?.cancel()
        state.drag(delta, mode.pgcCurrentCid, mode.pgcEpisodes)
    }
    return draggable(
        state = dragState,
        orientation = Orientation.Vertical,
        onDragStopped = { velocity ->
            if (state.switching) return@draggable
            state.job?.cancel()
            val height = state.height
            val episodes = mode.pgcEpisodes
            val index = episodes.indexOfFirst { it.cid == mode.pgcCurrentCid }.coerceAtLeast(0)
            val current = state.offset
            val fling = abs(velocity) >= flingPx
            val up = if (fling) velocity < 0f else current < 0f
            val decided = height > 0f && (fling || abs(current) >= height * 0.22f)
            val target = if (decided) episodes.getOrNull(index + if (up) 1 else -1) else null
            val select = mode.onSelectPgcEpisode
            if (target != null && select != null) {
                mode.foreground?.pause()
                mode.manualPause = false
                state.pending = target
                state.pendingStep = if (up) 1 else -1
                state.job = scope.launch {
                    // 当前集滑出屏幕，把目标集预览推到正中；动画期间不切内容，避免新一集底部信息提前露出。
                    animate(state.offset, if (up) -height else height, animationSpec = tween(160)) { value, _ ->
                        state.apply(value)
                    }
                    // 预览完全盖住后再切详情：界面在预览背后换成新一集，就位后直接归位。
                    mode.foreground?.resetProgress()
                    select(target)
                    withTimeoutOrNull(3000) {
                        snapshotFlow { mode.pgcCurrentCid }.first { it == target.cid }
                    }
                    state.finish()
                }
            } else {
                state.job = scope.launch {
                    animate(
                        initialValue = state.offset, targetValue = 0f,
                        initialVelocity = velocity.coerceIn(-2500f, 2500f),
                        animationSpec = Motion.spring(dampingRatio = 0.86f, stiffness = 380f),
                    ) { value, _ -> state.apply(value) }
                }
            }
        },
    )
}

/** 有相邻集时位移限制在 ±一屏；到第一集/最后一集后改成阻尼橡皮筋，不露出空白。 */
private fun clampPgcDrag(raw: Float, height: Float, currentCid: Long, episodes: List<VideoEpisode>): Float {
    val index = episodes.indexOfFirst { it.cid == currentCid }.coerceAtLeast(0)
    val blocked = (raw < 0f && index >= episodes.lastIndex) || (raw > 0f && index <= 0)
    if (!blocked) return raw.coerceIn(-height, height)
    val limit = height * 0.18f
    return sign(raw) * limit * (1f - exp(-abs(raw) / limit))
}

/** 上下滑时露出的相邻剧集预览页：按预取详情画完整竖屏界面，视频区留黑等新一集首帧。 */
@Composable
private fun PgcPortraitEpisodePreview(
    episode: VideoEpisode, detail: VideoDetail?, seasonDetail: VideoDetail?,
    mode: PortraitMode, danmakuEnabled: Boolean, trendSpace: Boolean,
) {
    val chrome = rememberFullscreenChromeAssembly()
    PortraitPgcPreview(episode, detail, seasonDetail, mode.pgcAuthorFollowers, mode.pgcAuthorVideos,
        mode.pgcOnlineText, danmakuEnabled, trendSpace, chrome.appearance, chrome.slots)
}
