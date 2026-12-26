package com.aritxonly.bdfun.ui

import com.aritxonly.bdfun.design.teakPressable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.core.domain.CommentTreeNode
import com.aritxonly.bdfun.core.model.comment.CommentItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 每层缩进宽度；与 PiliPlus 的 indentStep 8 相比略放宽，方便手指点线折叠。 */
private val TreeIndentStep = 10.dp
private val TreeLineWidth = 2.5.dp
private val TreeLinePadV = 8.dp

/** 超过 3 层的祖先不再画竖线，改在行中线画淡色圆点（每 3 层一个），和 PiliPlus 一致。 */
private val TreeAncestorDotRadius = 3.dp
private const val TreeAncestorDotStep = 3

/** 超过这个深度不再继续缩进，改用同样的最深层线条，避免正文被挤没。 */
private const val TreeMaxIndentDepth = 5

private val TreeColorsLight = listOf(
    Color(0xFFE57373), Color(0xFFFFB74D), Color(0xFFFDD835), Color(0xFF81C784),
    Color(0xFF4DD0E1), Color(0xFF64B5F6), Color(0xFFBA68C8),
)

private val TreeColorsDark = listOf(
    Color(0xFFC62828), Color(0xFFE65100), Color(0xFFF9A825), Color(0xFF2E7D32),
    Color(0xFF00838F), Color(0xFF1565C0), Color(0xFF6A1B9A),
)

@Composable
private fun treeLineColors(): List<Color> {
    val dark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) TreeColorsDark else TreeColorsLight
}

/**
 * 层级缩进：只画当前节点自己这一层的彩色竖线（颜色按层轮换），祖先层不画竖线；
 * 超过 3 层的祖先用行中线的淡色圆点表示（每 3 层一个），与 PiliPlus 的 ReplyThreadedIndentBox 一致。
 * 点缩进区（或自己那根线）折叠/展开当前节点的子树。
 */
@Composable
internal fun CommentThreadIndentBox(
    depth: Int,
    onToggleCollapse: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val effective = depth.coerceIn(0, TreeMaxIndentDepth)
    val colors = treeLineColors()
    val indentWidth = TreeIndentStep * (effective + 1)
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Canvas(
            modifier = Modifier
                .width(indentWidth)
                .fillMaxHeight()
                .then(
                    if (onToggleCollapse != null) {
                        Modifier.pointerInput(effective, onToggleCollapse) {
                            detectTapGestures { onToggleCollapse() }
                        }
                    } else Modifier,
                ),
        ) {
            val step = TreeIndentStep.toPx()
            val lineWidth = TreeLineWidth.toPx()
            val padV = TreeLinePadV.toPx()
            // 自己这一层：上下留白、圆头彩线，位置在缩进区最右侧；祖先层不再并排画线。
            val x = step * (effective + 1) - lineWidth / 2f
            drawLine(
                color = colors[effective % colors.size],
                start = Offset(x, padV),
                end = Offset(x, (size.height - padV).coerceAtLeast(padV)),
                strokeWidth = lineWidth,
                cap = StrokeCap.Round,
            )
            if (effective > TreeAncestorDotStep) {
                val dotRadius = TreeAncestorDotRadius.toPx()
                val centerY = size.height / 2f
                var level = TreeAncestorDotStep
                while (level < effective) {
                    val dotX = step * (level + 1) - lineWidth / 2f
                    drawCircle(
                        color = colors[level % colors.size].copy(alpha = 0.55f),
                        radius = dotRadius,
                        center = Offset(dotX, centerY),
                    )
                    level += TreeAncestorDotStep
                }
            }
        }
        Box(Modifier.weight(1f)) { content() }
    }
}

/**
 * 层级树里的一行：缩进线 + 回复正文（或「该评论已删除」占位）+ 折叠/展开按钮。
 */
@Composable
internal fun CommentThreadTreeRow(
    node: CommentTreeNode,
    threadRoot: CommentItem,
    runtime: CommentPageRuntime,
    callbacks: ThreadSheetCallbacks,
    transient: CommentThreadPresentationStateHolder,
    collapsed: Boolean,
    hiddenCount: Int,
) {
    val toggle: (() -> Unit)? = if (node.hasChildren) {
        { transient.toggleCollapsed(node.rpid) }
    } else null
    CommentThreadIndentBox(depth = node.depth, onToggleCollapse = toggle) {
        Column(Modifier.fillMaxWidth()) {
            if (node.placeholder) {
                DeletedCommentPlaceholder()
            } else {
                CommentThreadReplyContent(
                    reply = node.item, threadRoot = threadRoot, runtime = runtime,
                    callbacks = callbacks, modifier = Modifier.fillMaxWidth(),
                )
            }
            if (node.hasChildren && toggle != null) {
                CommentThreadCollapseControl(collapsed, hiddenCount, toggle)
            }
        }
    }
}

@Composable
private fun DeletedCommentPlaceholder() {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = "该评论已删除",
            color = colors.onBackgroundVariant,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun CommentThreadCollapseControl(collapsed: Boolean, hiddenCount: Int, onToggle: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Text(
        text = if (collapsed) "展开 $hiddenCount 条回复" else "折叠回复",
        color = if (collapsed) colors.primary else colors.onBackgroundVariant,
        fontSize = 12.sp,
        modifier = Modifier
            .teakPressable(onClick = onToggle)
            .padding(horizontal = 12.dp)
            .padding(bottom = 8.dp, top = 2.dp),
    )
}
