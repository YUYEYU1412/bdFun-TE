package com.aritxonly.bdfun.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.captionBarPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.design.Motion
import com.aritxonly.teakui.TeakDialogActions
import com.aritxonly.teakui.material.LocalTeakBackdrop
import com.aritxonly.teakui.material.LocalTeakMaterialSpec
import com.aritxonly.teakui.material.TeakGlassRecipes
import com.aritxonly.teakui.material.TeakModalKind
import com.aritxonly.teakui.material.TeakSlotButton
import com.aritxonly.teakui.modal.MiuixModalSurface
import com.aritxonly.teakui.modal.rememberMiuixModalSurface
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

/**
 * 与 Miuix 原生弹窗（DialogContentLayout / DialogDefaults）一致：窗口 ≥840dp 宽且 ≥480dp 高
 * （平板/大屏）居中缩放，其余（手机竖屏/横屏）底部滑入；面板四周留 outsideMargin（12dp），
 * 底部再让出导航栏 / 字幕栏内边距，不贴死屏幕底边。
 */
private const val DialogLargeScreenMinWidthDp = 840f
private const val DialogLargeScreenMinHeightDp = 480f
private const val DialogMaxWidthDp = 360f
private const val DialogOutsideMarginDp = 12f
private const val DialogCornerRadiusDp = 40f
private const val DialogInsideMarginDp = 24f

/**
 * 热门弹幕「发一条同款弹幕」确认弹窗（页面顶层浮层）。
 *
 * 直接画在页面窗口内、不新建 Dialog 窗口：在视频 SurfaceView 上再叠一个独立窗口会让视频画面
 * 跳动/抽搐。外观跟原生 Teak 弹窗一致：玻璃面板 + 遮罩，手机竖屏/横屏贴底滑入，
 * 仅大屏窗口居中缩放。玻璃底片竖屏用页面录制层，全屏用打开时抓的一帧视频画面（拿不到退回深色底）。
 */
@Composable
fun HotDanmakuSendDialogHost(state: HotDanmakuSendState, fullscreen: Boolean) {
    val target = state.target
    // 关闭时先留着最后一条文案，把退场动画播完再移除。
    var shown by remember { mutableStateOf(target) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(target) {
        if (target != null) {
            shown = target
            progress.animateTo(1f, Motion.tween(Motion.EnterMs, easing = Motion.easeOut))
        } else if (shown != null) {
            progress.animateTo(0f, Motion.tween(Motion.QuickMs, easing = Motion.easeIn))
            shown = null
            state.releaseFrame()
        }
    }
    val message = shown ?: return
    val sending = state.sending
    val scope = rememberCoroutineScope()
    val dismiss = { state.dismiss() }
    val send = {
        val text = state.target
        if (text != null && !state.sending) {
            state.markSending(true)
            scope.launch {
                try {
                    if (state.send(text)) state.close()
                } finally {
                    state.markSending(false)
                }
            }
        }
        Unit
    }
    BackHandler(enabled = shown != null) { dismiss() }
    if (fullscreen) {
        LaunchedEffect(message, fullscreen) {
            val frame = withTimeoutOrNull(200L) { state.captureFrame() }
            state.setFrame(message, frame?.asImageBitmap())
        }
    }
    HotDanmakuSendOverlay(state, message, sending, fullscreen, progress.value, dismiss, send)
}

@Composable
private fun HotDanmakuSendOverlay(
    state: HotDanmakuSendState, message: String, sending: Boolean, fullscreen: Boolean,
    progress: Float, onDismiss: () -> Unit, onSend: () -> Unit,
) {
    val material = LocalTeakMaterialSpec.current
    val shape = remember { RoundedCornerShape(DialogCornerRadiusDp.dp) }
    val recipe = remember(material.fineTuning) { TeakGlassRecipes.dialog(material.fineTuning) }
    // 竖屏弹窗在页面下半屏，底片直接用页面录制层（与原生弹窗同源的毛玻璃）；全屏底下是视频，
    // 用打开时抓的一帧画面，模糊后就是压在画面上的玻璃。
    val pageBackdrop = LocalTeakBackdrop.current
    val frameBackdrop = rememberFrameBackdrop { state.frame }
    val backdrop = if (fullscreen) frameBackdrop else pageBackdrop
    val surface = rememberMiuixModalSurface(TeakModalKind.Dialog, shape, recipe, backdrop)
    val colors = MiuixTheme.colorScheme
    val dim = colors.windowDimming
    val alpha = progress.coerceIn(0f, 1f)
    val window = LocalWindowInfo.current.containerDpSize
    val large = window.width.value >= DialogLargeScreenMinWidthDp && window.height.value >= DialogLargeScreenMinHeightDp
    Box(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.matchParentSize()
                .then(if (fullscreen) Modifier.layerBackdrop(frameBackdrop) else Modifier)
                .background(dim.copy(alpha = dim.alpha * alpha))
                .clickable(interactionSource = null, indication = null, onClick = onDismiss),
        )
        HotDanmakuSendPanel(state, message, sending, large, alpha, surface, shape, onDismiss, onSend)
    }
}

@Composable
private fun BoxScope.HotDanmakuSendPanel(
    state: HotDanmakuSendState, message: String, sending: Boolean, large: Boolean, alpha: Float,
    surface: MiuixModalSurface, shape: Shape, onDismiss: () -> Unit, onSend: () -> Unit,
) {
    val density = LocalDensity.current
    val windowHeight = LocalWindowInfo.current.containerDpSize.height
    var panelHeight by remember { mutableIntStateOf(0) }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val captionBottom = WindowInsets.captionBar.asPaddingValues().calculateBottomPadding()
    val bottomInsetPx = with(density) { maxOf(navBottom, captionBottom).roundToPx() }
    val marginPx = with(density) { DialogOutsideMarginDp.dp.toPx() }
    val topInset = maxOf(
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
        WindowInsets.captionBar.asPaddingValues().calculateTopPadding(),
        WindowInsets.displayCutout.asPaddingValues().calculateTopPadding(),
    )
    Box(
        modifier = Modifier.fillMaxSize()
            // 与 Miuix DialogContentLayout 同序：导航栏/字幕栏内边距 → 左右 12dp 外边距 → 顶部安全区与底部 12dp。
            .navigationBarsPadding().captionBarPadding()
            .padding(horizontal = DialogOutsideMarginDp.dp)
            .padding(top = topInset, bottom = DialogOutsideMarginDp.dp),
        contentAlignment = if (large) Alignment.Center else Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .graphicsLayer {
                    if (large) {
                        this.alpha = alpha
                        scaleX = 0.92f + 0.08f * alpha
                        scaleY = 0.92f + 0.08f * alpha
                    } else {
                        // 贴底时面板整体滑出屏幕下沿（含 12dp 外边距与导航栏内边距），和原生弹窗一致。
                        translationY = (1f - alpha) * (panelHeight + bottomInsetPx + marginPx)
                    }
                }
                .widthIn(max = DialogMaxWidthDp.dp)
                .heightIn(max = windowHeight * 2f / 3f)
                .onSizeChanged { panelHeight = it.height }
                .clip(shape)
                .background(surface.backgroundColor, shape)
                .then(surface.modifier)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(DialogInsideMarginDp.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val colors = MiuixTheme.colorScheme
            HotDanmakuDialogText(message, colors.onBackground, colors.onSurfaceSecondary)
            HotDanmakuDialogActions(sending, onDismiss, onSend)
        }
    }
}

/** 玻璃底片：深色底 + 按比例居中的视频帧；在绘制阶段读帧状态，拿到帧后自动重新录制。 */
@Composable
private fun rememberFrameBackdrop(frame: () -> ImageBitmap?) = rememberLayerBackdrop {
    drawRect(Color(0xFF0C0C0E))
    val image = frame() ?: return@rememberLayerBackdrop
    val scale = minOf(size.width / image.width, size.height / image.height)
    if (scale <= 0f) return@rememberLayerBackdrop
    val w = (image.width * scale).roundToInt()
    val h = (image.height * scale).roundToInt()
    drawImage(
        image,
        dstOffset = IntOffset(
            ((size.width.roundToInt() - w) / 2).coerceAtLeast(0),
            ((size.height.roundToInt() - h) / 2).coerceAtLeast(0),
        ),
        dstSize = IntSize(w, h),
    )
}

@Composable
private fun HotDanmakuDialogText(message: String, titleColor: Color, summaryColor: Color) {
    MiuixText(
        "发一条同款弹幕",
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        color = titleColor,
        fontSize = MiuixTheme.textStyles.title4.fontSize,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
    )
    MiuixText(
        message,
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        color = summaryColor,
        fontSize = MiuixTheme.textStyles.body1.fontSize,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun HotDanmakuDialogActions(sending: Boolean, onDismiss: () -> Unit, onSend: () -> Unit) {
    TeakDialogActions(
        horizontalSpacing = 12.dp,
        dismiss = { slot ->
            TeakSlotButton(onClick = onDismiss, enabled = !sending, modifier = slot) { Text("取消") }
        },
        confirm = { slot ->
            TeakSlotButton(onClick = onSend, enabled = !sending, modifier = slot) {
                Text(if (sending) "发送中…" else "发送")
            }
        },
    )
}
