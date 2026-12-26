package com.aritxonly.bdfun.infra.bili.message

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 网页登录（无 access_key）时消息设置映射：字段、选项选中态、开关取值与下拉页类型。 */
class ImWebSettingsTest {
    private fun data() = JSONObject("""{"show_unfollowed_msg":1,"msg_notify":1,"set_like":5,"set_comment":0,"set_at":0,
        "is_group_fold":1,"should_receive_group":0,"receive_unfollow_msg":1,"ai_intercept":0,
        "set_recv_reply":1,"set_recv_like":2,"set_new_follow":0}""")

    @Test fun fullPageMapsChoicesSwitchesAndRedirects() {
        val page = mapWebImSettings(data(), 0)
        assertEquals("消息设置", page.title)
        val byTitle = page.settings.associateBy { it.title }
        assertTrue(byTitle.containsKey("黑名单"))
        assertTrue(byTitle.containsKey("消息屏蔽词"))

        val notify = byTitle.getValue("消息提醒")
        assertEquals(listOf(1 to "接收", 3 to "不接收"), notify.choices.map { it.value to it.text })
        assertEquals(listOf(true, false), notify.choices.map { it.selected })

        val reply = byTitle.getValue("回复与@提醒")
        assertEquals(listOf(0, 1, 2), reply.choices.map { it.value })
        assertEquals(listOf(false, true, false), reply.choices.map { it.selected })

        val like = byTitle.getValue("收到喜欢提醒")
        assertEquals(listOf(false, true), like.choices.map { it.selected })

        val unfollow = byTitle.getValue("接收未关注人消息")
        assertEquals(true, unfollow.enabled)
        assertEquals("receive_unfollow_msg", JSONObject(unfollow.token).getString("param"))

        val group = byTitle.getValue("接收应援团消息")
        assertEquals(false, group.enabled)
        assertEquals(0, JSONObject(group.token).getInt("off"))
        assertEquals(1, JSONObject(group.token).getInt("on"))

        val intercept = byTitle.getValue("私信智能拦截")
        assertEquals(false, intercept.enabled)
        assertEquals(1, JSONObject(intercept.token).getInt("on"))
    }

    @Test fun feedDropdownTypesReturnOnlyTheRelevantSetting() {
        val reply = mapWebImSettings(data(), 17)
        assertEquals("", reply.title)
        assertEquals(listOf("回复与@提醒"), reply.settings.map { it.title })
        assertEquals(listOf("回复与@提醒"), mapWebImSettings(data(), 18).settings.map { it.title })
        assertEquals(listOf("收到喜欢提醒"), mapWebImSettings(data(), 19).settings.map { it.title })
    }

    @Test fun unknownTypeFallsBackToFullPage() {
        val page = mapWebImSettings(data(), 99)
        assertEquals("消息设置", page.title)
        assertTrue(page.settings.size > 5)
        assertNull(page.settings.firstOrNull { it.title == "黑名单" }?.enabled)
        assertFalse(page.settings.first { it.title == "黑名单" }.choices.isNotEmpty())
    }
}
