package com.aritxonly.bdfun.infra.bili

/**
 * 隐私模式（对齐 PiliPlus 的匿名/无痕账号）走匿名 Cookie 的接口：
 * 浏览、推荐、搜索、视频详情/取流、评论列表、观看心跳与直播房间信息。
 * 点赞/投币/收藏/发评论/消息/收藏夹/历史列表等账号操作仍用当前登录账号。
 */
object AnonymousRequestPaths {
    val all: Set<String> = setOf(
        // 视频详情与播放取流
        "/x/web-interface/view",
        "/x/web-interface/view/detail/tag",
        "/x/web-interface/view/conclusion/get",
        "/x/player/wbi/playurl",
        "/x/player/playurl",
        "/x/player/wbi/v2",
        "/x/player/v2",
        "/x/tv/playurl",
        "/pgc/player/web/playurl",
        "/x/player/online/total",
        // 楼中楼（主评论列表在未登录/隐私模式下走不带 Cookie 的 guest 请求，见 CommentApi.guestCommentsByOid）
        "/x/v2/reply/reply",
        // 观看进度心跳
        "/x/click-interface/web/heartbeat",
        // 首页推荐、热门、排行、相关推荐
        "/x/web-interface/wbi/index/top/feed/rcmd",
        "/x/v2/feed/index",
        "/x/v2/feed/index/story",
        "/x/web-interface/popular",
        "/x/web-interface/ranking/v2",
        "/x/web-interface/archive/related",
        "/x/feed/dislike",
        "/x/feed/dislike/cancel",
        // 搜索
        "/x/web-interface/wbi/search/all/v2",
        "/x/web-interface/wbi/search/type",
        "/x/web-interface/search/square",
        "/x/v2/search/recommend",
        // 番剧 / 影视
        "/pgc/view/web/season",
        "/pgc/season/index/result",
        "/pgc/web/rank/list",
        "/pgc/season/rank/v2/list",
        "/pgc/web/timeline",
        "/pgc/page/channel",
        // 动态详情
        "/x/polymer/web-dynamic/v1/detail",
        // 直播浏览
        "/xlive/app-interface/v2/index/feed",
        "/xlive/web-interface/v1/second/getList",
        "/xlive/web-room/v1/index/getH5InfoByRoom",
        "/xlive/web-room/v1/index/getInfoByRoom",
        "/xlive/web-room/v1/index/getDanmuInfo",
        "/xlive/web-room/v2/index/getRoomPlayInfo",
    )
}
