package com.aritxonly.bdfun.infra.bili

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** 多账号列表与隐私模式开关的本机存储：按 mid 合并、删除时清理当前账号、开关持久化。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE)
class BiliAccountStoreTest {
    private fun store(): BiliAccountStore =
        BiliAccountStore(RuntimeEnvironment.getApplication())

    private fun account(mid: Long, uname: String = "用户$mid", cookies: String = "SESSDATA\tv$mid\tbilibili.com\t/\t0", at: Long = mid) =
        SavedAccount(mid = mid, uname = uname, face = "https://example.com/$mid.jpg", cookies = cookies, updatedAt = at)

    @Test fun savedAccountsMergeByMidAndKeepNewestFirst() {
        val store = store()
        store.save(account(1))
        store.save(account(2))
        store.save(account(1, uname = "改名", cookies = "SESSDATA\tnew\tbilibili.com\t/\t0", at = 99))
        val list = store.accounts()
        assertEquals(listOf(1L, 2L), list.map { it.mid })
        assertEquals("改名", list.first().uname)
        assertEquals("SESSDATA\tnew\tbilibili.com\t/\t0", list.first().cookies)
    }

    @Test fun removingActiveAccountResetsActiveMidButKeepsOthers() {
        val store = store()
        store.save(account(1))
        store.save(account(2))
        store.setActiveMid(2)
        store.remove(2)
        assertEquals(0L, store.activeMid())
        assertEquals(listOf(1L), store.accounts().map { it.mid })
        store.setActiveMid(1)
        store.remove(1)
        assertEquals(0L, store.activeMid())
        assertTrue(store.accounts().isEmpty())
    }

    @Test fun privacyModeDefaultsOffAndPersists() {
        val store = store()
        assertFalse(store.privacyMode)
        store.privacyMode = true
        assertTrue(store().privacyMode)
        store.privacyMode = false
        assertFalse(store().privacyMode)
    }

    @Test fun anonymousCookieJarIsIsolatedFromMainSession() {
        val context: Context = RuntimeEnvironment.getApplication()
        val main = BiliCookieJar(context)
        val anon = BiliCookieJar(context, "bili_privacy", "cookies_v1")
        main.importSession("SESSDATA\tsession\tbilibili.com\t/\t0")
        anon.importSession("buvid3\tanon-b3\tbilibili.com\t/\t0")
        assertTrue(main.hasSession)
        assertFalse(anon.hasSession)
        assertEquals("anon-b3", anon.value("buvid3"))
        assertEquals("", main.value("buvid3"))
        main.clear()
        assertEquals("anon-b3", BiliCookieJar(context, "bili_privacy", "cookies_v1").value("buvid3"))
    }

    @Test fun privacyRoutesCoverBrowsingButNotAccountWrites() {
        listOf(
            "/x/web-interface/view", "/x/v2/reply/reply", "/x/click-interface/web/heartbeat",
            "/x/web-interface/wbi/index/top/feed/rcmd", "/x/web-interface/popular", "/x/web-interface/wbi/search/type",
            "/x/player/wbi/playurl", "/pgc/player/web/playurl", "/pgc/view/web/season",
        ).forEach { assertTrue(it, it in AnonymousRequestPaths.all) }
        listOf(
            "/x/web-interface/archive/like", "/x/web-interface/coin/add", "/x/v2/reply/add", "/x/v2/reply/action",
            "/x/v2/history/toview/add", "/x/relation/modify", "/x/web-interface/nav", "/x/msgfeed/unread",
            // 主评论列表改由 guest 请求（不带 Cookie）处理，不再走匿名路由表。
            "/x/v2/reply/main", "/x/v2/reply",
        ).forEach { assertFalse(it, it in AnonymousRequestPaths.all) }
    }
}
