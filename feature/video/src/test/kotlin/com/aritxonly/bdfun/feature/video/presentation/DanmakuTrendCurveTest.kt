package com.aritxonly.bdfun.ui

import com.aritxonly.bdfun.core.model.video.DanmakuTrend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DanmakuTrendCurveTest {
    @Test fun mapsSamplesByTimeAndNormalizesToVisiblePeak() {
        val trend = DanmakuTrend(stepSec = 4, values = listOf(0f, 10f, 20f, 5f))
        val points = danmakuTrendPoints(trend, durationMs = 12_000L)
        // 第 4 个采样点正好落在 12s（视频末尾），不重复计入；末尾用最后一个可见值平推到 100%。
        assertEquals(listOf(0f, 4f / 12f, 8f / 12f, 1f), points.map { it.x })
        assertEquals(listOf(0f, 0.5f, 1f, 1f), points.map { it.y })
    }

    @Test fun shortCoverageExtendsLastValueToTrackEnd() {
        val trend = DanmakuTrend(stepSec = 4, values = listOf(1f, 3f, 2f, 0.5f))
        val points = danmakuTrendPoints(trend, durationMs = 16_000L)
        assertEquals(listOf(0f, 0.25f, 0.5f, 0.75f, 1f), points.map { it.x })
        assertEquals(0.5f / 3f, points.last().y, 1e-4f)
    }

    @Test fun samplesBeyondDurationAreIgnoredAndDoNotSquashCurve() {
        // 接口对个别视频会返回超过时长的尾部数据（如 95 个点 × 9s 对 213s 视频）。
        val values = MutableList(95) { 1f }
        values[2] = 50f
        values[80] = 9999f
        val points = danmakuTrendPoints(DanmakuTrend(stepSec = 9, values = values), durationMs = 213_000L)
        assertEquals(25, points.size) // 0..207s 共 24 个点，再补一个 100% 端点
        assertEquals(1f, points[2].y)
        assertEquals(0.02f, points.last().y, 1e-4f)
        assertEquals(1f, points.last().x)
        assertTrue(points.all { it.x in 0f..1f && it.y in 0f..1f })
    }

    @Test fun unusableInputsProduceNoChart() {
        assertEquals(emptyList<TrendPoint>(), danmakuTrendPoints(DanmakuTrend.Empty, 10_000L))
        assertEquals(emptyList<TrendPoint>(), danmakuTrendPoints(DanmakuTrend(4, listOf(1f, 2f)), 0L))
        assertEquals(emptyList<TrendPoint>(), danmakuTrendPoints(DanmakuTrend(4, listOf(0f, 0f)), 10_000L))
        // 只有 1 个采样点落在时长内时无法连线。
        assertEquals(emptyList<TrendPoint>(), danmakuTrendPoints(DanmakuTrend(4, listOf(5f, 6f, 7f)), 3_000L))
    }
}
