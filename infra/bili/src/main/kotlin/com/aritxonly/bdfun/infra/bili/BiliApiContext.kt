package com.aritxonly.bdfun.infra.bili

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.Mutex
import com.aritxonly.bdfun.core.domain.*
import com.aritxonly.bdfun.core.model.video.*
import com.aritxonly.bdfun.core.model.comment.*
import com.aritxonly.bdfun.core.model.user.*
import com.aritxonly.bdfun.core.model.feed.*
import com.aritxonly.bdfun.core.model.message.*
import com.aritxonly.bdfun.core.model.library.*
import com.aritxonly.bdfun.infra.bili.mapper.*
import com.aritxonly.bdfun.infra.bili.BILI_API as API
import com.aritxonly.bdfun.infra.bili.BILI_PASSPORT as PASSPORT
import com.aritxonly.bdfun.infra.bili.BILI_UA as UA
import com.aritxonly.bdfun.infra.bili.encodeBiliParameter as encode

internal class BiliApiContext(
    context: Context,
    internal val debug: Boolean,
    internal val log: (String, String) -> Unit,
    internal val cdnResolver: (String) -> CdnService,
) {
    internal val appContext: Context = context.applicationContext
    val recentEpisodes = RecentPgcEpisodes()
    val cookieJar = BiliCookieJar(context)
    /** 隐私模式用的匿名 Cookie：只有 buvid3/buvid4/b_nut，不含任何登录凭据。 */
    val anonymousJar by lazy { BiliCookieJar(context, "bili_privacy", "cookies_v1") }
    internal val accounts = BiliAccountStore(context)
    val privacyMode: Boolean get() = accounts.privacyMode

    internal val client = HttpClients.base.newBuilder()
        .cookieJar(cookieJar)
        .build()
    internal val anonymousClient by lazy {
        HttpClients.base.newBuilder().cookieJar(anonymousJar).build()
    }

    val webSocketClient = HttpClients.base.newBuilder().cookieJar(cookieJar).build()

    internal val http = com.aritxonly.bdfun.infra.bili.BiliHttpClient(
        client = client,
        debug = debug,
        log = log,
    )
    internal val anonymousHttp by lazy {
        com.aritxonly.bdfun.infra.bili.BiliHttpClient(client = anonymousClient, debug = debug, log = log)
    }
    /**
     * 未登录评论列表专用：完全不带 Cookie 的客户端。
     * B 站对带 buvid 的匿名 `/x/v2/reply/main` 只返回 3 条评论（is_end=true），
     * 不带 Cookie + Dart UA（对齐 PiliPlus 的匿名请求）才给完整一页。
     */
    private val guestCookieJar = object : okhttp3.CookieJar {
        override fun loadForRequest(url: okhttp3.HttpUrl): List<okhttp3.Cookie> = emptyList()
        override fun saveFromResponse(url: okhttp3.HttpUrl, cookies: List<okhttp3.Cookie>) = Unit
    }
    internal val guestClient by lazy { HttpClients.base.newBuilder().cookieJar(guestCookieJar).build() }
    internal val guestHttp by lazy {
        com.aritxonly.bdfun.infra.bili.BiliHttpClient(client = guestClient, debug = debug, log = log)
    }

    internal val imHttp = BiliHttpClient(
        client = com.aritxonly.bdfun.infra.bili.message.imTransportClient(client),
        debug = debug,
        log = log,
    )

    internal val buvidMutex = Mutex()
    internal val anonymousBuvidMutex = Mutex()
    internal val wbiSigner = com.aritxonly.bdfun.infra.bili.WbiSigner(
        loadKeys = {
            val root = rawRequest("/x/web-interface/nav", emptyMap())
            root.optJSONObject("data")?.optJSONObject("wbi_img")?.let { wbi ->
                wbi.s("img_url").substringAfterLast('/').substringBefore('.') to
                    wbi.s("sub_url").substringAfterLast('/').substringBefore('.')
            }
        },
        encode = ::encode,
    )
    internal val appSigner = com.aritxonly.bdfun.infra.bili.AppRequestSigner(::encode)

    internal val requests by lazy {
        com.aritxonly.bdfun.infra.bili.BiliRequestGateway(
            http = http,
            anonymous = AnonymousRouting(
                http = anonymousHttp,
                ensure = { ensureAnonymousBuvid() },
                enabled = { privacyMode },
            ),
            beforeRequest = { ensureBuvid() },
            signQuery = wbiSigner::signQuery,
            refreshSigningKeys = { wbiSigner.forceRefresh() },
            encode = ::encode,
            debug = debug,
            apiBase = API,
            passportBase = PASSPORT,
            defaultUserAgent = UA,
        )
    }

    /** 消息会话昵称/头像后台补全：不阻塞首屏列表。 */
    internal val backgroundScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + Dispatchers.IO,
    )
    /** 历史记录补播放量/弹幕数的缓存：bvid -> (play, danmaku, isCharge)，最多 300 条。 */
    internal val videoStatCache = object : LinkedHashMap<String, Triple<Long, Long, Boolean>>(300, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, Triple<Long, Long, Boolean>>?,
        ): Boolean = size > 300
    }

    internal fun cachedVideoStat(bvid: String): Triple<Long, Long, Boolean>? =
        synchronized(videoStatCache) { videoStatCache[bvid] }

    internal fun putVideoStat(bvid: String, stat: Triple<Long, Long, Boolean>) {
        synchronized(videoStatCache) { videoStatCache[bvid] = stat }
    }

    /** 列表预取的视频画面尺寸：bvid -> dimension，最多 512 条；供进详情页前同步查询。 */
    internal val videoDimensionCache = object : LinkedHashMap<String, VideoDimension>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, VideoDimension>?,
        ): Boolean = size > 512
    }
    internal val videoDimensionPending = HashSet<String>()
    /** 紧贴上限的全局并发闸门：多个列表同时预取也不会超过 5 路请求。 */
    internal val videoDimensionLimiter = Semaphore(5)
    /** 预取失败的 bvid -> 失败时间；冷却期内不在刷新/翻页时反复重试。 */
    internal val videoDimensionFailedAt = object : LinkedHashMap<String, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, Long>?,
        ): Boolean = size > 512
    }

    internal fun cachedVideoDimension(bvid: String): VideoDimension? =
        synchronized(videoDimensionCache) { videoDimensionCache[bvid.trim()] }

    internal fun putVideoDimension(bvid: String, dimension: VideoDimension) {
        synchronized(videoDimensionCache) {
            videoDimensionCache[bvid.trim()] = dimension
            videoDimensionFailedAt.remove(bvid.trim())
        }
    }

    /** 消息卡片补封面 / UP 主用的小缓存：bvid -> (封面, UP 主 mid)。 */

    internal val messageVideoCache =
        object : LinkedHashMap<String, MessageVideoBrief>(64, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<String, MessageVideoBrief>?,
            ): Boolean = size > 64
        }

    /** buvid 获取失败后的冷却时间，避免每个请求都重新卡在一次失败请求上。 */
    @Volatile
    internal var buvidRetryAt = 0L
    @Volatile
    internal var anonymousBuvidRetryAt = 0L

    internal val webOnlyIm: Boolean get() = useWebIm(isLoggedIn, cookieJar.value("access_key"))
    val isLoggedIn: Boolean get() = cookieJar.hasSession
    val mid: Long get() = cookieJar.mid
    val csrf: String get() = cookieJar.csrf

    internal fun cdnServiceById(id: String) = cdnResolver(id)
    internal val messageUsers = MessageUserCache()
    internal val sponsorSegments = SponsorSegmentCache()
    internal val danmakuTrends = DanmakuTrendCache()

    /**
     * 分段弹幕缓存：cid + 段号 -> 该段已解析的弹幕。
     *
     * 只保留最近 12 段（约一支两小时视频的大半），和 BiliPai 的缓存策略一致；
     * 来回拖动进度条时不会重复下载同一段。
     */
    internal val danmakuSegmentCache = DanmakuSegmentCache()

    /** 切换账号 / 退出登录时清掉按账号隔离的进程内缓存，避免上一个账号的数据串到下一个账号。 */
    fun clearAccountCaches() {
        synchronized(videoStatCache) { videoStatCache.clear() }
        synchronized(videoDimensionCache) { videoDimensionCache.clear(); videoDimensionFailedAt.clear() }
        synchronized(danmakuSegmentCache) { danmakuSegmentCache.clear() }
        recentEpisodes.clear()
        messageUsers.clear()
        sponsorSegments.clear()
        danmakuTrends.clear()
    }
}

/** cid+段号 的分段弹幕 LRU。 */
internal class DanmakuSegmentCache : LinkedHashMap<Pair<Long, Int>, List<DanmakuItem>>(16, 0.75f, true) {
    override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<Pair<Long, Int>, List<DanmakuItem>>?,
    ): Boolean = size > 12

    @Synchronized
    fun get(cid: Long, index: Int): List<DanmakuItem>? = this[cid to index]

    @Synchronized
    fun put(cid: Long, index: Int, items: List<DanmakuItem>) {
        this[cid to index] = items
    }
}

internal data class MessageVideoBrief(val cover: String, val ownerMid: Long, val bvid: String = "")

internal fun useWebIm(hasSession: Boolean, accessKey: String) = hasSession && accessKey.isBlank()
