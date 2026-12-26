package com.aritxonly.bdfun.infra.bili.mapper

import com.aritxonly.bdfun.core.model.video.DanmakuTrend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DanmakuTrendMapperTest {
    @Test fun mapsPbpModulesPayloadFromRealResponse() {
        // 真实接口样本（BV1wKSwzDErt，step_sec=4），截取前几个采样点。
        val text = """{"modules":[{"name":"pbp","version":"3.6.2","params":{"data":{"events":{"default":[0,326,247,341,323,313,12.5]},"tagstr":"","step_sec":4,"debug":"{}"}}}]}"""
        val trend = mapDanmakuTrend(text)
        assertEquals(4, trend.stepSec)
        assertEquals(listOf(0f, 326f, 247f, 341f, 323f, 313f, 12.5f), trend.values)
        assertTrue(trend.usable)
    }

    @Test fun notEnoughDanmakuBecomesEmptyTrend() {
        val text = """{"modules":[{"name":"pbp","params":{"data":{"events":{},"step_sec":0,"debug":"{\"err_id\":3}"}}}]}"""
        assertEquals(DanmakuTrend.Empty, mapDanmakuTrend(text))
        assertFalse(mapDanmakuTrend(text).usable)
    }

    @Test fun acceptsTopLevelDataAndRejectsDegenerateSamples() {
        assertEquals(listOf(1f, 2f), mapDanmakuTrend("""{"data":{"step_sec":2,"events":{"default":[1,2]}}}""").values)
        assertEquals(DanmakuTrend.Empty, mapDanmakuTrend("""{"step_sec":2,"events":{"default":[5]}}"""))
        assertEquals(DanmakuTrend.Empty, mapDanmakuTrend("""{"step_sec":2,"events":{"default":[0,0,0]}}"""))
    }

    @Test fun clampsInvalidValuesToZero() {
        val trend = mapDanmakuTrend("""{"step_sec":1,"events":{"default":[-3,10,"bad",4.5]}}""")
        assertEquals(1, trend.stepSec)
        assertEquals(listOf(0f, 10f, 0f, 4.5f), trend.values)
    }
}
