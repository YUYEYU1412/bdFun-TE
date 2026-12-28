package com.aritxonly.bdfun.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import com.aritxonly.bdfun.core.domain.sponsorCategoryColor
import com.aritxonly.bdfun.core.model.video.SponsorCategory
import com.aritxonly.bdfun.core.model.video.SponsorSegment
import kotlin.math.roundToInt

internal val LocalSponsorSegments = compositionLocalOf<List<SponsorSegment>> { emptyList() }

/** 空降助手类别颜色（由设置页自定义，未自定义时用类别默认色）。 */
internal val LocalSponsorCategoryColors = compositionLocalOf<Map<SponsorCategory, Long>> { emptyMap() }

/** 仅裁剪轨道，播放、缓冲和未播放部分沿用原配色，拖动手柄不受影响；片段内的圆点按类别着色。 */
@Composable
internal fun Modifier.sponsorDots(segments: List<SponsorSegment>, duration: () -> Long): Modifier {
    if (segments.isEmpty()) return this
    val colors = LocalSponsorCategoryColors.current
    return then(remember(segments, duration, colors) { sponsorTrackMask(segments, duration, colors) })
}

internal class SponsorDotLayout(span: Float, height: Float) {
    val count = (span / (height * 1.9f)).roundToInt().coerceAtLeast(1)
    private val diameter = minOf(height, span * 0.8f / count)
    private val gap = (span - diameter * count) / (count + 1)
    val radius = diameter / 2f
    fun center(index: Int) = gap + radius + index * (diameter + gap)
}

private fun sponsorTrackMask(
    segments: List<SponsorSegment>, duration: () -> Long, colors: Map<SponsorCategory, Long>,
): Modifier =
    Modifier.drawWithCache {
        val total = duration()
        if (total <= 0 || size.isEmpty()) return@drawWithCache onDrawWithContent { drawContent() }

        // 缓存整条轨道的轮廓与着色圆点。进度更新只复用路径，不重新计算各点位置。
        val track = Path()
        fun addTrack(left: Float, right: Float) {
            val radius = minOf(size.height, right - left) / 2f
            track.addRoundRect(RoundRect(Rect(left, 0f, right, size.height), CornerRadius(radius)))
        }
        val coloredDots = LinkedHashMap<Long, Path>()
        var cursor = 0f
        val ordered = segments.sortedBy { it.startMs }
        var next = 0
        while (next < ordered.size) {
            val segment = ordered[next++]
            var endMs = segment.endMs
            // 相邻或重叠的区间共用同一排点，交界处不留双倍空隙。
            val run = mutableListOf(segment)
            while (next < ordered.size && ordered[next].startMs <= endMs) {
                endMs = maxOf(endMs, ordered[next++].endMs)
                run += ordered[next - 1]
            }
            val start = (segment.startMs.toFloat() / total * size.width).coerceIn(cursor, size.width)
            val end = (endMs.toFloat() / total * size.width).coerceIn(0f, size.width)
            if (end <= start) continue
            if (start > cursor) addTrack(cursor, start)
            val dots = SponsorDotLayout(end - start, size.height)
            repeat(dots.count) { index ->
                val centerX = start + dots.center(index)
                val oval = Rect(Offset(centerX, size.height / 2f), dots.radius)
                track.addOval(oval)
                val timeMs = centerX / size.width * total
                val owner = run.lastOrNull { timeMs >= it.startMs } ?: run.first()
                val argb = sponsorCategoryColor(SponsorCategory.fromKey(owner.category), colors)
                coloredDots.getOrPut(argb) { Path() }.addOval(oval)
            }
            cursor = end
        }
        if (cursor < size.width) addTrack(cursor, size.width)
        onDrawWithContent {
            clipPath(track) { this@onDrawWithContent.drawContent() }
            // 圆点按片段类别着色，让设置页的自定义颜色在进度条上可见。
            coloredDots.forEach { (argb, path) -> drawPath(path, Color(argb)) }
        }
    }
