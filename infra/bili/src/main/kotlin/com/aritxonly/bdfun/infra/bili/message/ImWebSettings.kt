package com.aritxonly.bdfun.infra.bili.message

import com.aritxonly.bdfun.core.model.message.*
import com.aritxonly.bdfun.infra.bili.BILI_VC
import com.aritxonly.bdfun.infra.bili.BiliApiContext
import com.aritxonly.bdfun.infra.bili.dataRequest
import org.json.JSONObject

/**
 * 网页登录（只有 SESSDATA / bili_jct、没有 App access_key）时「消息设置 / 屏蔽词」的兜底实现。
 *
 * 走网页版消息中心同款 Cookie 接口（api.vc.bilibili.com/link_setting），把结果映射成和 App
 * gRPC `GetImSettings` 相同的 [ImSettingsPage]，页面无需区分登录方式。
 * 每个设置项的 `token` 记着对应的网页参数名和开关取值：`{"param":"msg_notify","on":1,"off":3}`。
 */
internal fun mapWebImSettings(data: JSONObject, type: Int): ImSettingsPage {
    val reply = webChoiceSetting(2, "set_recv_reply", "回复与@提醒", "回复我的和 @我的消息提醒",
        data.optInt("set_recv_reply"), listOf(0 to "所有人", 1 to "关注的人", 2 to "不接受任何消息提醒"))
    val like = webChoiceSetting(3, "set_recv_like", "收到喜欢提醒", "收到的赞提醒",
        data.optInt("set_recv_like"), listOf(0 to "接收", 2 to "不接收"))
    return when (type) {
        // 回复与@ / 关注的人 列表页右上角的下拉
        17, 18 -> ImSettingsPage("", listOf(reply))
        // 收到喜欢 列表页右上角的下拉
        19 -> ImSettingsPage("", listOf(like))
        else -> ImSettingsPage("消息设置", listOf(
            webChoiceSetting(1, "msg_notify", "消息提醒", "接收新消息的推送提醒",
                data.optInt("msg_notify"), listOf(1 to "接收", 3 to "不接收")),
            reply,
            like,
            webChoiceSetting(4, "set_new_follow", "新增粉丝提醒", "有人关注我时提醒",
                data.optInt("set_new_follow"), listOf(0 to "接收", 2 to "不接收")),
            webSwitchSetting(5, "receive_unfollow_msg", "接收未关注人消息", "不接收未关注人的私信",
                data.optInt("receive_unfollow_msg"), on = 1, off = 0),
            webSwitchSetting(6, "show_unfollowed_msg", "收起未关注人消息", "在消息列表里折叠未关注人会话",
                data.optInt("show_unfollowed_msg"), on = 1, off = 0),
            webSwitchSetting(7, "should_receive_group", "接收应援团消息", "接收应援团（粉丝团）消息",
                data.optInt("should_receive_group"), on = 1, off = 0),
            webSwitchSetting(8, "is_group_fold", "收起应援团消息", "在消息列表里折叠应援团会话",
                data.optInt("is_group_fold"), on = 1, off = 0),
            webSwitchSetting(9, "ai_intercept", "私信智能拦截", "自动拦截疑似骚扰私信",
                data.optInt("ai_intercept"), on = 1, off = 0),
            ImSetting(key = 10, title = "黑名单", subtitle = "拉黑后不再收到对方消息"),
            ImSetting(key = 11, title = "消息屏蔽词", subtitle = "包含屏蔽词的私信不会收到"),
        ))
    }
}

private fun webSwitchSetting(
    key: Int, param: String, title: String, subtitle: String, value: Int, on: Int, off: Int,
): ImSetting = ImSetting(
    key = key, title = title, subtitle = subtitle, enabled = value == on,
    token = JSONObject().put("param", param).put("on", on).put("off", off).toString(),
)

private fun webChoiceSetting(
    key: Int, param: String, title: String, subtitle: String, value: Int, options: List<Pair<Int, String>>,
): ImSetting = ImSetting(
    key = key, title = title, subtitle = subtitle,
    choices = options.map { (optionValue, label) -> ImSettingChoice(optionValue, label, optionValue == value) },
    token = JSONObject().put("param", param).toString(),
)

internal suspend fun BiliApiContext.webImSettings(type: Int): ImSettingsPage {
    val data = dataRequest(
        "/link_setting/v1/link_setting/get",
        mapOf("msg_notify" to "1", "show_unfollowed_msg" to "1", "build" to "0", "mobi_app" to "web"),
        base = BILI_VC,
    )
    return mapWebImSettings(data, type)
}

internal suspend fun BiliApiContext.setWebImSetting(setting: ImSetting, enabled: Boolean?, choice: Int?) {
    val token = runCatching { JSONObject(setting.token) }.getOrNull()
        ?: error("该设置项暂不支持网页登录修改")
    val param = token.optString("param")
    require(param.isNotBlank()) { "该设置项暂不支持网页登录修改" }
    val value = when {
        choice != null -> choice
        enabled != null -> if (enabled) token.optInt("on") else token.optInt("off")
        else -> return
    }
    val csrfToken = csrf
    dataRequest(
        "/link_setting/v1/link_setting/set",
        mapOf("csrf" to csrfToken, "csrf_token" to csrfToken, "build" to "0", "mobi_app" to "web", param to value.toString()),
        base = BILI_VC,
        method = "POST",
    )
}

internal suspend fun BiliApiContext.webBlockWords(): MessageKeywordList {
    val data = dataRequest("/x/im/link_setting/get_block_words", mapOf("build" to "0", "mobi_app" to "web"), base = BILI_VC)
    return MessageKeywordList(
        keywords = data.optJSONArray("words").imObjects().map { it.optString("content") },
        listLimit = data.optInt("max_words_size"),
        charLimit = data.optInt("max_word_length"),
        limitText = "",
    )
}

internal suspend fun BiliApiContext.webAddBlockWord(keyword: String) {
    val csrfToken = csrf
    dataRequest(
        "/x/im/link_setting/add_block_word",
        mapOf("content" to keyword, "build" to "0", "mobi_app" to "web", "csrf" to csrfToken, "csrf_token" to csrfToken),
        base = BILI_VC,
        method = "POST",
    )
}

internal suspend fun BiliApiContext.webDeleteBlockWord(keyword: String) {
    val csrfToken = csrf
    dataRequest(
        "/x/im/link_setting/del_block_word",
        mapOf("content" to keyword, "build" to "0", "mobi_app" to "web", "csrf" to csrfToken, "csrf_token" to csrfToken),
        base = BILI_VC,
        method = "POST",
    )
}
