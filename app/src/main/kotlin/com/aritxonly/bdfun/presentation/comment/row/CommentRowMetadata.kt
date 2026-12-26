package com.aritxonly.bdfun.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.core.model.comment.CommentItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun androidx.compose.foundation.layout.RowScope.CommentRowMetadata(item: CommentItem) {
    val colors = MiuixTheme.colorScheme
    Text(
        text = formatDate(item.ctime),
        color = colors.onBackgroundVariant,
        fontSize = 11.sp,
    )
    if (item.ipLocation.isNotBlank() && com.aritxonly.bdfun.feature.settings.presentation.LocalSettingsBindings.current.showIpLocation) {
        Spacer(Modifier.width(6.dp))
        Text(
            text = "IP：${item.ipLocation.removePrefix("IP属地：").removePrefix("IP属地:").removePrefix("IP：").removePrefix("IP:").trim()}",
            color = colors.onBackgroundVariant,
            fontSize = 11.sp,
        )
    }
}
