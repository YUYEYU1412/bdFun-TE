package com.aritxonly.bdfun.infra.bili

import android.content.Context
import android.content.SharedPreferences
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap

class BiliCookieJar(
    context: Context,
    prefsName: String = "bili_session",
    private val key: String = "cookies_v1",
) : CookieJar {
    private val prefs: SharedPreferences = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    private val cookies = ConcurrentHashMap<String, Cookie>()

    init {
        loadCookies(prefs.getString(key, "").orEmpty())
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        if (!url.host.endsWith("bilibili.com")) return emptyList()
        val now = System.currentTimeMillis()
        return cookies.values.filter { cookie ->
            (cookie.expiresAt == Long.MAX_VALUE || cookie.expiresAt > now) && cookie.matches(url)
        }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        var changed = false
        cookies.forEach {
            if (it.name.isNotBlank()) {
                // B 站几乎每个响应都下发 Cookie；值没变就别再整份序列化写盘。
                val previous = this.cookies[it.name]
                if (previous == null || previous.value != it.value || previous.expiresAt != it.expiresAt) {
                    this.cookies[it.name] = it
                    changed = true
                }
            }
        }
        if (changed) persist()
    }

    fun put(name: String, value: String, domain: String = "bilibili.com") {
        if (name.isBlank()) return
        if (value.isNotBlank() && cookies[name]?.value == value) return
        cookies[name] = Cookie.Builder()
            .name(name)
            .value(value)
            .domain(domain)
            .path("/")
            .build()
        persist()
    }

    internal fun replaceWebSession(values: Map<String, String>, verifiedMid: Long) {
        val replacement = (values + ("DedeUserID" to verifiedMid.toString())).mapValues { (name, value) ->
            Cookie.Builder().name(name).value(value).domain("bilibili.com").path("/").build()
        }
        val appAccess = cookies["access_key"]?.takeIf { mid == verifiedMid }
        cookies.clear()
        cookies.putAll(replacement)
        if (appAccess != null) cookies[appAccess.name] = appAccess
        persist()
    }

    fun value(name: String): String = cookies[name]?.value.orEmpty()

    /** 拼成 Cookie 请求头；播放器直接拉流时也要带，否则部分 CDN 会 403。 */
    fun header(): String = cookies.values.joinToString("; ") { "${it.name}=${it.value}" }

    val csrf: String get() = value("bili_jct")

    val hasSession: Boolean get() = value("SESSDATA").isNotBlank()

    val mid: Long get() = value("DedeUserID").toLongOrNull() ?: 0L

    fun clear() {
        cookies.clear()
        prefs.edit().remove(key).apply()
    }

    /** 导出当前登录会话的 Cookie 序列化串（与 `cookies_v1` 同格式），用于登录信息备份。 */
    fun exportSession(): String = serialize()

    /** 用备份串整体替换当前会话（内存 + 磁盘）；空串等价于清除登录。同步落盘，导入后重启不丢。 */
    fun importSession(raw: String) {
        cookies.clear()
        loadCookies(raw)
        prefs.edit().putString(key, serialize()).commit()
    }

    /** 外部（设置导入）改写 `cookies_v1` 后重新加载内存会话，不重复写盘。 */
    fun reloadFromPrefs() {
        cookies.clear()
        loadCookies(prefs.getString(key, "").orEmpty())
    }

    private fun loadCookies(raw: String) {
        raw.lineSequence().forEach { line ->
            val parts = line.split('\t')
            if (parts.size >= 5) {
                runCatching {
                    val builder = Cookie.Builder()
                        .name(parts[0])
                        .value(parts[1])
                        .domain(parts[2].removePrefix("."))
                        .path(parts[3])
                    if (parts[4].toLongOrNull()?.let { it > 0 } == true) {
                        builder.expiresAt(parts[4].toLong())
                    }
                    val cookie = builder.build()
                    cookies[cookie.name] = cookie
                }
            }
        }
    }

    private fun persist() {
        prefs.edit().putString(key, serialize()).apply()
    }

    private fun serialize(): String = cookies.values.joinToString("\n") {
        listOf(
            it.name,
            it.value,
            it.domain,
            it.path,
            if (it.expiresAt == Long.MAX_VALUE) "0" else it.expiresAt.toString(),
        ).joinToString("\t")
    }

}
