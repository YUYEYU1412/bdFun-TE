package com.aritxonly.bdfun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.core.domain.encodeSponsorCategoryActions
import com.aritxonly.bdfun.openInAppWebPage
import com.aritxonly.bdfun.core.domain.encodeSponsorCategoryColors
import com.aritxonly.bdfun.core.domain.normalizeSponsorServer
import com.aritxonly.bdfun.core.domain.parseSponsorCategoryActions
import com.aritxonly.bdfun.core.domain.parseSponsorCategoryColors
import com.aritxonly.bdfun.core.domain.randomSponsorUserId
import com.aritxonly.bdfun.core.model.video.SponsorCategory
import com.aritxonly.bdfun.core.model.video.SponsorCategoryAction
import com.aritxonly.bdfun.feature.settings.application.SponsorBlockSettingsUiState
import com.aritxonly.bdfun.feature.settings.application.SponsorServerStatus
import com.aritxonly.bdfun.feature.settings.presentation.SettingsBindings
import com.aritxonly.teakui.chrome.TeakLargeTitle
import com.aritxonly.teakui.chrome.TrackTeakPageScroll
import com.aritxonly.teakui.material.LocalTeakBackdrop
import com.aritxonly.teakui.settings.TeakSettingsActionRow
import com.aritxonly.teakui.settings.TeakSettingsDropdownRow
import com.aritxonly.teakui.settings.TeakSettingsGroupCard
import com.aritxonly.teakui.settings.TeakSettingsSwitchRow
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import kotlin.math.roundToInt

private const val SponsorAboutUrl = "https://github.com/BilibiliSponsorBlock/plugin"
private val SponsorModeLabels = listOf("关闭", "提示", "自动跳过")

/**
 * 「空降助手」设置二级页（对齐 PiliPlus SponsorBlockPage）：
 * 常规模式/最短时长/提示/统计、12 个类别的处理方式与颜色、服务器状态/个人统计/用户 ID/服务器地址/关于。
 */
@Composable
internal fun SponsorBlockSettingsContent(runtime: SettingsPageRuntime) {
    val settings = runtime.settings
    val holder = runtime.sponsorBlock
    val state by holder.state.collectAsState()
    val list = rememberLazyListState()
    TrackTeakPageScroll(list)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mode = settings.sponsorSkipMode.coerceIn(0, 2)
    val actions = parseSponsorCategoryActions(settings.sponsorCategoryActions)
    val colors = parseSponsorCategoryColors(settings.sponsorCategoryColors)
    val server = normalizeSponsorServer(settings.sponsorServer)
    val userId = settings.sponsorUserId
    // 首次进入、服务器或用户 ID 变化时检查状态并拉取个人统计；没有用户 ID 时先生成一个再触发。
    LaunchedEffect(server, userId) {
        if (userId.isBlank()) {
            settings.sponsorUserId = randomSponsorUserId()
            return@LaunchedEffect
        }
        holder.checkStatus(server)
        holder.loadUserInfo(server, userId)
    }
    var editingDuration by remember { mutableStateOf(false) }
    var editingUserId by remember { mutableStateOf(false) }
    var editingServer by remember { mutableStateOf(false) }
    var colorCategory by remember { mutableStateOf<SponsorCategory?>(null) }
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = settingsListPadding()) {
        item { TeakLargeTitle("空降助手") }
        item { SponsorGeneralCard(settings, mode) { editingDuration = true } }
        item {
            SponsorCategoriesCard(actions, colors,
                onAction = { category, action ->
                    settings.sponsorCategoryActions = encodeSponsorCategoryActions(actions + (category to action))
                },
                onColor = { colorCategory = it })
        }
        item {
            SponsorServerCard(
                state = state, server = server, userId = userId,
                onCheck = { scope.launch { holder.checkStatus(server) } },
                onRefreshInfo = { scope.launch { holder.loadUserInfo(server, userId) } },
                onEditUser = { editingUserId = true },
                onEditServer = { editingServer = true },
                onAbout = { runCatching { openInAppWebPage(context, SponsorAboutUrl) } },
            )
        }
        item { androidx.compose.foundation.layout.Spacer(Modifier.size(1.dp)) }
    }
    if (editingDuration) {
        SponsorDurationDialog(settings.sponsorMinDurationSec, onDismiss = { editingDuration = false }) {
            settings.sponsorMinDurationSec = it
            editingDuration = false
        }
    }
    if (editingUserId) {
        SponsorUserIdDialog(userId, onDismiss = { editingUserId = false }) {
            settings.sponsorUserId = it
            editingUserId = false
        }
    }
    if (editingServer) {
        SponsorServerDialog(settings.sponsorServer, onDismiss = { editingServer = false }) {
            settings.sponsorServer = it
            editingServer = false
        }
    }
    colorCategory?.let { category ->
        SponsorColorDialog(
            category = category,
            current = colors[category] ?: category.defaultColor,
            onDismiss = { colorCategory = null },
        ) { argb ->
            settings.sponsorCategoryColors = encodeSponsorCategoryColors(colors + (category to argb))
            colorCategory = null
        }
    }
}

@Composable
private fun SponsorGeneralCard(settings: SettingsBindings, mode: Int, onEditDuration: () -> Unit) {
    TeakSettingsGroupCard("常规") {
        item("mode") {
            TeakSettingsDropdownRow(
                title = "空降助手",
                description = "关闭后不请求也不显示空降片段；类别设为「跟随全局」时按这里的模式处理",
                options = SponsorModeLabels,
                selected = mode,
                onSelected = { settings.sponsorSkipMode = it },
            )
        }
        item("duration") {
            TeakSettingsActionRow(
                title = "最短片段时长",
                trailing = sponsorDurationLabel(settings.sponsorMinDurationSec),
                onClick = onEditDuration,
            )
        }
        item("toast") {
            TeakSettingsSwitchRow("显示跳过提示", "跳过片段时在播放器内提示", settings.sponsorShowToast) {
                settings.sponsorShowToast = it
            }
        }
        item("track") {
            TeakSettingsSwitchRow("跳过次数统计", "跳过时向服务器上报，让贡献片段的人知道帮到了多少人", settings.sponsorTrack) {
                settings.sponsorTrack = it
            }
        }
    }
}

@Composable
private fun SponsorCategoriesCard(
    actions: Map<SponsorCategory, SponsorCategoryAction>,
    colors: Map<SponsorCategory, Long>,
    onAction: (SponsorCategory, SponsorCategoryAction) -> Unit,
    onColor: (SponsorCategory) -> Unit,
) {
    TeakSettingsGroupCard("分类") {
        SponsorCategory.entries.forEach { category ->
            item(category.key) {
                SponsorCategoryRow(
                    category = category,
                    action = actions[category] ?: SponsorCategoryAction.FollowGlobal,
                    color = colors[category] ?: category.defaultColor,
                    onAction = { onAction(category, it) },
                    onColorClick = { onColor(category) },
                )
            }
        }
    }
}

/** 类别行：左侧类别色圆点（点按换色）+ 标题与说明，右侧为处理方式下拉。 */
@Composable
private fun SponsorCategoryRow(
    category: SponsorCategory,
    action: SponsorCategoryAction,
    color: Long,
    onAction: (SponsorCategoryAction) -> Unit,
    onColorClick: () -> Unit,
) {
    val options = SponsorCategoryAction.entries
    GlassDropdownPreference(
        onSelectedIndexChange = { index -> options.getOrNull(index)?.let(onAction) },
        items = options.map { it.label },
        selectedIndex = options.indexOf(action).coerceAtLeast(0),
        title = category.title,
        backdrop = LocalTeakBackdrop.current,
        summary = category.description,
        renderInRootScaffold = false,
        startAction = {
            Box(
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(interactionSource = null, indication = null, onClick = onColorClick),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(Color(color)))
            }
        },
    )
}

@Composable
private fun SponsorServerCard(
    state: SponsorBlockSettingsUiState,
    server: String,
    userId: String,
    onCheck: () -> Unit,
    onRefreshInfo: () -> Unit,
    onEditUser: () -> Unit,
    onEditServer: () -> Unit,
    onAbout: () -> Unit,
) {
    TeakSettingsGroupCard("服务器与账户") {
        item("status") {
            TeakSettingsActionRow("服务器状态", trailing = sponsorStatusLabel(state.status), onClick = onCheck)
        }
        item("info") {
            TeakSettingsActionRow("您的信息", trailing = sponsorUserInfoLabel(state), onClick = onRefreshInfo)
        }
        item("user") {
            TeakSettingsActionRow("用户ID", trailing = sponsorUserIdLabel(userId), onClick = onEditUser)
        }
        item("server") {
            TeakSettingsActionRow("服务器地址", trailing = server.removePrefix("https://").removePrefix("http://"), onClick = onEditServer)
        }
        item("about") {
            TeakSettingsActionRow("关于空降助手", trailing = "GitHub", onClick = onAbout)
        }
    }
}

private fun sponsorStatusLabel(status: SponsorServerStatus): String = when (status) {
    SponsorServerStatus.Unknown -> "——"
    SponsorServerStatus.Checking -> "检测中…"
    SponsorServerStatus.Ready -> "正常"
    SponsorServerStatus.Failed -> "错误"
}

private fun sponsorUserInfoLabel(state: SponsorBlockSettingsUiState): String {
    if (state.userInfoLoading) return "加载中…"
    state.userInfoError?.let { return it }
    val info = state.userInfo ?: return "点按刷新"
    val minutes = info.minutesSaved.roundToInt()
    val saved = if (minutes >= 60) "${minutes / 60}小时${minutes % 60}分钟" else "${minutes}分钟"
    return "提交${info.segmentCount} · 节省${info.viewCount} · $saved"
}

private fun sponsorUserIdLabel(userId: String): String = when {
    userId.isBlank() -> "未生成"
    userId.length > 12 -> "${userId.take(8)}…${userId.takeLast(4)}"
    else -> userId
}

private fun sponsorDurationLabel(seconds: Float): String = when {
    seconds <= 0f -> "不限制"
    seconds == seconds.toInt().toFloat() -> "${seconds.toInt()}秒"
    else -> "${seconds}秒"
}
