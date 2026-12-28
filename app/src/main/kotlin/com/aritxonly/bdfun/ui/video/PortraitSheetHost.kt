package com.aritxonly.bdfun.ui

import com.aritxonly.bdfun.design.Motion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.presentation.common.PageClickSpec
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.aritxonly.teakui.chrome.TeakGrabberBar
import com.aritxonly.teakui.chrome.TeakPageMaterialFrom
import com.aritxonly.teakui.chrome.LocalTeakPageScrollState
import com.aritxonly.teakui.chrome.LocalProgressiveTopBarMaterialHosted
import com.aritxonly.teakui.chrome.rememberTeakPageScrollState
import com.aritxonly.teakui.chrome.TrackTeakPageScroll
import com.aritxonly.teakui.material.LocalTeakBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val SheetFraction = .61f
private val HeaderHeight = 74.dp

/** 竖屏详情面板的拖拽状态：上拉阻尼、松手弹簧回弹；下拉跟随手指。 */
private class PortraitSheetDrag(
    val offsetY: Animatable<Float, *>,
    val snap: Channel<Float>,
    val settle: () -> Unit,
)

@Composable
internal fun PortraitSheetHost(
    content: VideoScreenContent, presentation: VideoScreenPresentation,
    body: @Composable () -> Unit,
) {
    val mode = LocalPortraitMode.current
    val tab = if (mode?.active == true && !presentation.pictureInPicture) mode.detailTab else null
    val height by animateFloatAsState(targetValue = if (tab != null) SheetFraction else 0f, animationSpec = Motion.tween(245), label = "portraitSheet")
    val scope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }
    val dragSnap = remember { Channel<Float>(Channel.CONFLATED) }
    LaunchedEffect(dragOffsetY) { for (target in dragSnap) dragOffsetY.snapTo(target) }
    val drag = remember(dragOffsetY, dragSnap, scope) {
        PortraitSheetDrag(dragOffsetY, dragSnap) {
            scope.launch {
                dragOffsetY.animateTo(0f, animationSpec = Motion.spring(dampingRatio = 0.86f, stiffness = 380f))
            }
        }
    }
    // 向上拉（dragOffsetY 为负）不整体平移：把面板表面向下延长同样的高度，内容上移、表面一直铺到屏幕底边。
    val liftModifier = Modifier.layout { measurable, constraints ->
        val lift = (-dragOffsetY.value).roundToInt().coerceAtLeast(0)
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height + lift) { placeable.place(0, 0) }
    }
    Box(Modifier.fillMaxSize().then(if (height > 0f) Modifier.background(Color.Black) else Modifier)) {
        CompositionLocalProvider(LocalPortraitSheetHeight provides height, content = body)
        if (mode != null && (tab != null || height > 0f)) {
            val pager = rememberPagerState(initialPage = tab ?: 0) { 2 }
            val background = com.aritxonly.teakui.theme.LocalTeakContentColors.current.background
            val listBackdrop = rememberLayerBackdrop { drawRect(background); drawContent() }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .graphicsLayer { translationY = size.height * (1f - height / SheetFraction) + dragOffsetY.value.coerceAtLeast(0f) }
                .clip(TopContinuousCornerShape(22.dp))
                .background(background)
                .then(liftModifier)
                .fillMaxHeight(SheetFraction)) {
                PortraitSheetContent(content, presentation, mode, pager, listBackdrop, drag)
            }
            if (pager.currentPage != 0 || pager.currentPageOffsetFraction > 0f) CompositionLocalProvider(LocalTeakBackdrop provides listBackdrop) {
                Box(Modifier.matchParentSize().graphicsLayer {
                    translationX = size.width * (1f - pager.currentPage - pager.currentPageOffsetFraction)
                    translationY = size.height * (SheetFraction - height) + dragOffsetY.value
                }) { PortraitCommentOverlay() }
            }
        }
    }
}

@Composable
private fun PortraitSheetContent(
    content: VideoScreenContent, presentation: VideoScreenPresentation,
    mode: PortraitMode, pager: androidx.compose.foundation.pager.PagerState,
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop,
    drag: PortraitSheetDrag,
) {
    val scope = rememberCoroutineScope()
    val detail = content.read.detail
    val descriptionScroll = rememberTeakPageScrollState()
    val commentsScroll = rememberTeakPageScrollState()
    // 面板已在视频下方，评论列表不应再为窗口状态栏留出一段不可滚动的区域。
    Box(Modifier.fillMaxSize().consumeWindowInsets(WindowInsets.statusBars).layerBackdrop(backdrop)) {
        HorizontalPager(
            pager, Modifier.fillMaxSize(), verticalAlignment = Alignment.Top,
            overscrollEffect = null,
        ) { page ->
            CompositionLocalProvider(LocalTeakPageScrollState provides if (page == 0) descriptionScroll else commentsScroll) {
            if (page == 0) {
                val context = androidx.compose.ui.platform.LocalContext.current
                PortraitDescription(content) {
                    com.aritxonly.bdfun.navigateToVideo(context, it, fromVideoPage = true)
                }
            } else if (detail != null) {
                VideoScreenComments(VideoCommentPane(detail, 0, 0, HeaderHeight, true,
                    presentation.paneLayout.heightDp.dp * (1f - SheetFraction), null, false, true), scrollTop = false)
            }
            }
        }
        VideoTabFade(extraHeight = 22.dp)
    }
    // 只采集列表。标签栏、楼中楼与输入栏都在录制层之外，防止画面自引用。
    CompositionLocalProvider(
        com.aritxonly.teakui.theme.LocalTeakControlEmphasis provides true,
        LocalTeakBackdrop provides backdrop,
        LocalProgressiveTopBarMaterialHosted provides false,
    ) {
        TeakPageMaterialFrom(backdrop) {
            Column(Modifier.fillMaxWidth().height(HeaderHeight)) {
                PortraitSheetHeader(mode, detail?.reply ?: 0L, pager.currentPage, drag) {
                    scope.launch { pager.animateScrollToPage(it, animationSpec = PageClickSpec) }
                }
            }
        }
    }
}

@Composable
private fun PortraitSheetHeader(
    mode: PortraitMode, replyCount: Long, selected: Int, drag: PortraitSheetDrag, onSelect: (Int) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Box(Modifier.fillMaxWidth().height(22.dp)
        .clickable(interactionSource = null, indication = null) { mode.detailTab = null }
        .pointerInput(mode, drag) {
            var distance = 0f
            detectVerticalDragGestures(
                onDragStart = { distance = 0f },
                onDragEnd = {
                    if (distance > 12.dp.toPx()) mode.detailTab = null
                    drag.settle()
                },
                onDragCancel = { drag.settle() },
            ) { change, dy ->
                change.consume()
                distance += dy
                val current = drag.offsetY.value
                val next = current + dy
                val target = if (next < 0f) (current + dy * 0.1f).coerceAtMost(0f) else next
                drag.snap.trySend(target)
            }
        }, contentAlignment = Alignment.Center) {
        TeakGrabberBar()
    }
    Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        VideoDetailTabs(listOf("简介", videoCommentTabLabel(replyCount)), selected,
            onSelect = onSelect)
        Spacer(Modifier.weight(1f))
        Box(Modifier.clickable { mode.detailTab = null }.padding(10.dp)) {
            VideoDescriptionChevron(colors.onBackgroundVariant) { 0f }
        }
    }
}

@Composable
private fun PortraitDescription(content: VideoScreenContent, open: (com.aritxonly.bdfun.core.model.video.VideoItem) -> Unit) {
    val colors = MiuixTheme.colorScheme
    val listState = rememberLazyGridState()
    TrackTeakPageScroll(listState)
    LazyVerticalGrid(columns = GridCells.Fixed(2), state = listState, modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = HeaderHeight + 6.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) { PortraitMetadata(content, rememberVideoMetadataAssembly().slots) }
        if (content.read.related.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("相关视频", Modifier.padding(6.dp), color = colors.onBackground, fontSize = 16.sp)
            }
            items(content.read.related) { video -> VideoGridCard(video, onClick = { open(video) }) }
        }
    }
}

@Composable
private fun BoxScope.PortraitCommentOverlay() {
    val page = LocalVideoPageState.current
    CommentThreadBackdropLayers(page.commentThreadVisible, thread = { CommentThreadOverlaySlot() }) {
        CommentEditorScrim(page.replyEditing, page.replyAuxiliary) { page.dismissReply++ }
        CommentReplyBar(Modifier.align(Alignment.BottomCenter), expandedVideoStyle = true)
    }
}
