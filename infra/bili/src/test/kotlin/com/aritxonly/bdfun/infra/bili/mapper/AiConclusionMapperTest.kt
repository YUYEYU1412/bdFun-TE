package com.aritxonly.bdfun.infra.bili.mapper

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiConclusionMapperTest {
    @Test fun mapsSummaryAndOutlineWithTimestamps() {
        // 对齐接口 model_result 形状：summary + outline[title + part_outline[timestamp, content]]。
        val model = JSONObject("""{
            "summary": "  本期视频用 3 分钟讲清松鼠为什么能爬上光滑立杆。 ",
            "outline": [
                {"title": "开场", "part_outline": [
                    {"timestamp": 0, "content": "引出问题"},
                    {"timestamp": 42, "content": "解释爪子结构"}
                ]},
                {"title": "实验", "part_outline": [{"timestamp": 96, "content": "现场实验"}]}
            ]
        }""")
        val conclusion = mapAiConclusion(model)
        assertEquals("本期视频用 3 分钟讲清松鼠为什么能爬上光滑立杆。", conclusion.summary)
        assertEquals(listOf("开场", "实验"), conclusion.outline.map { it.title })
        assertEquals(listOf(0, 42), conclusion.outline[0].points.map { it.timestampSec })
        assertEquals("解释爪子结构", conclusion.outline[0].points[1].content)
        assertEquals(96, conclusion.outline[1].points.single().timestampSec)
        assertFalse(conclusion.isEmpty)
    }

    @Test fun dropsBlankEntriesAndClampsNegativeTimestamps() {
        val model = JSONObject("""{
            "summary": "  ",
            "outline": [
                {"title": "  ", "part_outline": [{"timestamp": 5, "content": "  "}]},
                {"title": "有效", "part_outline": [{"timestamp": -3, "content": "要点"}, {"content": "缺时间戳"}]}
            ]
        }""")
        val conclusion = mapAiConclusion(model)
        assertEquals("", conclusion.summary)
        assertEquals(1, conclusion.outline.size)
        assertEquals("有效", conclusion.outline.single().title)
        assertEquals(listOf(0 to "要点", 0 to "缺时间戳"), conclusion.outline.single().points.map { it.timestampSec to it.content })
        assertTrue(mapAiConclusion(JSONObject("{}")).isEmpty)
        assertTrue(mapAiConclusion(JSONObject("""{"summary":"","outline":[]}""")).isEmpty)
    }

    @Test fun errorMessagesMatchPiliPlus() {
        assertEquals("AI 处理中，请稍后再试", aiConclusionErrorMessage(1))
        assertEquals("当前视频暂不支持 AI 总结", aiConclusionErrorMessage(2))
        assertEquals("当前视频暂不支持 AI 总结", aiConclusionErrorMessage(0))
    }
}
