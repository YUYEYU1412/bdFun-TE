/*
 * 「账号」独立页：当前账号、隐私模式（对齐 PiliPlus 的匿名/无痕账号）与多账号管理。
 * 结构沿用设置二级页的 TeakSettingsGroupCard / 大标题，主题色仍取主题粉。
 */
package com.aritxonly.bdfun.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import com.aritxonly.bdfun.AppGraph
import com.aritxonly.bdfun.BrandPink
import com.aritxonly.bdfun.LoginActivity
import com.aritxonly.bdfun.feature.account.application.AccountCenterState
import com.aritxonly.bdfun.infra.bili.SavedAccount
import com.aritxonly.teakui.chrome.TeakLargeTitle
import com.aritxonly.teakui.chrome.TrackTeakPageScroll
import com.aritxonly.teakui.icons.AppGlyph
import com.aritxonly.teakui.icons.AdaptiveTeakUIIcons.Companion.current as teakIcons
import com.aritxonly.teakui.modal.AlertDialog
import com.aritxonly.teakui.modal.TextButton
import com.aritxonly.teakui.settings.TeakSettingsActionRow
import com.aritxonly.teakui.settings.TeakSettingsGroupCard
import com.aritxonly.teakui.settings.TeakSettingsSwitchRow
import com.aritxonly.teakui.settings.TeakSettingsValueRow
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SettingsAccountContent(session: SettingsBrowserSession, runtime: SettingsPageRuntime, modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val holder = AppGraph.accountCenter
    val state by holder.state.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(holder, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { holder.refresh() }
    }
    var confirmLogout by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SavedAccount?>(null) }
    val listState = rememberLazyListState()
    if (!session.navigation.searching) TrackTeakPageScroll(listState)
    val openLogin: () -> Unit = { context.startActivity(Intent(context, LoginActivity::class.java)) }
    val notify: (String) -> Unit = { runtime.navigation.onNotify(it) }
    LazyColumn(modifier.fillMaxSize(), state = listState, contentPadding = settingsListPadding()) {
        item { TeakLargeTitle("账号") }
        item {
            CurrentAccountGroup(state, onLogin = openLogin, onLogout = { confirmLogout = true })
        }
        item {
            PrivacyGroup(state,
                onToggle = { enabled ->
                    holder.setPrivacy(enabled)
                    notify(if (enabled) "已开启隐私模式" else "已关闭隐私模式")
                    if (enabled) scope.launch { holder.ensureAnonymousIdentity() }
                },
                onReset = { scope.launch { holder.resetAnonymous(); notify("已重置匿名身份") } },
            )
        }
        item {
            SavedAccountsGroup(state,
                onAdd = openLogin,
                onSwitch = { account ->
                    scope.launch {
                        val ok = holder.switchTo(account.mid)
                        notify(if (ok) "已切换到 ${accountLabel(account)}" else "切换失败：该账号登录已失效，请重新登录")
                    }
                },
                onDelete = { deleteTarget = it },
            )
        }
    }
    AccountConfirmDialogs(state, confirmLogout, deleteTarget,
        onDismissLogout = { confirmLogout = false },
        onConfirmLogout = {
            confirmLogout = false
            scope.launch { holder.logout(); notify("已退出当前账号") }
        },
        onDismissDelete = { deleteTarget = null },
        onConfirmDelete = { account ->
            deleteTarget = null
            scope.launch { holder.remove(account.mid); notify("已删除 ${accountLabel(account)}") }
        },
    )
}

@Composable
private fun CurrentAccountGroup(state: AccountCenterState, onLogin: () -> Unit, onLogout: () -> Unit) {
    val active = state.accounts.firstOrNull { it.mid == state.activeMid }
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        TeakSettingsGroupCard("当前账号") {
            item("current") {
                when {
                    state.loggedIn && active != null -> AccountIdentityRow(active,
                        trailing = if (state.privacyMode) "隐私模式" else "已登录",
                        badgeColor = if (state.privacyMode) BrandPink else null)
                    state.loggedIn -> TeakSettingsValueRow("已登录", "UID ${state.activeMid}")
                    else -> TeakSettingsActionRow("未登录", trailing = "点击登录", onClick = onLogin)
                }
            }
            if (state.loggedIn) item("logout") {
                TeakSettingsActionRow("退出当前账号", color = Color(0xFFE5484D), onClick = onLogout)
            }
        }
    }
}

@Composable
private fun PrivacyGroup(state: AccountCenterState, onToggle: (Boolean) -> Unit, onReset: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        TeakSettingsGroupCard("隐私模式") {
            item("privacy") {
                TeakSettingsSwitchRow(
                    title = "隐私模式",
                    description = "推荐、搜索、视频详情、评论列表与观看记录改用匿名身份，不写入当前账号；点赞、收藏、评论、直播弹幕与私信仍用登录账号。",
                    checked = state.privacyMode,
                    onCheckedChange = onToggle,
                )
            }
            item("anonymous_buvid") {
                TeakSettingsValueRow("匿名身份 buvid", state.anonymousBuvid.ifBlank {
                    if (state.privacyMode) "生成中…" else "开启后生成"
                })
            }
            item("reset_anonymous") {
                TeakSettingsActionRow("重置匿名身份", trailing = "重新生成", onClick = onReset)
            }
        }
    }
}

@Composable
private fun SavedAccountsGroup(
    state: AccountCenterState,
    onAdd: () -> Unit,
    onSwitch: (SavedAccount) -> Unit,
    onDelete: (SavedAccount) -> Unit,
) {
    val haptics = rememberTeakHaptics()
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        TeakSettingsGroupCard("已保存账号") {
            state.accounts.forEach { account ->
                item("account_${account.mid}") {
                    AccountManageRow(account, active = account.mid == state.activeMid && state.loggedIn,
                        onSwitch = { haptics.tap(); onSwitch(account) }, onDelete = { onDelete(account) })
                }
            }
            item("add_account") {
                TeakSettingsActionRow("添加账号", trailing = "扫码 / 网页登录", onClick = onAdd)
            }
        }
    }
}

@Composable
private fun AccountIdentityRow(account: SavedAccount, trailing: String, badgeColor: Color?) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccountAvatar(account, 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(accountLabel(account), color = colors.onBackground, fontSize = 16.sp,
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("UID ${account.mid}", color = colors.onBackgroundVariant, fontSize = 12.sp)
        }
        if (badgeColor != null) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(badgeColor.copy(alpha = 0.16f))
                .padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text(trailing, color = badgeColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        } else {
            Text(trailing, color = colors.onBackgroundVariant, fontSize = 12.sp)
        }
    }
}

@Composable
private fun AccountManageRow(account: SavedAccount, active: Boolean, onSwitch: () -> Unit, onDelete: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(interactionSource = null, indication = null) { if (!active) onSwitch() }
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccountAvatar(account, 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(accountLabel(account), color = colors.onBackground, fontSize = 15.sp,
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("UID ${account.mid}", color = colors.onBackgroundVariant, fontSize = 12.sp)
        }
        if (active) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(BrandPink.copy(alpha = 0.16f))
                .padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text("当前", color = BrandPink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        } else {
            Text("切换", color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier.size(36.dp).clip(CircleShape)
                .clickable(interactionSource = null, indication = null, onClick = onDelete),
            contentAlignment = Alignment.Center,
        ) {
            AppGlyph(teakIcons.Delete, colors.onBackgroundVariant, size = 16.dp)
        }
    }
}

@Composable
private fun AccountAvatar(account: SavedAccount, size: androidx.compose.ui.unit.Dp) {
    AsyncImage(
        model = rememberImageRequest(account.face),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(CircleShape).background(MiuixTheme.colorScheme.surfaceContainerHigh),
    )
}

@Composable
private fun AccountConfirmDialogs(
    state: AccountCenterState,
    confirmLogout: Boolean,
    deleteTarget: SavedAccount?,
    onDismissLogout: () -> Unit,
    onConfirmLogout: () -> Unit,
    onDismissDelete: () -> Unit,
    onConfirmDelete: (SavedAccount) -> Unit,
) {
    AlertDialog(
        show = confirmLogout,
        onDismissRequest = onDismissLogout,
        miuixTitle = "退出当前账号？",
        miuixSummary = "已保存的账号仍会保留在列表里，可随时切换回来。",
        confirmButton = {
            TextButton(onClick = onConfirmLogout, miuixText = "退出登录", destructive = true) { Text("退出登录") }
        },
        dismissButton = { TextButton(onClick = onDismissLogout, miuixText = "取消") { Text("取消") } },
    )
    val target = deleteTarget
    AlertDialog(
        show = target != null,
        onDismissRequest = onDismissDelete,
        miuixTitle = "删除账号？",
        miuixSummary = target?.let {
            "将从本机移除「${accountLabel(it)}」的登录信息" + if (it.mid == state.activeMid) "，并退出当前账号。" else "。"
        }.orEmpty(),
        confirmButton = {
            TextButton(onClick = { target?.let(onConfirmDelete) }, miuixText = "删除", destructive = true) { Text("删除") }
        },
        dismissButton = { TextButton(onClick = onDismissDelete, miuixText = "取消") { Text("取消") } },
    )
}

private fun accountLabel(account: SavedAccount): String =
    account.uname.ifBlank { "UID ${account.mid}" }
