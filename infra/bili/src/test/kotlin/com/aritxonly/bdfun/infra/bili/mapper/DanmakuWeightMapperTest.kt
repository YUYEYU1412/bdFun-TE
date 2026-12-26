package com.aritxonly.bdfun.infra.bili.mapper

import com.aritxonly.bdfun.core.model.video.DANMAKU_WEIGHT_MAX
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

/** 智能云屏蔽依赖的 weight 字段映射：分段 protobuf 原样带出，XML 兜底视为最高权重。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE)
class DanmakuWeightMapperTest {
    private fun varint(value: Int): ByteArray {
        val out = ByteArrayOutputStream()
        var v = value
        while (true) {
            if (v and 0x7f.inv() == 0) {
                out.write(v)
                return out.toByteArray()
            }
            out.write((v and 0x7f) or 0x80)
            v = v ushr 7
        }
    }

    private fun concat(vararg parts: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        parts.forEach(out::write)
        return out.toByteArray()
    }

    private fun intField(number: Int, value: Int): ByteArray = concat(varint(number shl 3), varint(value))
    private fun longField(number: Int, value: Long): ByteArray = concat(varint(number shl 3), varint(value.toInt()))
    private fun stringField(number: Int, value: String): ByteArray {
        val bytes = value.toByteArray(Charsets.UTF_8)
        return concat(varint((number shl 3) or 2), varint(bytes.size), bytes)
    }

    private fun elem(id: Long, progress: Int, mode: Int, text: String, weight: Int): ByteArray = concat(
        longField(1, id), intField(2, progress), intField(3, mode), intField(4, 25),
        intField(5, 0xFFFFFF), stringField(6, "hash"), stringField(7, text), intField(9, weight),
    )

    private fun segment(vararg elems: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        elems.forEach { elem ->
            out.write((1 shl 3) or 2)
            out.write(varint(elem.size))
            out.write(elem)
        }
        return out.toByteArray()
    }

    @Test fun segmentMapperKeepsProtobufWeightForCloudFilter() {
        val bytes = segment(
            elem(1, 1000, 1, "低权重", weight = 8),
            elem(2, 2000, 1, "高权重", weight = 11),
        )
        val items = mapDanmakuSegments(listOf(bytes), ownHash = "")
        assertEquals(listOf("低权重", "高权重"), items.map { it.text })
        assertEquals(listOf(8, 11), items.map { it.weight })
    }

    @Test fun xmlFallbackUsesMaxWeightSoCloudFilterNeverHidesIt() {
        val xml = """<i><d p="1.0,1,25,16777215,1,0,abc,123">XML弹幕</d></i>"""
        val items = parseDanmakuXml(xml, ownHash = "")
        assertEquals(1, items.size)
        assertEquals(DANMAKU_WEIGHT_MAX, items.single().weight)
    }
}
