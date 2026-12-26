/*
 * 显示与顺序管理页：对齐 HyperOS「应用顺序管理」的交互与排布，
 * 供首页频道、动态类型、我的页板块共用。
 *
 * 手势/提交状态机已抽到 [DisplayOrderDragState]，本文件只负责单一坐标系下的排布与绘制。
 * 震动反馈对齐 MIUIX：抓起与越过隐藏阈值用 GestureThresholdActivate，
 * 每跨一个槽位用 TextHandleMove，显示/隐藏提交用 ToggleOn / ToggleOff。
 */
package com.aritxonly.bdfun.ui

import com.aritxonly.bdfun.design.Motion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aritxonly.bdfun.design.BdFunPalette
import com.aritxonly.teakui.chrome.TeakLargeTitle
import com.aritxonly.teakui.chrome.TrackTeakPageScroll
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import kotlinx.coroutines.CoroutineScope
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class DisplayOrderItem(
    val key: String,
    val title: String,
    /** 为 false 时减号置灰且不可隐藏（如首页「推荐」、动态「全部」、我的页「常用功能」）。 */
    val canHide: Boolean,
)

private val RowHeight = 60.dp
private val MinusButtonSize = 28.dp
private val RowHorizontalPadding = 20.dp
private val MinusTextGap = 16.dp
private val AddOrange = Color(0xFFFF6A3D)

@Composable
internal fun DisplayOrderManager(
    title: String,
    items: List<DisplayOrderItem>,
    visibleOrder: List<String>,
    hiddenOrder: List<String>,
    onSetEnabled: (String, Boolean) -> Unit,
    onReorder: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val rowPx = with(density) { RowHeight.toPx() }
    // 可见列表末尾到「隐藏的项目」第一个条目的距离，用于判定进入隐藏区。
    val hiddenZoneOffsetPx = with(density) { 58.dp.toPx() }
    // 除左侧减号之外的整行右侧都可起拖，显著降低拖拽命中难度。
    val dragStartXPx = with(density) {
        (RowHorizontalPadding + MinusButtonSize + MinusTextGap - 8.dp).toPx()
    }
    val shiftSpec = remember { Motion.tween<Float>(110, easing = FastOutSlowInEasing) }
    val scope = rememberCoroutineScope()
    val settleAnim = remember { Animatable(0f) }
    val scrollState = rememberScrollState()
    TrackTeakPageScroll(scrollState)

    val itemByKey = remember(items) { items.associateBy { it.key } }
    val currentVisible = rememberUpdatedState(visibleOrder)
    val currentHidden = rememberUpdatedState(hiddenOrder)
    val currentOnSetEnabled = rememberUpdatedState(onSetEnabled)
    val currentOnReorder = rememberUpdatedState(onReorder)
    val dragState = rememberDisplayOrderDragState(
        rowPx, hiddenZoneOffsetPx, itemByKey, scope, settleAnim, haptic,
        currentVisible, currentHidden, currentOnSetEnabled, currentOnReorder,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(settingsListPadding()),
    ) {
        TeakLargeTitle(title)
        Text(
            text = "按住列表右侧并上下拖动，即可调整显示顺序",
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
            fontSize = 14.sp,
            color = scheme.onSurfaceVariantSummary,
        )

        // 手势与所有行共享本 Column 的坐标系：可见行首行顶部 y = 0。
        // pointerInput 固定 key，拖动全程不重启；verticalScroll 在外层，只有本节点不消费时才滚动。
        Column(
            modifier = Modifier.pointerInput(Unit) {
                runDisplayOrderGesture(rowPx, dragStartXPx, currentVisible, dragState)
            },
        ) {
            val interactive = !dragState.settling && dragState.session == null
            visibleOrder.forEachIndexed { index, key ->
                val item = itemByKey[key] ?: return@forEachIndexed
                val isDragged = dragState.session?.key == key
                val shiftPx by animateFloatAsState(
                    targetValue = if (dragState.session == null) {
                        0f
                    } else {
                        shiftDirection(index, dragState.session!!.originIndex, dragState.targetIndex) * rowPx
                    },
                    animationSpec = if (dragState.session == null) snap<Float>() else shiftSpec,
                    label = "displayOrderShift",
                )
                VisibleOrderRow(
                    item = item, isDragged = isDragged, shiftPx = shiftPx,
                    dragDeltaPx = dragState.dragDeltaPx, haptic = haptic,
                    onSetEnabled = onSetEnabled, interactive = interactive,
                )
            }

            if (hiddenOrder.isNotEmpty()) {
                HiddenOrderSection(
                    itemByKey = itemByKey, hiddenOrder = hiddenOrder,
                    visibleOrder = visibleOrder, onSetEnabled = onSetEnabled,
                    onReorder = onReorder, haptic = haptic, interactive = interactive,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun rememberDisplayOrderDragState(
    rowPx: Float,
    hiddenZoneOffsetPx: Float,
    itemByKey: Map<String, DisplayOrderItem>,
    scope: CoroutineScope,
    settleAnim: Animatable<Float, AnimationVector1D>,
    haptic: HapticFeedback,
    currentVisible: androidx.compose.runtime.State<List<String>>,
    currentHidden: androidx.compose.runtime.State<List<String>>,
    currentOnSetEnabled: androidx.compose.runtime.State<(String, Boolean) -> Unit>,
    currentOnReorder: androidx.compose.runtime.State<(List<String>) -> Unit>,
): DisplayOrderDragState = remember(rowPx, hiddenZoneOffsetPx, itemByKey, scope, settleAnim, haptic) {
    DisplayOrderDragState(
        rowPx = rowPx,
        hiddenZoneOffsetPx = hiddenZoneOffsetPx,
        itemByKey = itemByKey,
        scope = scope,
        settleAnim = settleAnim,
        haptic = haptic,
        currentVisible = { currentVisible.value },
        currentHidden = { currentHidden.value },
        currentOnSetEnabled = { key, enabled -> currentOnSetEnabled.value(key, enabled) },
        currentOnReorder = { order -> currentOnReorder.value(order) },
    )
}

/** 手势与所有行共享本 Column 的坐标系：可见行首行顶部 y = 0。 */
private suspend fun PointerInputScope.runDisplayOrderGesture(
    rowPx: Float,
    dragStartXPx: Float,
    currentVisible: androidx.compose.runtime.State<List<String>>,
    dragState: DisplayOrderDragState,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (dragState.settling) return@awaitEachGesture
        val index = (down.position.y / rowPx).toInt()
        // 左侧减号区留给按钮点击；可见区之外（隐藏区）不拦截滚动。
        if (index !in 0 until currentVisible.value.size || down.position.x < dragStartXPx) {
            return@awaitEachGesture
        }
        down.consume()
        dragState.beginDrag(index, down.position.y)
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            change.consume()
            if (!change.pressed) break
            dragState.updateDrag(change.position.y)
        }
        dragState.endDrag()
    }
}

@Composable
private fun VisibleOrderRow(
    item: DisplayOrderItem,
    isDragged: Boolean,
    shiftPx: Float,
    dragDeltaPx: Float,
    haptic: HapticFeedback,
    onSetEnabled: (String, Boolean) -> Unit,
    interactive: Boolean,
) {
    val scheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .padding(horizontal = RowHorizontalPadding)
            .zIndex(if (isDragged) 1f else 0f)
            .graphicsLayer {
                translationY = if (isDragged) dragDeltaPx else shiftPx
                val lift = if (isDragged) 1.02f else 1f
                scaleX = lift
                scaleY = lift
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundMinusButton(
            itemKey = item.key,
            enabled = item.canHide,
            interactive = interactive,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.ToggleOff)
                onSetEnabled(item.key, false)
            },
        )
        Spacer(Modifier.width(MinusTextGap))
        Text(
            text = item.title,
            modifier = Modifier.weight(1f),
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onBackground,
        )
        Box(
            modifier = Modifier.size(width = 40.dp, height = RowHeight),
            contentAlignment = Alignment.Center,
        ) {
            DragHandle(tint = scheme.onSurfaceVariantSummary.copy(alpha = 0.55f))
        }
    }
}

@Composable
private fun HiddenOrderSection(
    itemByKey: Map<String, DisplayOrderItem>,
    hiddenOrder: List<String>,
    visibleOrder: List<String>,
    onSetEnabled: (String, Boolean) -> Unit,
    onReorder: (List<String>) -> Unit,
    haptic: HapticFeedback,
    interactive: Boolean,
) {
    val scheme = MiuixTheme.colorScheme
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        color = scheme.dividerLine,
    )
    Text(
        text = "隐藏的项目",
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
        fontSize = 14.sp,
        color = scheme.onSurfaceVariantSummary,
    )
    hiddenOrder.forEach { key ->
        val item = itemByKey[key] ?: return@forEach
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(RowHeight)
                .padding(horizontal = RowHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundPlusButton(
                itemKey = key,
                interactive = interactive,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
                    onSetEnabled(key, true)
                    onReorder(visibleOrder + hiddenOrder.filterNot { it == key } + key)
                },
            )
            Spacer(Modifier.width(MinusTextGap))
            Text(
                text = item.title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = scheme.onBackground,
            )
        }
    }
}

@Composable
private fun RoundMinusButton(
    itemKey: String, enabled: Boolean, interactive: Boolean, onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Box(
        modifier = Modifier
            .size(MinusButtonSize)
            .clip(CircleShape)
            .background(if (enabled) BdFunPalette.AcPink else scheme.surfaceContainerHigh)
            .pointerInput(itemKey, enabled, interactive) {
                if (enabled && interactive) detectTapGestures(onTap = { onClick() })
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 13.dp, height = 2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(Color.White),
        )
    }
}

@Composable
private fun RoundPlusButton(itemKey: String, interactive: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(MinusButtonSize)
            .clip(CircleShape)
            .background(AddOrange)
            .pointerInput(itemKey, interactive) {
                if (interactive) detectTapGestures(onTap = { onClick() })
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(13.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(width = 13.dp, height = 2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(Color.White),
            )
            Box(
                Modifier
                    .size(width = 2.dp, height = 13.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(Color.White),
            )
        }
    }
}

@Composable
private fun DragHandle(tint: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(3) {
            Box(
                Modifier
                    .size(width = 18.dp, height = 2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(tint),
            )
        }
    }
}
