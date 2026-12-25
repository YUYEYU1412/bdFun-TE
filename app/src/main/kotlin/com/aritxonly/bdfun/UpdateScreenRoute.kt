package com.aritxonly.bdfun

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.aritxonly.bdfun.presentation.update.TeakUpdateChecker
import com.aritxonly.bdfun.presentation.update.TeakUpdateInfo
import com.aritxonly.bdfun.presentation.update.TeakUpdatePage
import com.aritxonly.bdfun.presentation.update.TeakUpdateResult
import kotlinx.coroutines.launch

/** Activity 与设置右栏共用同一更新页装配，权限请求仍由所在 Activity 持有。 */
@Composable
internal fun UpdateScreenRoute() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val versionName = remember { BuildConfig.VERSION_NAME.removeSuffix("-debug") }
    var checking by remember { mutableStateOf(true) }
    var result by remember { mutableStateOf<TeakUpdateResult?>(null) }
    var lastInfo by remember { mutableStateOf<TeakUpdateInfo?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    fun runCheck() {
        scope.launch {
            checking = true
            result = null
            val checked = TeakUpdateChecker.check(versionName)
            result = checked
            checking = false
            if (checked is TeakUpdateResult.Available) lastInfo = checked.info
            if (checked is TeakUpdateResult.Failed) {
                Toast.makeText(context, "检查更新失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun downloadUpdate(info: TeakUpdateInfo) {
        if (downloading || info.downloadUrl.isBlank()) return
        scope.launch {
            downloading = true
            progress = 0f
            val uri = TeakUpdateChecker.download(
                context, info.downloadUrl,
                info.apkName.ifBlank { "bdFunTE-update.apk" },
            ) { progress = it }
            downloading = false
            if (uri == null) {
                Toast.makeText(context, "下载失败", Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (!context.packageManager.canRequestPackageInstalls()) {
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${context.packageName}"),
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                return@launch
            }
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
            }
        }
    }

    LaunchedEffect(Unit) { runCheck() }

    TeakUpdatePage(
        current = versionName,
        checking = checking,
        result = result,
        lastInfo = lastInfo,
        downloading = downloading,
        progress = progress,
        onCheck = { runCheck() },
        onDownload = { lastInfo?.let(::downloadUpdate) },
        animationsEnabled = AppGraph.settings.animationsEnabled,
    )
}
