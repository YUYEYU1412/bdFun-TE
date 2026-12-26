/*
 * 显示与顺序管理页的拖拽状态机。
 *
 * 单一坐标系：手势与所有行共享同一个父 Column 的局部坐标，可见行首行顶部为 y = 0，
 * 行 i 的静态槽位固定为 i * rowPx，视觉位移只通过 graphicsLayer 施加，不改布局。
 * 单一状态机：拖动会话只在开始/结束变化，pointerInput 使用固定 key，
 * 拖动全程不会因重组重启手势；逐帧位移只写入 graphicsLayer 读取的状态。
 * 提交零跳变：松手归位到目标槽位后，在同一帧提交数据并清零全部视觉位移，
 * 此时「拖动行布局新槽位」与「旧槽位 + settle 位移」精确重合。
 */
package com.aritxonly.bdfun.ui

import com.aritxonly.bdfun.design.Motion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** 一次拖拽会话；仅在开始与结束时替换，拖动过程中保持不变。 */
internal data class DragSession(
    val key: String,
    val originIndex: Int,
    val downY: Float,
    val canHide: Boolean,
    var targetIndex: Int,
    var hideArmed: Boolean,
)

/**
 * 非拖动行相对其静态槽位的让位系数（单位为行高）：
 * 拖动行上移时，target..origin-1 的行整体下移一行；
 * 拖动行下移时，origin+1..target 的行整体上移一行。
 */
internal fun shiftDirection(index: Int, originIndex: Int, targetIndex: Int): Int = when {
    targetIndex <= index && index < originIndex -> 1
    originIndex < index && index <= targetIndex -> -1
    else -> 0
}

/** 与 UI 分离的单次拖拽会话状态与动画提交，行为与原内联实现逐行等价。 */
internal class DisplayOrderDragState(
    private val rowPx: Float,
    private val hiddenZoneOffsetPx: Float,
    private val itemByKey: Map<String, DisplayOrderItem>,
    private val scope: CoroutineScope,
    private val settleAnim: Animatable<Float, AnimationVector1D>,
    private val haptic: HapticFeedback,
    private val currentVisible: () -> List<String>,
    private val currentHidden: () -> List<String>,
    private val currentOnSetEnabled: (String, Boolean) -> Unit,
    private val currentOnReorder: (List<String>) -> Unit,
) {
    var session: DragSession? by mutableStateOf<DragSession?>(null)
        private set
    /** 拖动行相对按下点的位移；只在 graphicsLayer 中读取，逐帧重绘而不重组。 */
    var dragDeltaPx: Float by mutableFloatStateOf(0f)
        private set
    /** 仅跨槽位时更新，驱动其他行让位。 */
    var targetIndex: Int by mutableIntStateOf(0)
        private set
    /** 仅跨越隐藏阈值时更新，驱动震动与松手隐藏。 */
    var hideArmed: Boolean by mutableStateOf(false)
        private set
    var settling: Boolean by mutableStateOf(false)
        private set

    fun beginDrag(index: Int, downY: Float) {
        val key = currentVisible().getOrNull(index) ?: return
        val canHide = itemByKey[key]?.canHide == true
        session = DragSession(
            key = key,
            originIndex = index,
            downY = downY,
            canHide = canHide,
            targetIndex = index,
            hideArmed = false,
        )
        targetIndex = index
        dragDeltaPx = 0f
        hideArmed = false
        haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
    }

    fun updateDrag(fingerY: Float) {
        val active = session ?: return
        if (rowPx <= 0f) return
        val delta = fingerY - active.downY
        dragDeltaPx = delta
        // 以相对按下点的位移决定目标槽位，与手指按在行内哪个高度无关，
        // 且全程使用同一父容器坐标，无累计误差、无重组跳变。
        val nextTarget = (active.originIndex + (delta / rowPx).roundToInt())
            .coerceIn(0, currentVisible().lastIndex)
        if (nextTarget != active.targetIndex) {
            active.targetIndex = nextTarget
            targetIndex = nextTarget
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        val visibleBottom = currentVisible().size * rowPx
        val nextHide = active.canHide &&
            nextTarget == currentVisible().lastIndex &&
            fingerY >= visibleBottom + hiddenZoneOffsetPx
        if (nextHide != active.hideArmed) {
            active.hideArmed = nextHide
            hideArmed = nextHide
            if (nextHide) {
                haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
            }
        }
    }

    fun endDrag() {
        val active = session ?: return
        val key = active.key
        val origin = active.originIndex
        val target = active.targetIndex
        if (active.hideArmed && active.canHide) {
            // 已越过隐藏阈值：不先归位到可见列表，直接提交隐藏，避免「先回上面再跳下去」。
            haptic.performHapticFeedback(HapticFeedbackType.ToggleOff)
            commitAndClear { currentOnSetEnabled(key, false) }
            return
        }
        val settleTo = (target - origin) * rowPx
        if (abs(dragDeltaPx - settleTo) < 1f) {
            if (target != origin) {
                val reordered = currentVisible().toMutableList().apply { add(target, removeAt(origin)) }
                commitAndClear { currentOnReorder(reordered + currentHidden()) }
            } else {
                commitAndClear()
            }
            return
        }
        settling = true
        scope.launch {
            settleAnim.snapTo(dragDeltaPx)
            settleAnim.animateTo(
                targetValue = settleTo,
                animationSpec = Motion.spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 460f,
                ),
            ) { dragDeltaPx = value }
            // 视觉已精确落在新槽位；同一帧提交数据与清零位移，互相抵消，零跳变。
            commitAndClear {
                if (target != origin) {
                    val reordered = currentVisible().toMutableList().apply { add(target, removeAt(origin)) }
                    currentOnReorder(reordered + currentHidden())
                }
            }
        }
    }

    private fun commitAndClear(commitOrder: (() -> Unit)? = null) {
        commitOrder?.invoke()
        session = null
        targetIndex = 0
        hideArmed = false
        dragDeltaPx = 0f
        settling = false
    }
}
