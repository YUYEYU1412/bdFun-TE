package com.aritxonly.bdfun.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CollapseScrollFilterTest {
    private val range = 100f

    @Test fun smallJitterAtExpandedIsAbsorbed() {
        val state = InlinePlayerCollapseState()
        val filter = CollapseScrollFilter()
        // 顶部微抖：上滑 2px 被死区吃掉，播放器高度不动
        assertEquals(-2f, filter.preScroll(state, -2f, range, true), 0f)
        assertEquals(0f, state.offsetPx, 0f)
        // 下拉 2px：没有任何位移可回，不消费
        assertEquals(0f, filter.postScroll(state, 2f, range, true), 0f)
        assertEquals(0f, state.offsetPx, 0f)
        // 连续微抖累计不到死区也不动
        assertEquals(-3f, filter.preScroll(state, -3f, range, true), 0f)
        assertEquals(0f, state.offsetPx, 0f)
    }

    @Test fun crossingDeadZoneStartsCollapsingByFrameDeltaOnly() {
        val state = InlinePlayerCollapseState()
        val filter = CollapseScrollFilter()
        filter.preScroll(state, -4f, range, true)
        assertEquals(0f, state.offsetPx, 0f)
        // 越过死区：只按本帧位移开始收起，不补跳累计的 4px
        assertEquals(-4f, filter.preScroll(state, -4f, range, true), 0f)
        assertEquals(-4f, state.offsetPx, 0f)
        // 之后正常跟手
        assertEquals(-10f, filter.preScroll(state, -10f, range, true), 0f)
        assertEquals(-14f, state.offsetPx, 0f)
    }

    @Test fun expandWithinSnapZoneSettlesToExpanded() {
        val state = InlinePlayerCollapseState()
        val filter = CollapseScrollFilter()
        state.updateOffset(-10f)
        // 从 -10 下拉 6px -> -4，落在吸附区内直接回到完全展开
        assertEquals(6f, filter.postScroll(state, 6f, range, true), 0f)
        assertEquals(0f, state.offsetPx, 0f)
    }

    @Test fun expandBeyondSnapZoneFollowsFinger() {
        val state = InlinePlayerCollapseState()
        val filter = CollapseScrollFilter()
        state.updateOffset(-30f)
        assertEquals(10f, filter.postScroll(state, 10f, range, true), 0f)
        assertEquals(-20f, state.offsetPx, 0f)
        assertEquals(0f, filter.postScroll(state, 10f, range, false), 0f)
        assertEquals(-20f, state.offsetPx, 0f)
    }
}
