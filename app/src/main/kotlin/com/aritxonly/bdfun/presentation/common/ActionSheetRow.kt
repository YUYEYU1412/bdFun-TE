package com.aritxonly.bdfun.ui


import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ActionSheetRow(label: String, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    // 与全 App 其余点击项一致：不要 Material 水波纹，只保留轻触感。
    val tapFeedback = com.aritxonly.teakui.theme.rememberTeakTapFeedback()
    Row(
        Modifier.fillMaxWidth()
            .clickable(interactionSource = null, indication = null, enabled = enabled) {
                tapFeedback()
                onClick()
            }
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(24.dp), tint = colors.onSurfaceContainer)
            Spacer(Modifier.width(14.dp))
        }
        Text(label, color = if (enabled) colors.onSurfaceContainer else colors.onBackgroundVariant, fontSize = 16.sp)
    }
}
