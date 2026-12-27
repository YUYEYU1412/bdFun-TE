package com.aritxonly.bdfun.navigation

import com.aritxonly.bdfun.ui.showToast
import android.content.Context
import android.content.Intent
import com.aritxonly.bdfun.VideoActivity
import com.aritxonly.bdfun.SpaceActivity
import com.aritxonly.bdfun.FeedDetailActivity
import com.aritxonly.bdfun.core.navigation.Route
import com.aritxonly.bdfun.infra.storage.RouteJsonCodec

/** Activity 自己持有 Intent 快照，叠开页面与进程重建不共享传参槽。 */
private const val EXTRA_ROUTE = "com.aritxonly.bdfun.ROUTE"

internal fun createRouteIntent(context: Context, route: Route): Intent {
    val codec = RouteJsonCodec()
    val target = when (route) {
        is Route.MessageInbox -> com.aritxonly.bdfun.MessageInboxActivity::class.java
        is Route.MessageTools -> com.aritxonly.bdfun.MessageToolsActivity::class.java
        is Route.Video -> VideoActivity::class.java
        is Route.Space -> SpaceActivity::class.java
        is Route.Live -> com.aritxonly.bdfun.LiveRoomActivity::class.java
        is Route.Article -> com.aritxonly.bdfun.ArticleActivity::class.java
        is Route.Feed -> FeedDetailActivity::class.java
        is Route.PrivateChat -> com.aritxonly.bdfun.PrivateChatActivity::class.java
    }
    return Intent(context, target).putExtra(EXTRA_ROUTE, codec.encode(route)).apply {
        if (route is Route.Video) {
            putExtra("fromVideoPage", route.fromVideoPage)
            if (route.bvid.isNotBlank()) putExtra("bvid", route.bvid)
            putExtra("aid", route.aid)
        }
        if (route is Route.PrivateChat) {
            putExtra("talker_id", route.talkerId); putExtra("session_type", route.sessionType)
            putExtra("name", route.name); putExtra("avatar", route.avatar)
            putExtra("unread", route.unread); putExtra("max_seqno", route.maxSeqno)
        }
        if (route is Route.Live) putExtra("room_id", route.roomId)
        if (route is Route.Article) {
            putExtra("cv_id", route.cvId); putExtra("opus_id", route.opusId)
        }
    }
}

internal fun readRouteIntent(intent: Intent): Route? = intent.getStringExtra(EXTRA_ROUTE)?.let(RouteJsonCodec()::decode)

/** 非法入口保留原关闭行为，同时让用户知道原因，而不是看到页面一闪而过。 */
internal fun android.app.Activity.finishForMissingRoute(argument: String) {
    showToast("缺少$argument，无法打开页面")
    finish()
}
