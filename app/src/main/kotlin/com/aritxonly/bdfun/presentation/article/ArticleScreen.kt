package com.aritxonly.bdfun.presentation.article

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aritxonly.bdfun.AppGraph
import com.aritxonly.bdfun.PageBottomShade
import com.aritxonly.bdfun.core.model.article.ArticleDetail
import com.aritxonly.bdfun.feature.article.application.ArticleStateHolder
import com.aritxonly.bdfun.feature.article.application.ArticleUiState
import com.aritxonly.bdfun.ui.ActivityDiscOptions
import com.aritxonly.bdfun.ui.ActivityPageOptions
import com.aritxonly.bdfun.ui.ActivityPageSlots
import com.aritxonly.bdfun.ui.BackgroundDiscDockLift
import com.aritxonly.bdfun.ui.CommentEditorScrim
import com.aritxonly.bdfun.ui.CommentReplyBar
import com.aritxonly.bdfun.ui.CommentScreen
import com.aritxonly.bdfun.ui.CommentScreenInsets
import com.aritxonly.bdfun.ui.CommentScreenLayout
import com.aritxonly.bdfun.ui.CommentScreenRequest
import com.aritxonly.bdfun.ui.CommentThreadBackdropLayers
import com.aritxonly.bdfun.ui.CommentThreadOverlayHost
import com.aritxonly.bdfun.ui.CommentThreadOverlaySlot
import com.aritxonly.bdfun.ui.LocalCommentThreadOverlayHost
import com.aritxonly.bdfun.ui.LocalVideoPageState
import com.aritxonly.bdfun.ui.TeakActivityScaffold
import com.aritxonly.bdfun.ui.formatCount
import com.aritxonly.bdfun.ui.rememberImageRequest
import com.aritxonly.bdfun.ui.rememberStatusBarTop
import com.aritxonly.teakui.chrome.TeakChromeDefaults
import com.aritxonly.teakui.chrome.TeakLoadingIndicator
import com.aritxonly.teakui.navigation.LocalTeakMorphMenu
import com.aritxonly.teakui.navigation.TeakMorphMenuOverlay
import com.aritxonly.teakui.teakOverlayTitleBarInset
import com.aritxonly.teakui.theme.LocalTeakContentColors
import com.aritxonly.teakui.theme.TeakUiStyle
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 专栏页：正文作为评论区列表头，下面复用全站评论列表与回复栏，底部是互动操作条。 */
@Composable
internal fun ArticlePage(holder: ArticleStateHolder, onBack: () -> Unit, onOpenSpace: (Long) -> Unit) {
    val context = LocalContext.current
    val ui by holder.state.collectAsState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(holder) { holder.load() }
    val actions = remember(holder, scope, context) { ArticleActions(holder, scope, context) }
    var commentScrollRequest by remember { mutableIntStateOf(0) }
    val pageScope = rememberCoroutineScope()
    val pageState = remember { AppGraph.videoPageState(pageScope) }
    val commentThreadOverlayHost = remember { CommentThreadOverlayHost() }
    val detail = ui.detail
    CompositionLocalProvider(
        LocalVideoPageState provides pageState,
        LocalCommentThreadOverlayHost provides commentThreadOverlayHost,
    ) {
        TeakActivityScaffold(
            settings = AppGraph.settings,
            onBack = onBack,
            options = ActivityPageOptions(title = "专栏", customMorphMenuHost = true),
            disc = ActivityDiscOptions(discLift = BackgroundDiscDockLift, discEndPadding = 0.dp),
            slots = ActivityPageSlots(
                bottomShade = false,
                topOverlay = {
                    CommentThreadBackdropLayers(pageState.commentThreadVisible, thread = { CommentThreadOverlaySlot() }) {
                        PageBottomShade(background = LocalTeakContentColors.current.background)
                        CommentEditorScrim(pageState.replyEditing, pageState.replyAuxiliary) { pageState.dismissReply++ }
                        if (detail != null) {
                            CommentReplyBar(
                                modifier = Modifier.align(Alignment.BottomCenter),
                                expandedVideoStyle = true,
                                showSyncToDynamic = false,
                                collapsedAction = { ArticleActionBar(ui, actions) { commentScrollRequest++ } },
                            )
                        }
                        LocalTeakMorphMenu.current?.let { TeakMorphMenuOverlay(it) }
                    }
                },
            ),
        ) {
            Box(Modifier.fillMaxSize().background(LocalTeakContentColors.current.background)) {
                when {
                    detail == null && ui.loading -> ArticleLoadingState()
                    detail == null -> ArticleErrorState(ui.error) { scope.launch { holder.load(force = true) } }
                    else -> ArticleCommentsScreen(detail, ui, actions, onBack, commentScrollRequest, onOpenSpace)
                }
                val progress = commentThreadOverlayHost.backdropProgress
                if (progress > 0f) {
                    Box(Modifier.fillMaxSize().graphicsLayer {
                        translationY = (1f - progress.coerceIn(0f, 1f)) * size.height
                    }.background(LocalTeakContentColors.current.background))
                }
            }
        }
    }
}

@Composable
private fun ArticleCommentsScreen(
    detail: ArticleDetail, ui: ArticleUiState, actions: ArticleActions, onBack: () -> Unit,
    commentScrollRequest: Int, onOpenSpace: (Long) -> Unit,
) {
    BackHandler(onBack = onBack)
    CommentScreen(
        request = CommentScreenRequest(
            aid = 0L,
            upMid = detail.author.mid,
            title = detail.author.name,
            bvid = "",
            commentOid = detail.commentOid.ifBlank { detail.id.toString() },
            commentType = detail.commentType,
        ),
        onBack = onBack,
        commentSectionIndex = articleHeaderItemCount(detail),
        scrollToSectionRequest = commentScrollRequest,
        layout = CommentScreenLayout(
            bare = true,
            insets = CommentScreenInsets(top = 4.dp,
                refreshIndicatorTop = rememberStatusBarTop() + TeakChromeDefaults.TopBarHeight + TeakChromeDefaults.LargeTitleTopSpacer),
            trackBackProgress = true,
            flatList = true,
            compactHeaderSpacing = true,
            scrollTop = true,
            immersiveStatusBar = true,
        ),
        header = { articleHeaderItems(detail, ui, actions, onOpenSpace) },
    )
}

@Composable
private fun ArticleLoadingState() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        TeakLoadingIndicator(label = "正在加载…")
    }
}

@Composable
private fun ArticleErrorState(message: String?, onRetry: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message ?: "专栏加载失败", color = colors.onBackgroundVariant, fontSize = 13.sp)
            Text(
                text = "点击重试",
                color = colors.primary,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onRetry)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

private fun articleHeaderItemCount(detail: ArticleDetail): Int =
    2 + (if (detail.cover.isNotBlank()) 1 else 0) + detail.blocks.size + 1

@Composable
private fun articleTopSpacer(): Dp {
    val overlayInset = teakOverlayTitleBarInset()
    return when {
        overlayInset <= 0.dp -> TeakChromeDefaults.TopOverlayHeight
        TeakUiStyle.isClassic -> 56.dp
        else -> TeakChromeDefaults.TopBarHeight
    }
}

private fun LazyListScope.articleHeaderItems(
    detail: ArticleDetail, ui: ArticleUiState, actions: ArticleActions, onOpenSpace: (Long) -> Unit,
) {
    item(key = "article-top-spacer") { Spacer(Modifier.height(articleTopSpacer())) }
    item(key = "article-header") {
        Box(Modifier.padding(horizontal = 12.dp).padding(bottom = 6.dp)) { ArticleHeader(detail, onOpenSpace) }
    }
    if (detail.cover.isNotBlank()) {
        item(key = "article-cover") {
            Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) { ArticleImage(detail.cover, null) }
        }
    }
    itemsIndexed(detail.blocks, key = { index, _ -> "article-block-$index" }) { _, block ->
        Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) { ArticleBlockView(block) }
    }
    item(key = "article-footer") {
        Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) { ArticleFooter(detail) }
    }
}

@Composable
private fun ArticleHeader(detail: ArticleDetail, onOpenSpace: (Long) -> Unit) {
    val colors = MiuixTheme.colorScheme
    val author = detail.author
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = detail.title,
            color = colors.onBackground,
            fontSize = 22.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
        )
        if (author.name.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = author.mid > 0L) { onOpenSpace(author.mid) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = rememberImageRequest(author.face),
                    contentDescription = author.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(colors.surfaceContainerHigh),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = author.name,
                        color = if (author.vip) colors.primary else colors.onBackground,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val published = com.aritxonly.bdfun.core.common.formatVideoPublishTime(detail.publishTime)
                    if (published.isNotBlank()) {
                        Text(published, color = colors.onBackgroundVariant, fontSize = 11.sp)
                    }
                }
            }
        }
        val stats = detail.stats
        val meta = listOfNotNull(
            stats.view.takeIf { it > 0 }?.let { "${formatCount(it)} 阅读" },
            stats.reply.takeIf { it > 0 }?.let { "${formatCount(it)} 评论" },
            stats.like.takeIf { it > 0 }?.let { "${formatCount(it)} 点赞" },
            stats.coin.takeIf { it > 0 }?.let { "${formatCount(it)} 投币" },
            stats.favorite.takeIf { it > 0 }?.let { "${formatCount(it)} 收藏" },
        ).joinToString(" · ")
        if (meta.isNotBlank()) {
            Text(meta, color = colors.onBackgroundVariant, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ArticleFooter(detail: ArticleDetail) {
    val colors = MiuixTheme.colorScheme
    if (detail.id <= 0L) return
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "专栏 cv${detail.id}",
            color = colors.onBackgroundVariant,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun ArticleImage(url: String, aspectRatio: Float?) {
    val colors = MiuixTheme.colorScheme
    var ratio by remember(url) { mutableStateOf(aspectRatio) }
    val currentRatio = ratio
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (currentRatio != null) Modifier.aspectRatio(currentRatio.coerceIn(0.25f, 4f)) else Modifier.height(180.dp))
            .clip(shape)
            .background(colors.surfaceContainerHigh),
    ) {
        AsyncImage(
            model = rememberImageRequest(url),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
            onSuccess = { state ->
                if (aspectRatio == null && ratio == null) {
                    val drawable = state.result.drawable
                    if (drawable.intrinsicWidth > 0 && drawable.intrinsicHeight > 0) {
                        ratio = drawable.intrinsicWidth.toFloat() / drawable.intrinsicHeight
                    }
                }
            },
        )
    }
}
