package com.aritxonly.bdfun.infra.storage

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** 备份文件类型标识与格式版本（对齐 PiliPlus ConfigArchive 的 meta 校验思路）。 */
object BackupFormat {
    const val TYPE_ACCOUNT = "bdfun_te_account"
    const val TYPE_SETTINGS = "bdfun_te_settings"
    const val TYPE_PREFS = "bdfun_te_prefs"
    const val TYPE_ARCHIVE = "bdfun_te_data_archive"
    const val FORMAT_VERSION = 1

    /** 归档解压后总大小上限，防止异常压缩包占满内存。 */
    const val MAX_ARCHIVE_BYTES = 16 * 1024 * 1024

    const val FILE_META = "meta.json"
    const val FILE_SETTINGS = "settings.json"
    const val FILE_ACCOUNT = "account.json"
    const val FILE_PLAYBACK_PROGRESS = "playback_progress.json"
    const val FILE_SENT_HISTORY = "sent_history.json"

    fun accountJson(cookies: String): String = JSONObject().apply {
        put("type", TYPE_ACCOUNT)
        put("formatVersion", FORMAT_VERSION)
        put("cookies", cookies)
    }.toString()

    /** 解析登录信息备份，返回原始 Cookie 串；类型/版本不对或为空返回 null。 */
    fun parseAccount(text: String): String? {
        val obj = runCatching { JSONObject(text) }.getOrNull() ?: return null
        if (obj.optString("type") != TYPE_ACCOUNT || obj.optInt("formatVersion", 0) > FORMAT_VERSION) return null
        return obj.optString("cookies").takeIf { it.isNotBlank() }
    }

    fun settingsJson(prefs: Map<String, PrefsSnapshot>): String = JSONObject().apply {
        put("type", TYPE_SETTINGS)
        put("formatVersion", FORMAT_VERSION)
        put("prefs", JSONObject().apply { prefs.forEach { (name, snapshot) -> put(name, snapshot.toJson()) } })
    }.toString()

    fun parseSettings(text: String): Map<String, PrefsSnapshot>? {
        val obj = runCatching { JSONObject(text) }.getOrNull() ?: return null
        if (obj.optString("type") != TYPE_SETTINGS || obj.optInt("formatVersion", 0) > FORMAT_VERSION) return null
        val prefs = obj.optJSONObject("prefs") ?: return null
        val result = LinkedHashMap<String, PrefsSnapshot>()
        val keys = prefs.keys()
        while (keys.hasNext()) {
            val name = keys.next()
            val snapshot = prefs.optJSONObject(name) ?: return null
            result[name] = PrefsSnapshot.fromJson(snapshot)
        }
        return result.takeIf { it.isNotEmpty() }
    }

    fun prefsJson(snapshot: PrefsSnapshot): String = JSONObject().apply {
        put("type", TYPE_PREFS)
        put("formatVersion", FORMAT_VERSION)
        put("data", snapshot.toJson())
    }.toString()

    fun parsePrefs(text: String): PrefsSnapshot? {
        val obj = runCatching { JSONObject(text) }.getOrNull() ?: return null
        if (obj.optString("type") != TYPE_PREFS || obj.optInt("formatVersion", 0) > FORMAT_VERSION) return null
        return obj.optJSONObject("data")?.let(PrefsSnapshot::fromJson)
    }
}

data class BackupMeta(
    val appName: String,
    val versionName: String,
    val versionCode: Int,
    val exportTime: String,
    val files: List<String> = emptyList(),
)

data class ParsedArchive(val meta: BackupMeta, val entries: Map<String, String>) {
    /** 与 PiliPlus 一致的兼容性提示：来源应用不同或版本更新时提示，但不阻止导入。 */
    fun warning(appName: String, versionCode: Int): String? {
        val warnings = buildList {
            if (meta.appName.isNotBlank() && meta.appName != appName) {
                add("此数据包来自「${meta.appName}」，与当前应用不同，可能不完全兼容")
            }
            if (meta.versionCode > versionCode) {
                add("此数据包来自更新版本（v${meta.versionName}，构建号 ${meta.versionCode}），当前应用较旧（构建号 $versionCode），部分数据可能无法正确还原")
            }
        }
        return warnings.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }
}

/** 所有数据归档（ZIP）：meta.json + settings.json + account.json + playback_progress.json + sent_history.json。 */
object BackupArchive {
    fun build(meta: BackupMeta, entries: Map<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            // files 以实际写入的条目为准，避免调用方传空列表导致元信息与内容不一致。
            putEntry(zip, BackupFormat.FILE_META, metaJson(meta.copy(files = entries.keys.toList())).toString())
            entries.forEach { (name, text) -> putEntry(zip, name, text) }
        }
        return out.toByteArray()
    }

    fun metaJson(meta: BackupMeta): JSONObject = JSONObject().apply {
        put("type", BackupFormat.TYPE_ARCHIVE)
        put("formatVersion", BackupFormat.FORMAT_VERSION)
        put("appName", meta.appName)
        put("versionName", meta.versionName)
        put("versionCode", meta.versionCode)
        put("exportTime", meta.exportTime)
        put("files", JSONArray(meta.files))
    }

    /** 解析归档：校验 meta 类型/版本与总大小，返回 meta 与条目文本；不合法返回 null。 */
    fun parse(bytes: ByteArray): ParsedArchive? {
        if (bytes.isEmpty() || bytes.size > BackupFormat.MAX_ARCHIVE_BYTES) return null
        val entries = LinkedHashMap<String, String>()
        var total = 0L
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(8 * 1024)
                    while (true) {
                        val read = zip.read(chunk)
                        if (read <= 0) break
                        total += read
                        if (total > BackupFormat.MAX_ARCHIVE_BYTES) return null
                        buffer.write(chunk, 0, read)
                    }
                    entries[entry.name] = buffer.toString("UTF-8")
                }
            }
        }.getOrElse { return null }
        val metaText = entries[BackupFormat.FILE_META] ?: return null
        val metaObj = runCatching { JSONObject(metaText) }.getOrNull() ?: return null
        if (metaObj.optString("type") != BackupFormat.TYPE_ARCHIVE) return null
        val format = metaObj.optInt("formatVersion", 0)
        if (format <= 0 || format > BackupFormat.FORMAT_VERSION) return null
        val files = metaObj.optJSONArray("files")
            ?.let { array -> (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) } }
            .orEmpty()
        val meta = BackupMeta(
            appName = metaObj.optString("appName"),
            versionName = metaObj.optString("versionName"),
            versionCode = metaObj.optInt("versionCode", 0),
            exportTime = metaObj.optString("exportTime"),
            files = files,
        )
        return ParsedArchive(meta, entries)
    }

    private fun putEntry(zip: ZipOutputStream, name: String, text: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(text.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }
}
