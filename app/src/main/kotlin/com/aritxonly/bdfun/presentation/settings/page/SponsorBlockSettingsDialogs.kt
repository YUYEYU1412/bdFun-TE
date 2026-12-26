package com.aritxonly.bdfun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.core.domain.DEFAULT_SPONSOR_SERVER
import com.aritxonly.bdfun.core.domain.normalizeSponsorServer
import com.aritxonly.bdfun.core.domain.randomSponsorUserId
import com.aritxonly.bdfun.core.model.video.SponsorCategory
import com.aritxonly.teakui.TeakPlainTextField
import com.aritxonly.teakui.modal.AlertDialog
import com.aritxonly.teakui.modal.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 类别颜色可选色板：12 个类别默认色 + 主题粉与常见高对比色。 */
private val SponsorPalette: List<Long> = SponsorCategory.entries.map { it.defaultColor } + listOf(
    0xFFFB7299, 0xFF2196F3, 0xFFFF9800, 0xFF9C27B0, 0xFFFFFFFF, 0xFF000000,
)

@Composable
private fun SponsorDialogTitle(text: String) {
    Text(text, fontSize = 17.sp, fontWeight = FontWeight.Medium)
}

@Composable
private fun SponsorDialogHint(text: String, isError: Boolean = false) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = if (isError) MaterialTheme.colorScheme.error else MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
private fun SponsorLinkAction(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        fontSize = 13.sp,
        color = MiuixTheme.colorScheme.primary,
        modifier = Modifier
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp),
    )
}

/** 最短片段时长（秒）：与 PiliPlus 一致用输入框编辑，0 或留空表示不限制。 */
@Composable
internal fun SponsorDurationDialog(initial: Float, onDismiss: () -> Unit, onConfirm: (Float) -> Unit) {
    var text by remember { mutableStateOf(if (initial > 0f) sponsorNumberText(initial) else "") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = { SponsorDialogTitle("最短片段时长") },
        text = {
            Column {
                SponsorDialogHint("忽略短于此时长的片段；0 或留空表示不限制")
                Spacer(Modifier.height(10.dp))
                TeakPlainTextField(
                    value = text,
                    onValueChange = { input ->
                        text = input.filter { it.isDigit() || it == '.' }.take(6)
                        error = null
                    },
                    label = "最短片段时长",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                error?.let { SponsorDialogHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = text.trim().toFloatOrNull()
                    if (text.isNotBlank() && parsed == null) {
                        error = "请输入数字"
                    } else {
                        onConfirm((parsed ?: 0f).coerceIn(0f, 600f))
                    }
                },
                primary = true,
                miuixText = "确定",
            ) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss, miuixText = "取消") { Text("取消") } },
    )
}

/** 用户 ID：至少 30 位字母数字（默认 32 位十六进制），可一键随机生成。 */
@Composable
internal fun SponsorUserIdDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = { SponsorDialogTitle("用户ID") },
        text = {
            Column {
                SponsorDialogHint("32 位字母数字字符串，用于个人统计与投票")
                Spacer(Modifier.height(10.dp))
                TeakPlainTextField(
                    value = text,
                    onValueChange = { input ->
                        text = input.filter { it.isLetterOrDigit() }
                        error = null
                    },
                    label = "用户ID",
                )
                error?.let { SponsorDialogHint(it, isError = true) }
                SponsorLinkAction("随机生成") {
                    text = randomSponsorUserId()
                    error = null
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val value = text.trim()
                    if (value.length < 30) error = "用户ID要求至少为30个字符长度的纯字符串" else onConfirm(value)
                },
                primary = true,
                miuixText = "确定",
            ) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss, miuixText = "取消") { Text("取消") } },
    )
}

/** 服务器地址：需 http(s):// 开头，可一键恢复默认。 */
@Composable
internal fun SponsorServerDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = { SponsorDialogTitle("服务器地址") },
        text = {
            Column {
                SponsorDialogHint("默认 $DEFAULT_SPONSOR_SERVER，需要以 http:// 或 https:// 开头")
                Spacer(Modifier.height(10.dp))
                TeakPlainTextField(
                    value = text,
                    onValueChange = { input ->
                        text = input.trim()
                        error = null
                    },
                    label = "服务器地址",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                error?.let { SponsorDialogHint(it, isError = true) }
                SponsorLinkAction("重置为默认地址") {
                    text = DEFAULT_SPONSOR_SERVER
                    error = null
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val value = normalizeSponsorServer(text)
                    if (!value.startsWith("http://") && !value.startsWith("https://")) {
                        error = "地址需要以 http:// 或 https:// 开头"
                    } else {
                        onConfirm(value)
                    }
                },
                primary = true,
                miuixText = "确定",
            ) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss, miuixText = "取消") { Text("取消") } },
    )
}

/** 类别颜色：色板点选，立即生效；点按「恢复默认颜色」回到该类别默认色。 */
@Composable
internal fun SponsorColorDialog(
    category: SponsorCategory, current: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit,
) {
    AlertDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Color(current)))
                Spacer(Modifier.width(6.dp))
                SponsorDialogTitle(category.title)
            }
        },
        text = {
            Column {
                SponsorDialogHint("选择进度条上该类别圆点的颜色")
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SponsorPalette.forEach { argb ->
                        val selected = argb == current
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.Transparent)
                                .clickable(interactionSource = null, indication = null) { onPick(argb) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .size(if (selected) 26.dp else 22.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb)),
                            )
                        }
                    }
                }
                SponsorLinkAction("恢复默认颜色") { onPick(category.defaultColor) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, miuixText = "取消") { Text("取消") } },
    )
}

private fun sponsorNumberText(value: Float): String =
    if (value == value.toInt().toFloat()) value.toInt().toString() else value.toString()
