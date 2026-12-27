package com.aritxonly.bdfun.ui

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.AppGraph
import com.aritxonly.bdfun.BuildConfig
import com.aritxonly.bdfun.MainActivity
import com.aritxonly.bdfun.infra.storage.AndroidDataBackup
import com.aritxonly.bdfun.infra.storage.BackupArchive
import com.aritxonly.bdfun.infra.storage.BackupFormat
import com.aritxonly.bdfun.infra.storage.BackupMeta
import com.aritxonly.bdfun.infra.storage.ParsedArchive
import com.aritxonly.teakui.modal.AlertDialog
import com.aritxonly.teakui.modal.TeakActionSheet
import com.aritxonly.teakui.modal.TextButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class BackupTarget { Account, Settings, All }

private enum class BackupAction { ExportClipboard, ExportFile, ImportClipboard, ImportFile }

private sealed interface BackupConfirm {
    data class Account(val cookies: String) : BackupConfirm
    data class Settings(val json: String) : BackupConfirm
    data class All(val archive: ParsedArchive) : BackupConfirm
}

private class BackupLaunchers(
    val exportAccount: (String) -> Unit,
    val importAccount: () -> Unit,
    val exportSettings: (String) -> Unit,
    val importSettings: () -> Unit,
    val exportAll: (String) -> Unit,
    val importAll: () -> Unit,
)

/**
 * 「数据与备份」页的导入/导出分区：登录信息、设置与所有数据（压缩包），
 * 对应 PiliPlus 关于页的「导入/导出登录信息 / 设置 / 所有数据」。
 */
@Composable
internal fun AboutBackupSection(auroraBackdrop: Backdrop, horizontalPadding: Dp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backup = remember(context) { AndroidDataBackup(context.applicationContext) }
    var sheet by remember { mutableStateOf<BackupTarget?>(null) }
    // 关闭动画期间面板还要继续显示最后一次打开的菜单，避免内容先空掉再收起。
    var lastSheet by remember { mutableStateOf(BackupTarget.Account) }
    var confirm by remember { mutableStateOf<BackupConfirm?>(null) }
    val launchers = rememberBackupLaunchers(context, backup, scope) { confirm = it }
    AboutSection("导入与导出", auroraBackdrop, horizontalPadding) {
        BackupRow("导入/导出登录信息") { sheet = BackupTarget.Account }
        BackupRow("导入/导出设置") { sheet = BackupTarget.Settings }
        BackupRow("导入/导出所有数据") { sheet = BackupTarget.All }
    }
    androidx.compose.runtime.LaunchedEffect(sheet) { sheet?.let { lastSheet = it } }
    // 始终保留组合、用 visible 开关：和其它页面一样能播完收起动画。
    BackupActionSheet(
        target = lastSheet,
        visible = sheet != null,
        onDismiss = { sheet = null },
    ) { action ->
        val target = sheet ?: return@BackupActionSheet
        sheet = null
        dispatchBackupAction(action, target, context, backup, launchers)?.let { confirm = it }
    }
    confirm?.let { pending ->
        BackupConfirmDialog(pending, onDismiss = { confirm = null }) {
            confirm = null
            applyBackupConfirm(context, backup, pending, scope)
        }
    }
}

/** 备份页的说明分区：讲清每种备份包含什么、导入后会怎样。 */
@Composable
internal fun AboutBackupNotice(auroraBackdrop: Backdrop, horizontalPadding: Dp) {
    val color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackgroundVariant
    val style = top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles.body2
    AboutSection("说明", auroraBackdrop, horizontalPadding) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            listOf(
                "· 登录信息：导出当前账号的 Cookie，可导出到剪贴板或文件；从备份导入后立即生效，无需重启。",
                "· 设置：包含全部设置项、搜索记录与「我的页」板块布局；导入后应用会自动重启以生效。",
                "· 所有数据：压缩包内含设置、登录信息、本地观看进度与本机发送记录（不含历史、收藏、关注等服务端数据）。",
                "· 备份文件（尤其登录信息）包含账号凭据，请妥善保管，不要发给他人。",
            ).forEach { line ->
                Text(text = line, color = color, style = style, modifier = Modifier.padding(vertical = 3.dp))
            }
        }
    }
}

@Composable
private fun rememberBackupLaunchers(
    context: Context, backup: AndroidDataBackup, scope: CoroutineScope, onImport: (BackupConfirm) -> Unit,
): BackupLaunchers {
    val exportAccount = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { writeUri(context, uri, BackupFormat.accountJson(AppGraph.api.exportSession()).toByteArray()) }
            context.showToast(if (ok) "登录信息已导出" else "导出失败")
        }
    }
    val importAccount = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) { readUri(context, uri)?.toString(Charsets.UTF_8) }
            requestAccountImport(context, text)?.let(onImport)
        }
    }
    val exportSettings = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { writeUri(context, uri, backup.exportSettings().toByteArray()) }
            context.showToast(if (ok) "设置已导出" else "导出失败")
        }
    }
    val importSettings = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) { readUri(context, uri)?.toString(Charsets.UTF_8) }
            requestSettingsImport(context, text)?.let(onImport)
        }
    }
    val exportAll = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                val accountJson = if (AppGraph.api.isLoggedIn) BackupFormat.accountJson(AppGraph.api.exportSession()) else null
                writeUri(context, uri, backup.exportArchive(backupMeta(), accountJson))
            }
            context.showToast(if (ok) "所有数据已导出" else "导出失败")
        }
    }
    val importAll = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val bytes = withContext(Dispatchers.IO) { readUri(context, uri) }
            val parsed = bytes?.let { withContext(Dispatchers.Default) { BackupArchive.parse(it) } }
            if (parsed == null) context.showToast("不是有效的数据包") else onImport(BackupConfirm.All(parsed))
        }
    }
    return BackupLaunchers(
        exportAccount = { name -> exportAccount.launch(name) },
        importAccount = { importAccount.launch(JSON_TYPES) },
        exportSettings = { name -> exportSettings.launch(name) },
        importSettings = { importSettings.launch(JSON_TYPES) },
        exportAll = { name -> exportAll.launch(name) },
        importAll = { importAll.launch(ZIP_TYPES) },
    )
}

private val JSON_TYPES = arrayOf("application/json", "text/plain", "application/octet-stream")
private val ZIP_TYPES = arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")

/** 执行菜单动作；需要确认的导入返回待确认项，其余返回 null。 */
private fun dispatchBackupAction(
    action: BackupAction, target: BackupTarget, context: Context,
    backup: AndroidDataBackup, launchers: BackupLaunchers,
): BackupConfirm? = when (action) {
    BackupAction.ExportClipboard -> {
        when (target) {
            BackupTarget.Account -> copyToClipboard(context, BackupFormat.accountJson(AppGraph.api.exportSession()), "登录信息已复制到剪贴板")
            BackupTarget.Settings -> copyToClipboard(context, backup.exportSettings(), "设置已复制到剪贴板")
            BackupTarget.All -> Unit
        }
        null
    }
    BackupAction.ExportFile -> {
        when (target) {
            BackupTarget.Account -> launchers.exportAccount(backupFileName("account", "json"))
            BackupTarget.Settings -> launchers.exportSettings(backupFileName("settings", "json"))
            BackupTarget.All -> launchers.exportAll(backupFileName("data", "zip"))
        }
        null
    }
    BackupAction.ImportClipboard -> when (target) {
        BackupTarget.Account -> requestAccountImport(context, readClipboard(context))
        BackupTarget.Settings -> requestSettingsImport(context, readClipboard(context))
        BackupTarget.All -> null
    }
    BackupAction.ImportFile -> {
        when (target) {
            BackupTarget.Account -> launchers.importAccount()
            BackupTarget.Settings -> launchers.importSettings()
            BackupTarget.All -> launchers.importAll()
        }
        null
    }
}

@Composable
private fun BackupRow(title: String, onClick: () -> Unit) {
    ArrowPreference(title = title, onClick = onClick)
}

@Composable
private fun BackupActionSheet(
    target: BackupTarget, visible: Boolean, onDismiss: () -> Unit, onAction: (BackupAction) -> Unit,
) {
    val title = when (target) {
        BackupTarget.Account -> "导入/导出登录信息"
        BackupTarget.Settings -> "导入/导出设置"
        BackupTarget.All -> "导入/导出所有数据"
    }
    TeakActionSheet(visible = visible, onDismiss = onDismiss, title = title) {
        val enabled = visible
        if (target == BackupTarget.All) {
            ActionSheetRow("导出到压缩包", enabled) { onAction(BackupAction.ExportFile) }
            ActionSheetRow("从压缩包导入", enabled) { onAction(BackupAction.ImportFile) }
        } else {
            ActionSheetRow("导出到剪贴板", enabled) { onAction(BackupAction.ExportClipboard) }
            ActionSheetRow("导出到文件", enabled) { onAction(BackupAction.ExportFile) }
            ActionSheetRow("从剪贴板导入", enabled) { onAction(BackupAction.ImportClipboard) }
            ActionSheetRow("从文件导入", enabled) { onAction(BackupAction.ImportFile) }
        }
    }
}

@Composable
private fun BackupConfirmDialog(confirm: BackupConfirm, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val (title, summary, action) = when (confirm) {
        is BackupConfirm.Account -> Triple(
            "导入登录信息？",
            "将用备份中的登录信息替换当前登录状态（当前：${if (AppGraph.api.isLoggedIn) "已登录" else "未登录"}）。",
            "导入",
        )
        is BackupConfirm.Settings -> Triple(
            "导入设置？",
            "将用备份覆盖当前全部设置（含搜索记录与我的页布局），应用将重启以生效。此操作不可撤销。",
            "导入并重启",
        )
        is BackupConfirm.All -> {
            val warning = confirm.archive.warning("bdFun TE", BuildConfig.VERSION_CODE)
            Triple(
                "导入所有数据？",
                (warning?.let { "$it\n\n" }.orEmpty()) +
                    "将用压缩包内的设置、登录信息、观看进度与发送记录覆盖当前数据，应用将重启以生效。此操作不可撤销。",
                "导入并重启",
            )
        }
    }
    AlertDialog(
        show = true,
        onDismissRequest = onDismiss,
        miuixTitle = title,
        miuixSummary = summary,
        confirmButton = { TextButton(onClick = onConfirm, primary = true, miuixText = action) { androidx.compose.material3.Text(action) } },
        dismissButton = { TextButton(onClick = onDismiss, miuixText = "取消") { androidx.compose.material3.Text("取消") } },
    )
}

private fun requestAccountImport(context: Context, text: String?): BackupConfirm? {
    if (text.isNullOrBlank()) {
        context.showToast("剪贴板无数据")
        return null
    }
    val cookies = BackupFormat.parseAccount(text)
    if (cookies == null) {
        context.showToast("不是有效的登录信息备份")
        return null
    }
    return BackupConfirm.Account(cookies)
}

private fun requestSettingsImport(context: Context, text: String?): BackupConfirm? {
    if (text.isNullOrBlank()) {
        context.showToast("剪贴板无数据")
        return null
    }
    val snapshots = BackupFormat.parseSettings(text)
    if (snapshots == null || snapshots.keys.none { it == "settings" || it == "mine_layout" }) {
        context.showToast("不是有效的设置备份")
        return null
    }
    return BackupConfirm.Settings(text)
}

private fun applyBackupConfirm(
    context: Context, backup: AndroidDataBackup, pending: BackupConfirm, scope: CoroutineScope,
) {
    when (pending) {
        is BackupConfirm.Account -> {
            AppGraph.api.importSession(pending.cookies)
            scope.launch {
                AppGraph.refreshSession()
                context.showToast("登录信息已导入")
            }
        }
        is BackupConfirm.Settings -> {
            if (backup.importSettings(pending.json)) restartApp(context) else context.showToast("导入失败：数据格式不正确")
        }
        is BackupConfirm.All -> {
            val result = backup.applyArchive(pending.archive)
            if (result.applied.isEmpty()) {
                context.showToast("导入失败：数据包内没有可识别的数据")
                return
            }
            result.accountCookies?.let { AppGraph.api.importSession(it) }
            if (result.failed.isNotEmpty()) context.showToast("部分数据导入失败：${result.failed.joinToString("、")}")
            restartApp(context)
        }
    }
}

private fun backupMeta(): BackupMeta = BackupMeta(
    appName = "bdFun TE",
    versionName = BuildConfig.VERSION_NAME,
    versionCode = BuildConfig.VERSION_CODE,
    exportTime = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.ROOT).format(Date()),
)

private fun backupFileName(kind: String, extension: String): String =
    "bdfun-te_${kind}_${SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT).format(Date())}.$extension"

private fun copyToClipboard(context: Context, text: String, successMessage: String) {
    runCatching {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("bdFun TE", text))
    }.onSuccess { context.showToast(successMessage) }.onFailure { context.showToast("复制失败") }
}

private fun readClipboard(context: Context): String? = runCatching {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
}.getOrNull()

private fun writeUri(context: Context, uri: Uri, bytes: ByteArray): Boolean = runCatching {
    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return false
    true
}.getOrDefault(false)

private fun readUri(context: Context, uri: Uri, limit: Int = BackupFormat.MAX_ARCHIVE_BYTES): ByteArray? = runCatching {
    context.contentResolver.openInputStream(uri)?.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > limit) return null
            out.write(buffer, 0, read)
        }
        out.toByteArray()
    }
}.getOrNull()

/** 重启应用：先由 AlarmManager 在进程退出后拉起 MainActivity，再结束当前进程让所有状态从磁盘重新加载。 */
internal fun restartApp(context: Context) {
    val intent = Intent(context, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
    val pending = PendingIntent.getActivity(
        context, 0, intent,
        PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    runCatching {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 120L, pending)
    }
    Runtime.getRuntime().exit(0)
}
