package com.aritxonly.bdfun.infra.bili

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** 本机保存的一个 B 站账号：Cookie 串与登录信息备份同格式，切换账号时整体换入 CookieJar。 */
data class SavedAccount(
    val mid: Long,
    val uname: String,
    val face: String,
    val cookies: String,
    val updatedAt: Long,
)

/** 多账号列表、当前账号与隐私模式开关的本机存储。 */
class BiliAccountStore(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("bili_accounts", Context.MODE_PRIVATE)

    fun accounts(): List<SavedAccount> = synchronized(this) { readAccounts() }

    fun save(account: SavedAccount) = synchronized(this) {
        val merged = (readAccounts().filterNot { it.mid == account.mid } + account)
            .sortedByDescending { it.updatedAt }
        writeAccounts(merged)
    }

    fun remove(mid: Long) = synchronized(this) {
        writeAccounts(readAccounts().filterNot { it.mid == mid })
        if (activeMid() == mid) prefs.edit().putLong(KEY_ACTIVE, 0L).apply()
    }

    fun activeMid(): Long = prefs.getLong(KEY_ACTIVE, 0L)

    fun setActiveMid(mid: Long) {
        prefs.edit().putLong(KEY_ACTIVE, mid).apply()
    }

    var privacyMode: Boolean
        get() = prefs.getBoolean(KEY_PRIVACY, false)
        set(value) {
            prefs.edit().putBoolean(KEY_PRIVACY, value).apply()
        }

    private fun readAccounts(): List<SavedAccount> {
        val raw = prefs.getString(KEY_ACCOUNTS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val mid = item.optLong("mid", 0L)
                val cookies = item.optString("cookies")
                if (mid <= 0L || cookies.isBlank()) null else SavedAccount(
                    mid = mid,
                    uname = item.optString("uname"),
                    face = item.optString("face"),
                    cookies = cookies,
                    updatedAt = item.optLong("updated_at", 0L),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writeAccounts(accounts: List<SavedAccount>) {
        val array = JSONArray()
        accounts.forEach { account ->
            array.put(JSONObject().apply {
                put("mid", account.mid)
                put("uname", account.uname)
                put("face", account.face)
                put("cookies", account.cookies)
                put("updated_at", account.updatedAt)
            })
        }
        prefs.edit().putString(KEY_ACCOUNTS, array.toString()).apply()
    }

    private companion object {
        const val KEY_ACCOUNTS = "accounts_v1"
        const val KEY_ACTIVE = "active_mid"
        const val KEY_PRIVACY = "privacy_mode"
    }
}
