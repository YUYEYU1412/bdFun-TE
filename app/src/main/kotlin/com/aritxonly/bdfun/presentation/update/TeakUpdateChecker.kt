/*
 * bdFun TE 更新检查器：移植自 Megurine TE 的 UpdateChecker（GitHub Releases 校验、语义版本比较、
 * 镜像下载与进度回调），更新源指向 bdFun TE 自己的 GitHub Releases
 */
package com.aritxonly.bdfun.presentation.update

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

internal data class TeakUpdateInfo(
    val version: String,
    val releaseName: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val downloadUrl: String,
    val notes: String,
    val htmlUrl: String,
    val isPrerelease: Boolean = false,
)

internal sealed interface TeakUpdateResult {
    data class Available(val info: TeakUpdateInfo) : TeakUpdateResult
    data object UpToDate : TeakUpdateResult
    data class Failed(val message: String) : TeakUpdateResult
}

private enum class VersionStage(val rank: Int, val label: String) {
    OTHER(0, ""),
    BETA(1, "Beta"),
    RC(2, "RC"),
    RELEASE(3, ""),
}

private fun String.toLabel(): String = lowercase().replaceFirstChar { it.uppercase() }

private data class AppVersion(
    val numbers: List<Int>,
    val stage: VersionStage = VersionStage.RELEASE,
    val stageIndex: Int = 0,
    val suffix: String = "",
) {
    val display: String
        get() {
            val base = numbers.joinToString(".")
            return when (stage) {
                VersionStage.RELEASE -> base
                VersionStage.OTHER -> if (suffix.isBlank()) base else "$base ${suffix.toLabel()}"
                else -> "$base ${stage.label}${if (stageIndex > 0) stageIndex.toString() else ""}"
            }
        }
}

internal object TeakUpdateChecker {
    /** bdFun TE 自己的 GitHub Releases API */
    private const val RELEASES_API = "https://api.github.com/repos/YUYEYU1412/bdFun-TE/releases?per_page=10"
    private const val USER_AGENT = "bdFunTE-Android"
    /** 与 Megurine TE 一致：主加速镜像 + 备用镜像，失败时依次回退，最后直连源站 */
    private val DOWNLOAD_MIRRORS = listOf("https://v4.gh-proxy.com/", "https://gh-proxy.com/")
    private const val PREFS_NAME = "app_update"
    private const val KEY_INCLUDE_PRERELEASE = "include_prerelease"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 30_000

    private val VERSION_PATTERN =
        Regex("""(\d+(?:\.\d+)+)(?:[\s\-_.]?([A-Za-z][A-Za-z0-9.]*))?""")

    private val IGNORED_SUFFIXES = setOf(
        "arm", "arm64", "arm64v8a", "armeabi", "v7a", "v8a", "x86", "x86_64",
        "universal", "release", "debug", "signed", "unsigned", "apk", "all", "android",
    )

    /** 大文件下载不能用 callTimeout 限制整次调用，只限制连接与单次读写空闲，与 Megurine TE HttpClient 一致 */
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(READ_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
            .writeTimeout(READ_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    internal fun includePrerelease(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_INCLUDE_PRERELEASE, false)

    internal fun setIncludePrerelease(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_INCLUDE_PRERELEASE, value).apply()
    }

    private class ReleaseEntry(
        val index: Int,
        val version: AppVersion,
        val apkName: String,
        val apkSize: Long,
        val downloadUrl: String,
        val notes: String,
        val htmlUrl: String,
        val releaseName: String,
        val isPrerelease: Boolean,
    )

    suspend fun check(
        currentVersion: String,
        includePrerelease: Boolean = false,
    ): TeakUpdateResult = withContext(Dispatchers.IO) {
        if (RELEASES_API.isBlank()) return@withContext TeakUpdateResult.UpToDate
        val body = text(RELEASES_API) ?: return@withContext TeakUpdateResult.Failed("网络连接失败")
        try {
            val releases = JSONArray(body)
            val entries = mutableListOf<ReleaseEntry>()
            for (i in 0 until releases.length()) {
                val candidate = releases.optJSONObject(i) ?: continue
                if (candidate.optBoolean("draft", false)) continue
                var apkName = ""
                var apkSize = 0L
                var downloadUrl = ""
                val assets = candidate.optJSONArray("assets")
                if (assets != null) {
                    for (j in 0 until assets.length()) {
                        val asset = assets.optJSONObject(j) ?: continue
                        val name = asset.optString("name").orEmpty()
                        if (!name.endsWith(".apk", ignoreCase = true)) continue
                        apkName = name
                        apkSize = asset.optLong("size", 0L)
                        downloadUrl = asset.optString("browser_download_url").orEmpty()
                        break
                    }
                }
                val tag = candidate.optString("tag_name").orEmpty()
                val releaseName = candidate.optString("name").orEmpty()
                val version = parseVersion(tag) ?: continue
                entries += ReleaseEntry(
                    index = i,
                    version = version,
                    apkName = apkName,
                    apkSize = apkSize,
                    downloadUrl = downloadUrl,
                    notes = candidate.optString("body").orEmpty(),
                    htmlUrl = candidate.optString("html_url").orEmpty(),
                    releaseName = releaseName.ifBlank { tag },
                    isPrerelease = candidate.optBoolean("prerelease", false),
                )
            }

            val downloadable = entries.filter { it.downloadUrl.isNotBlank() }
            val selected = if (includePrerelease) {
                downloadable.firstOrNull { it.isPrerelease }
                    ?: downloadable.firstOrNull { !it.isPrerelease }
            } else {
                downloadable.firstOrNull { !it.isPrerelease }
            } ?: return@withContext TeakUpdateResult.Failed("未找到更新信息")

            val info = TeakUpdateInfo(
                version = selected.version.display,
                releaseName = selected.releaseName,
                apkName = selected.apkName,
                apkSizeBytes = selected.apkSize,
                downloadUrl = selected.downloadUrl,
                notes = selected.notes,
                htmlUrl = selected.htmlUrl,
                isPrerelease = selected.isPrerelease,
            )
            if (currentVersion == "9.9.9.9") return@withContext TeakUpdateResult.Available(info)
            val current = parseVersion(currentVersion)
                ?: return@withContext TeakUpdateResult.Available(info)
            if (includePrerelease && selected.isPrerelease) {
                val byNumbers = compareNumbers(selected.version.numbers, current.numbers)
                return@withContext if (byNumbers > 0 || (byNumbers == 0 && !sameVersion(selected.version, current))) {
                    TeakUpdateResult.Available(info)
                } else {
                    TeakUpdateResult.UpToDate
                }
            }
            if (hasUpdate(selected, current, entries)) TeakUpdateResult.Available(info)
            else TeakUpdateResult.UpToDate
        } catch (_: Throwable) {
            TeakUpdateResult.Failed("解析更新信息失败")
        }
    }

    private fun text(url: String): String? = try {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
            .get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            response.body?.string()
        }
    } catch (_: Throwable) {
        null
    }

    private fun hasUpdate(
        remote: ReleaseEntry, current: AppVersion, entries: List<ReleaseEntry>,
    ): Boolean {
        val byNumbers = compareNumbers(remote.version.numbers, current.numbers)
        if (byNumbers != 0) return byNumbers > 0
        val remoteStage = remote.version.stage
        val currentStage = current.stage
        val bothKnown = remoteStage != VersionStage.OTHER && currentStage != VersionStage.OTHER
        if (bothKnown) {
            if (remoteStage.rank != currentStage.rank) return remoteStage.rank > currentStage.rank
            val sequential = remoteStage == VersionStage.RC || remoteStage == VersionStage.BETA
            if (sequential && remote.version.stageIndex != current.stageIndex) {
                return remote.version.stageIndex > current.stageIndex
            }
        }
        val currentEntry = entries.firstOrNull { sameVersion(it.version, current) } ?: return false
        return remote.index < currentEntry.index
    }

    private fun compareNumbers(a: List<Int>, b: List<Int>): Int {
        val size = maxOf(a.size, b.size)
        for (i in 0 until size) {
            val left = a.getOrElse(i) { 0 }
            val right = b.getOrElse(i) { 0 }
            if (left != right) return if (left > right) 1 else -1
        }
        return 0
    }

    private fun sameVersion(a: AppVersion, b: AppVersion): Boolean =
        compareNumbers(a.numbers, b.numbers) == 0 &&
            a.stage == b.stage &&
            a.stageIndex == b.stageIndex &&
            a.suffix.equals(b.suffix, ignoreCase = true)

    private fun parseVersion(source: String): AppVersion? {
        if (source.isBlank()) return null
        val match = VERSION_PATTERN.find(source) ?: return null
        val numbers = match.groupValues[1].split('.').map { it.toIntOrNull() ?: 0 }
        if (numbers.isEmpty()) return null
        val raw = match.groupValues[2].trim().trim('-', '_', '.')
        if (raw.isEmpty()) return AppVersion(numbers)
        val lower = raw.lowercase()
        if (lower in IGNORED_SUFFIXES) return AppVersion(numbers)
        val head = lower.takeWhile { it.isLetter() }
        val stageIndex = lower.dropWhile { it.isLetter() }
            .trim('-', '_', '.').toIntOrNull() ?: 0
        return when (head) {
            "rc" -> AppVersion(numbers, VersionStage.RC, stageIndex)
            "beta" -> AppVersion(numbers, VersionStage.BETA, stageIndex)
            "release", "final", "stable" -> AppVersion(numbers, VersionStage.RELEASE)
            else -> AppVersion(numbers, VersionStage.OTHER, 0, raw)
        }
    }

    suspend fun download(
        context: Context,
        url: String,
        displayName: String,
        onProgress: (Float) -> Unit,
    ): Uri? = withContext(Dispatchers.IO) {
        var target: Uri? = null
        try {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/vnd.android.package-archive")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext null
            target = uri
            val candidates = mirrorCandidates(url)
            for (candidate in candidates) {
                val ok = runCatching {
                    val out = resolver.openOutputStream(uri) ?: return@runCatching false
                    val request = Request.Builder()
                        .url(candidate)
                        .header("User-Agent", USER_AGENT)
                        .get().build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@runCatching false
                        val body = response.body ?: return@runCatching false
                        val total = body.contentLength()
                        val input = body.byteStream()
                        var lastPercent = -1
                        out.use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var read: Int
                            var done = 0L
                            while (input.read(buffer).also { read = it } != -1) {
                                output.write(buffer, 0, read)
                                done += read
                                if (total > 0L) {
                                    val percent = (done * 100L / total).toInt()
                                    if (percent != lastPercent) {
                                        lastPercent = percent
                                        withContext(Dispatchers.Main) { onProgress(percent / 100f) }
                                    }
                                }
                            }
                            output.flush()
                        }
                        true
                    }
                }.getOrDefault(false)
                if (ok) {
                    withContext(Dispatchers.Main) { onProgress(1f) }
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return@withContext target
                }
                withContext(Dispatchers.Main) { onProgress(0f) }
            }
            target?.let { runCatching { context.contentResolver.delete(it, null, null) } }
            null
        } catch (_: Throwable) {
            target?.let { runCatching { context.contentResolver.delete(it, null, null) } }
            null
        }
    }

    private fun mirrorCandidates(url: String): List<String> =
        if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
            DOWNLOAD_MIRRORS.map { it + url } + url
        } else {
            listOf(url)
        }
}
