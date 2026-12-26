package com.aritxonly.bdfun.infra.storage

import android.content.Context
import android.content.SharedPreferences

/** 归档应用结果：[accountCookies] 非空时由调用方写入会话并刷新登录态。 */
data class ArchiveApplyResult(
    val accountCookies: String?,
    val applied: List<String>,
    val failed: List<String>,
)

/**
 * 设置与本地数据备份的 Android 读写层：按 SharedPreferences 文件快照/覆盖，
 * 归档拼装与校验交给 [BackupArchive] / [BackupFormat]（纯 JVM，可单测）。
 */
class AndroidDataBackup(context: Context) {
    private val appContext = context.applicationContext

    private fun prefs(name: String): SharedPreferences = appContext.getSharedPreferences(name, Context.MODE_PRIVATE)

    fun readPrefs(name: String): PrefsSnapshot {
        val snapshot = PrefsSnapshot()
        val bools = LinkedHashMap<String, Boolean>()
        val ints = LinkedHashMap<String, Int>()
        val longs = LinkedHashMap<String, Long>()
        val floats = LinkedHashMap<String, Float>()
        val strings = LinkedHashMap<String, String>()
        val stringSets = LinkedHashMap<String, Set<String>>()
        prefs(name).all.forEach { (key, value) ->
            when (value) {
                is Boolean -> bools[key] = value
                is Int -> ints[key] = value
                is Long -> longs[key] = value
                is Float -> floats[key] = value
                is String -> strings[key] = value
                is Set<*> -> stringSets[key] = value.filterIsInstance<String>().toSet()
            }
        }
        return snapshot.copy(bools = bools, ints = ints, longs = longs, floats = floats, strings = strings, stringSets = stringSets)
    }

    fun writePrefs(name: String, snapshot: PrefsSnapshot) {
        val editor = prefs(name).edit().clear()
        snapshot.bools.forEach { (key, value) -> editor.putBoolean(key, value) }
        snapshot.ints.forEach { (key, value) -> editor.putInt(key, value) }
        snapshot.longs.forEach { (key, value) -> editor.putLong(key, value) }
        snapshot.floats.forEach { (key, value) -> editor.putFloat(key, value) }
        snapshot.strings.forEach { (key, value) -> editor.putString(key, value) }
        snapshot.stringSets.forEach { (key, value) -> editor.putStringSet(key, value) }
        // 同步落盘：导入后可能立刻重启进程，apply() 的异步写入有丢失风险。
        editor.commit()
    }

    /** 导出设置：settings（全部设置与搜索记录）+ mine_layout（我的页板块）。 */
    fun exportSettings(): String = BackupFormat.settingsJson(
        linkedMapOf(
            PREFS_SETTINGS to readPrefs(PREFS_SETTINGS),
            PREFS_MINE_LAYOUT to readPrefs(PREFS_MINE_LAYOUT),
        ),
    )

    /** 导入设置：只接受 settings 与 mine_layout 两个文件，整文件覆盖（先清空再写）。 */
    fun importSettings(json: String): Boolean {
        val snapshots = BackupFormat.parseSettings(json) ?: return false
        val allowed = snapshots.filterKeys { it == PREFS_SETTINGS || it == PREFS_MINE_LAYOUT }
        if (allowed.isEmpty()) return false
        allowed.forEach { (name, snapshot) -> writePrefs(name, snapshot) }
        return true
    }

    /** 组装所有数据归档；[accountJson] 为空时不含登录信息。 */
    fun exportArchive(meta: BackupMeta, accountJson: String?): ByteArray {
        val entries = LinkedHashMap<String, String>()
        entries[BackupFormat.FILE_SETTINGS] = exportSettings()
        if (!accountJson.isNullOrBlank()) entries[BackupFormat.FILE_ACCOUNT] = accountJson
        entries[BackupFormat.FILE_PLAYBACK_PROGRESS] = BackupFormat.prefsJson(readPrefs(PREFS_PLAYBACK_PROGRESS))
        entries[BackupFormat.FILE_SENT_HISTORY] = BackupFormat.prefsJson(readPrefs(PREFS_SENT_HISTORY))
        return BackupArchive.build(meta.copy(files = entries.keys.toList()), entries)
    }

    /** 应用已校验的归档：覆盖设置、观看进度与发送记录；登录信息只解析返回，由调用方刷新会话。 */
    fun applyArchive(archive: ParsedArchive): ArchiveApplyResult {
        val applied = mutableListOf<String>()
        val failed = mutableListOf<String>()
        var accountCookies: String? = null
        archive.entries.forEach { (name, text) ->
            when (name) {
                BackupFormat.FILE_META -> Unit
                BackupFormat.FILE_SETTINGS -> if (importSettings(text)) applied += name else failed += name
                BackupFormat.FILE_ACCOUNT -> {
                    val cookies = BackupFormat.parseAccount(text)
                    if (cookies != null) {
                        accountCookies = cookies
                        applied += name
                    } else {
                        failed += name
                    }
                }
                BackupFormat.FILE_PLAYBACK_PROGRESS -> if (applyPrefs(PREFS_PLAYBACK_PROGRESS, text)) applied += name else failed += name
                BackupFormat.FILE_SENT_HISTORY -> if (applyPrefs(PREFS_SENT_HISTORY, text)) applied += name else failed += name
            }
        }
        return ArchiveApplyResult(accountCookies, applied, failed)
    }

    private fun applyPrefs(name: String, text: String): Boolean {
        val snapshot = BackupFormat.parsePrefs(text) ?: return false
        writePrefs(name, snapshot)
        return true
    }

    private companion object {
        const val PREFS_SETTINGS = "settings"
        const val PREFS_MINE_LAYOUT = "mine_layout"
        const val PREFS_PLAYBACK_PROGRESS = "playback_progress"
        const val PREFS_SENT_HISTORY = "sent_history"
    }
}
