package com.aritxonly.bdfun.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.core.model.video.DanmakuTrend

/** 高能进度条曲线高度。 */
internal val DanmakuTrendChartHeight = 10.dp

/**
 * 曲线下沿压在进度条布局框顶部往下 [DanmakuTrendChartClearance] 的位置：
 * 进度条布局框高 24dp，手柄高 17.6dp 居中（顶部距框顶 3.2dp），曲线停在 2dp 处不遮手柄。
 */
internal val DanmakuTrendChartClearance = 2.dp

/** 竖屏全屏在进度条上方预留的空间：曲线高出进度条顶部的 8dp + 2dp 间隙。 */
internal val DanmakuTrendChartSpace = 10.dp

/** 当前播放器的高能进度条数据；为 null 时不画曲线。与 LocalSponsorSegments 一样由入口按视频注入。 */
internal val LocalDanmakuTrend = compositionLocalOf<DanmakuTrend?> { null }

/** 图表上的归一化采样点：x 为视频进度（0..1），y 为相对峰值的活跃度（0..1）。 */
internal data class TrendPoint(val x: Float, val y: Float)

/**
 * 把高能进度条的等间隔采样点映射到进度条宽度：
 * 第 i 个采样点位于 `i * stepSec` 秒，x 按视频时长归一化，y 按峰值归一化。
 * 采样覆盖不到视频末尾时用最后一个值平推到 100%，让曲线铺满整条轨道；
 * 数据不足、时长未知或全为 0 时返回空列表（不画图）。
 */
internal fun danmakuTrendPoints(trend: DanmakuTrend, durationMs: Long): List<TrendPoint> {
    if (!trend.usable || durationMs <= 0L) return emptyList()
    val durationSec = durationMs / 1000.0
    val visible = ArrayList<Pair<Float, Float>>(trend.values.size)
    for ((index, value) in trend.values.withIndex()) {
        val timeSec = index.toDouble() * trend.stepSec
        if (timeSec >= durationSec) break
        visible += (timeSec / durationSec).toFloat() to value
    }
    if (visible.size < 2) return emptyList()
    // 峰值只取视频时长内可见的采样点，接口偶尔多给的尾部数据不参与归一化。
    val peak = visible.maxOf { it.second }
    if (peak <= 0f) return emptyList()
    val points = visible.mapTo(ArrayList<TrendPoint>(visible.size + 1)) {
        TrendPoint(it.first, (it.second / peak).coerceIn(0f, 1f))
    }
    val last = points.last()
    if (last.x < 1f) points += TrendPoint(1f, last.y)
    return points
}

/** 只判断当前是否有曲线可画，供需要预留空间的布局（竖屏全屏）使用。 */
@Composable
internal fun rememberHasDanmakuTrendChart(durationMs: Long): Boolean {
    val trend = LocalDanmakuTrend.current ?: return false
    return remember(trend, durationMs) { danmakuTrendPoints(trend, durationMs).isNotEmpty() }
}

/**
 * 高能进度条曲线：细描边 + 向下渐隐的面积填充，画在进度条轨道上方。
 * 不拦截触摸，拖动/点击仍由 FullscreenSeekBar 处理。
 */
@Composable
internal fun DanmakuTrendChart(
    durationMs: Long,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val trend = LocalDanmakuTrend.current ?: return
    val points = remember(trend, durationMs) { danmakuTrendPoints(trend, durationMs) }
    if (points.isEmpty()) return
    val fillTop = accentColor.copy(alpha = 0.42f)
    val fillBottom = accentColor.copy(alpha = 0.04f)
    Canvas(modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas
        val line = smoothTrendPath(points, width, height)
        val area = Path().apply {
            addPath(line)
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(fillTop, fillBottom), startY = 0f, endY = height))
        drawPath(
            path = line,
            color = accentColor,
            style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** Catmull-Rom 转三次贝塞尔：曲线穿过每个采样点；控制点 y 夹在图表高度内，避免尖峰过冲穿出轨道。 */
private fun smoothTrendPath(points: List<TrendPoint>, width: Float, height: Float): Path {
    val path = Path()
    fun px(index: Int) = points[index.coerceIn(0, points.lastIndex)].x * width
    fun py(index: Int) = (1f - points[index.coerceIn(0, points.lastIndex)].y) * height
    path.moveTo(px(0), py(0))
    for (index in 0 until points.lastIndex) {
        val x0 = px(index - 1); val y0 = py(index - 1)
        val x1 = px(index); val y1 = py(index)
        val x2 = px(index + 1); val y2 = py(index + 1)
        val x3 = px(index + 2); val y3 = py(index + 2)
        val firstControl = Offset(x1 + (x2 - x0) / 6f, (y1 + (y2 - y0) / 6f).coerceIn(0f, height))
        val secondControl = Offset(x2 - (x3 - x1) / 6f, (y2 - (y3 - y1) / 6f).coerceIn(0f, height))
        path.cubicTo(firstControl.x, firstControl.y, secondControl.x, secondControl.y, x2, y2)
    }
    return path
}
