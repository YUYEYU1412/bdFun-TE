package com.aritxonly.bdfun.infra.storage

import com.aritxonly.bdfun.core.domain.*
import com.aritxonly.bdfun.core.model.settings.*
import org.junit.Assert.*
import org.junit.Test

class JsonSettingsIndexCodecTest {
    private val codec = JsonSettingsIndexCodec()
    private fun json(setting: String) = """[{"name":"播放","route":"settings/playback","groups":[{"title":"声音","settings":[$setting]}]}]"""
    private val flag = """{"pref_name":"background_play","type":"boolean","title":"后台播放","subtitle":"允许离开视频后播放","default":true}"""

    @Test fun preservesStoredKeyAndDefault() {
        val result = codec.decode(json(flag)) as SettingsIndexImport.Success
        val entry = result.categories.single().groups.single().settings.single()
        assertEquals("background_play", entry.prefName)
        assertEquals(SettingValue.Flag(true), entry.default)
    }

    @Test fun rejectsInvalidIndexAtomically() {
        listOf(json("$flag,$flag"), json(flag.replace("true", "1")),
            json(flag.replace("boolean", "unknown")), json(flag.replace("true", "null")),
            "[]", "not JSON", json(flag.replace("后台播放", ""))).forEach {
            assertTrue(it, codec.decode(it) is SettingsIndexImport.Invalid)
        }
    }

    @Test fun selectRequiresActualValueNotPosition() {
        val raw = """{"pref_name":"quality","type":"select","title":"清晰度","default":64,"options":[{"title":"720P","value":64},{"title":"1080P","value":80}]}"""
        val result = codec.decode(json(raw)) as SettingsIndexImport.Success
        val index = SettingsIndex(result.categories)
        val setting = index.settings.getValue("quality")
        assertTrue(index.accepts(setting, SettingValue.Number(80)))
        assertFalse(index.accepts(setting, SettingValue.Number(1)))
        assertTrue(codec.decode(json(raw.replace("\"default\":64", "\"default\":32"))) is SettingsIndexImport.Invalid)
    }

    @Test fun searchesAllWordsAndScopesByCategory() {
        val index = SettingsIndex((codec.decode(json(flag)) as SettingsIndexImport.Success).categories)
        assertEquals(1, index.search("  声音  后台 ").size)
        assertEquals(1, index.search("BACKGROUND_PLAY").size)
        assertEquals(0, index.search("后台", "settings/appearance").size)
        assertEquals(0, index.search(" ").size)
        assertEquals(0, index.search("不存在").size)
    }

    @Test fun keepsComponentAndVisibilityMetadata() {
        val raw = """{"pref_name":"font_scale","type":"font_scale","title":"全局字号","default":1.0}"""
        val result = codec.decode(json(raw)) as SettingsIndexImport.Success
        assertEquals("font_scale", result.categories.single().groups.single().settings.single().type)
        val action = """{"pref_name":"logs","type":"action","storage":"none","visible_when":"debug","title":"日志抓取","default":""}"""
        val entry = (codec.decode(json(action)) as SettingsIndexImport.Success).categories.single().groups.single().settings.single()
        assertEquals("none", entry.storage)
        assertEquals("debug", entry.visibleWhen)
    }

    @Test fun numericFormattingDoesNotChangeComponentValueTypes() {
        val raw = """{"pref_name":"speed","type":"dropdown","value_type":"decimal","title":"倍速","default":1,"options":[{"title":"1×","value":1},{"title":"1.5×","value":1.5}]}"""
        val result = codec.decode(json(raw)) as SettingsIndexImport.Success
        val setting = result.categories.single().groups.single().settings.single()
        assertEquals(SettingValue.Decimal(1f), setting.default)
        assertEquals(SettingValue.Decimal(1.5f), setting.options[1].value)
        val file = java.io.File("../../app/src/main/assets/settings-index.json")
        val original = codec.decode(file.readText()) as SettingsIndexImport.Success
        val serialized = codec.decode(org.json.JSONArray(file.readText()).toString()) as SettingsIndexImport.Success
        assertEquals(original.categories, serialized.categories)
    }

    @Test fun logoutCanOnlyBeImportedAsARootFooterAction() {
        val raw = """{"pref_name":"logout","type":"action","storage":"none","visible_when":"logged_in","title":"退出登录","default":""}"""
        assertTrue(codec.decode(json(raw)) is SettingsIndexImport.Invalid)
        val footer = json(raw).replace("\"route\":\"settings/playback\"", "\"route\":\"settings/account\",\"layout\":\"root_footer\"")
        assertTrue(codec.decode(footer) is SettingsIndexImport.Success)
    }

    @Test fun bundledIndexIsValid() {
        val file = java.io.File("../../app/src/main/assets/settings-index.json")
        val result = codec.decode(file.readText())
        assertTrue(result.toString(), result is SettingsIndexImport.Success)
        val index = SettingsIndex((result as SettingsIndexImport.Success).categories)
        // 索引项总数：在早期67项上增加自适应缓冲、独立后台播放入口、预测性返回等；空降助手仍占一项（改为三档下拉）。
        // 2026-11-22：同日新增的设置项 + 贡献者 maochenyu-me，总数更新为 74。
        // 2026-11-22：贡献者 Moretti815 与 maochenyu-me 是同一人，删掉重复条目后为 73。
        // 2026-11-26：此后索引又加了 6 项但断言没有跟着更新（实际为 79），本次新增
        // 「评论标签显示评论数」后为 80；顺手把断言修正到与实际一致，让这个校验不再空转。
        // 2026-11-29：首页大卡自动播放 + 自动播放清晰度两项，总数 82。
        // 同日随后移除「信息流帧率」一项，总数 81。
        // 2026-11-30：默认清晰度一项拆成无线/移动两项（+1），总数 82。
        // bdFun TE 定制后的索引共 81 项：移除设计风格/高级材质/色彩风格/界面风格等，
        // 新增「高能进度条」「AI 总结」「智能云屏蔽」，空降助手由下拉改为进入独立设置页的 action 入口。
        // 2026-12-26：新增「超分辨率」，总数 82。
        // 2026-12-26：新增「数据与备份」独立页入口 backup_entry（action），总数 83。
        // 2026-12-26：新增「评论区模式」comment_tree_mode（原本 / 分层级），总数 84。
        // 2026-12-26：响度均衡由开关改为三档下拉 loudness_eq_mode，并新增「人声增强」voice_enhance（85）；
        // 玻璃效果与「减弱动态效果」分开，新增独立开关 glass_enabled（86）。
        // 2026-12-26：新增「发送同款弹幕」开关 hot_danmaku_send_same（87）。
        // 2026-12-27：新增「分享按钮」share_button_mode（分享 / 稍后再看），总数 88。
        // 2026-12-27：新增「点击竖屏视频自动进入竖屏模式」auto_portrait_video，总数 89。
        assertEquals(89, index.settings.size)
        assertEquals("glass_enabled", index.categories.first { it.route == "settings/appearance" }
            .groups.flatMap { it.settings }.first { it.title == "关闭玻璃效果" }.prefName)
        assertFalse(index.settings.containsKey("show_comment_count"))
        assertFalse(index.settings.containsKey("design_style"))
        assertEquals("none", index.settings.getValue("sponsor_block_entry").storage)
        assertEquals("switch", index.settings.getValue("ai_summary_enabled").type)
        assertEquals(SettingValue.Flag(true), index.settings.getValue("danmaku_trend_enabled").default)
        assertEquals("dropdown", index.settings.getValue("danmaku_cloud_level").type)
        assertEquals(SettingValue.Number(0), index.settings.getValue("danmaku_cloud_level").default)
        assertEquals("dropdown", index.settings.getValue("super_resolution_mode").type)
        assertEquals(SettingValue.Number(0), index.settings.getValue("super_resolution_mode").default)
        assertEquals("none", index.settings.getValue("backup_entry").storage)
        assertEquals("backup", index.categories.first { it.route == "settings/backup" }.layout)
        assertEquals("dropdown", index.settings.getValue("comment_tree_mode").type)
        assertEquals(SettingValue.Number(0), index.settings.getValue("comment_tree_mode").default)
        assertEquals("dropdown", index.settings.getValue("loudness_eq_mode").type)
        assertEquals(SettingValue.Number(0), index.settings.getValue("loudness_eq_mode").default)
        assertEquals("switch", index.settings.getValue("voice_enhance").type)
        assertEquals(SettingValue.Flag(false), index.settings.getValue("voice_enhance").default)
        assertFalse(index.settings.containsKey("loudness_eq"))
        val reasonDisplay = index.settings.getValue("show_recommendation_tags")
        assertEquals("switch", reasonDisplay.type)
        assertEquals("视频推荐理由显示", reasonDisplay.title)
        assertEquals("switch", index.settings.getValue("adaptive_buffering").type)
        assertEquals(SettingValue.Flag(true), index.settings.getValue("adaptive_buffering").default)
    }
}
