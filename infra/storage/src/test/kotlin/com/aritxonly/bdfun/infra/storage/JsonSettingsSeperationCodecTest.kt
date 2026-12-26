package com.aritxonly.bdfun.infra.storage

import com.aritxonly.bdfun.core.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class JsonSettingsSeperationCodecTest {
    private fun index(): SettingsIndex = SettingsIndex((JsonSettingsIndexCodec().decode(
        File("../../app/src/main/assets/settings-index.json").readText()) as SettingsIndexImport.Success).categories)
    @Test fun bundledSeperationCoversAllPagesInFiveGroups() {
        val decoded = JsonSettingsSeperationCodec().decode(File("../../app/src/main/assets/settings-seperation.json").readText(), index())
        assertTrue(decoded.toString(), decoded is SettingsSeperationImport.Success)
        val groups = (decoded as SettingsSeperationImport.Success).index.groups
        assertEquals(5, groups.size)
        // 2026-12-26 一级菜单细化：播放器拆成播放与解码/播放界面与手势/后台播放，视频详情与弹幕拆成视频详情页/弹幕/评论区，
        // 首页、动态与搜索拆成首页与推荐/动态/搜索，并新增「数据与备份」「账号」一级入口，共 15 个分类入口。
        assertEquals(15, groups.sumOf { it.entries.size })
        assertTrue(groups.flatMap { it.entries }.any { it.route == "settings/account" && it.icon == "Lock" })
    }
    @Test fun malformedOrPartialImportsAreRejectedAtomically() {
        val codec = JsonSettingsSeperationCodec()
        listOf("broken", "[]", "[{}]", "[{\"id\":\"x\",\"title\":\"x\",\"entries\":[]}]").forEach {
            assertTrue(codec.decode(it, index()) is SettingsSeperationImport.Invalid)
        }
    }
}
