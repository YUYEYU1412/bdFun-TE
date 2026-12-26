package com.aritxonly.bdfun.core.model.video

/**
 * 空降助手片段类别（对齐 BilibiliSponsorBlock 的 12 个分类，文案取自其 zh_CN 语言包）。
 * [key] 对应接口返回的 `category` 字段，[defaultColor] 为默认进度条圆点颜色（ARGB）。
 */
enum class SponsorCategory(
    val key: String,
    val title: String,
    val shortTitle: String,
    val description: String,
    val defaultColor: Long,
) {
    Sponsor(
        "sponsor", "赞助/恰饭", "赞助",
        "付费推广、推荐和直接广告。不是自我推广或免费提及他们喜欢的商品、创作者/网站/产品。",
        0xFF00D400,
    ),
    SelfPromo(
        "selfpromo", "无偿/自我推广", "推广",
        "类似于「赞助广告」，但无报酬或是自我推广。包括有关商品、捐赠的部分或合作者的信息。",
        0xFFFFFF00,
    ),
    ExclusiveAccess(
        "exclusive_access", "独家访问/抢先体验", "品牌合作",
        "仅用于对整个视频进行标记。适用于展示 UP 主免费或获得补贴后使用的产品、服务或场地的视频。",
        0xFF008A5C,
    ),
    Interaction(
        "interaction", "三连/互动提醒", "三连提醒",
        "视频中间简短提醒观众来一键三连或关注。如果片段较长，或是有具体内容，则应分类为自我推广。",
        0xFFCC00FF,
    ),
    PoiHighlight(
        "poi_highlight", "精彩时刻/重点", "精彩时刻",
        "大部分人都在寻找的空降时间。类似于「封面在 12:34」的评论。",
        0xFFFF1684,
    ),
    Intro(
        "intro", "过场/开场动画", "开场动画",
        "没有实际内容的间隔片段。可以是暂停、静态帧或重复动画。不适用于包含内容的过场。",
        0xFF00FFFF,
    ),
    Outro(
        "outro", "鸣谢/结束画面", "片尾",
        "致谢画面或片尾画面。不包含内容的结尾。",
        0xFF0202ED,
    ),
    Preview(
        "preview", "回顾/概要", "预览",
        "展示此视频或同系列视频将出现的画面集锦，片段中所有内容都将在之后的正片中再次出现。",
        0xFF008FD6,
    ),
    Padding(
        "padding", "填充内容/前黑/后黑", "填充内容",
        "搬运视频片头片尾的纯粹填充内容，如黑屏或无关画面，与视频主体内容无实际意义和关联。",
        0xFF222222,
    ),
    Filler(
        "filler", "离题闲聊/玩笑", "离题",
        "仅作为填充内容或增添趣味而添加的离题片段，这些内容对理解视频的主要内容并非必需。这是一个非常激进的分类，适用于当你不想看「娱乐性」内容的时候。",
        0xFF7300FF,
    ),
    MusicOfftopic(
        "music_offtopic", "音乐:非音乐部分", "非音乐",
        "仅用于音乐视频。此分类只能用于音乐视频中未包括于其他分类的部分。",
        0xFFFF9900,
    ),
    Jumpscare(
        "jumpscare", "惊吓片段", "惊吓",
        "突发大音量、跳脸、恐怖音效及意外惊吓。",
        0xFFE53935,
    );

    companion object {
        fun fromKey(key: String): SponsorCategory? = entries.firstOrNull { it.key == key }
    }
}

/** 单个类别在「自动跳过 / 提示」之外的自定义处理方式；[code] 用于设置持久化。 */
enum class SponsorCategoryAction(val code: Int, val label: String) {
    FollowGlobal(0, "跟随全局"),
    AlwaysSkip(1, "总是跳过"),
    SkipOnce(2, "跳过一次"),
    ManualSkip(3, "手动跳过"),
    ShowOnly(4, "仅显示"),
    Disabled(5, "禁用"),
    ;

    companion object {
        fun fromCode(code: Int): SponsorCategoryAction = entries.firstOrNull { it.code == code } ?: FollowGlobal
    }
}

/** 空降助手服务器返回的个人统计（`/api/userInfo`）。 */
data class SponsorUserInfo(
    val segmentCount: Int = 0,
    val viewCount: Int = 0,
    val minutesSaved: Double = 0.0,
)
