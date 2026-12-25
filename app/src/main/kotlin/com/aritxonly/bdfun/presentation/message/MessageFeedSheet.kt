package com.aritxonly.bdfun.ui

import com.aritxonly.teakui.TeakMenuItem

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.aritxonly.bdfun.feature.message.application.MessageFeedUiState
import com.aritxonly.teakui.modal.AlertDialog
import com.aritxonly.teakui.modal.TextButton

@Composable
internal fun MessageFeedSheet(
    kind: MessageFeedKind,
    snapshot: MessageFeedUiState,
    menu: MessageFeedMenuStateHolder,
    onMutate: (Boolean) -> Unit,
) {
    val target = menu.selected
    // dismiss 会立刻清空 selected，但玻璃菜单外壳还要保留约 480ms 播完退场弹簧；
    // 退场期间沿用最后一次目标渲染，避免菜单项瞬间消失、只剩空壳收缩。
    var exitTarget by remember { mutableStateOf(target) }
    if (target != null) exitTarget = target
    val renderTarget = target ?: exitTarget
    val enabled = target != null && !snapshot.busy && snapshot.loadingByTab[target.first] != true
    var exitEnabled by remember { mutableStateOf(enabled) }
    if (menu.showMenu && target != null) exitEnabled = enabled
    val renderEnabled = if (target != null) enabled else exitEnabled
    TeakGlassMenu(
        visible = menu.showMenu && target != null,
        onDismiss = { menu.showMenu = false; menu.selected = null },
        anchorInWindow = menu.anchor,
        minWidth = 148.dp,
    ) {
        val item = renderTarget
        // 点赞接口支持通知开关，回复和系统通知只有删除能力。
        if (kind == MessageFeedKind.Like && item != null) {
            TeakMenuItem(
                text = if (item.second.noticeState == 0) "不再通知" else "接收通知",
                enabled = renderEnabled,
                onClick = {
                    menu.showMenu = false
                    onMutate(false)
                },
            )
        }
        TeakMenuItem(text = "删除", enabled = renderEnabled, onClick = {
            menu.showMenu = false
            menu.confirmDelete = true
        })
    }
    AlertDialog(
        show = menu.confirmDelete && target != null,
        onDismissRequest = {
            if (!snapshot.busy) {
                menu.confirmDelete = false
                menu.selected = null
            }
        },
        miuixTitle = "删除通知？",
        miuixSummary = if (kind == MessageFeedKind.Like)
            "删除后，有新的点赞时这条通知会重新出现在列表。" else "确认删除这条通知？",
        confirmButton = {
            TextButton(onClick = { onMutate(true) }, enabled = enabled, miuixText = "删除", destructive = true) {
                Text("删除")
            }
        },
        dismissButton = {
            TextButton(onClick = { menu.confirmDelete = false; menu.selected = null },
                enabled = !snapshot.busy, miuixText = "取消") { Text("取消") }
        },
    )
}
