package com.aritxonly.bdfun.ui

import com.aritxonly.teakui.icons.AdaptiveTeakUIIcons.Companion.current as teakIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.feature.mine.application.*
import com.aritxonly.teakui.icons.ResourceGlyph
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val MineBlue = Color(0xFF3C9BD9)

@Composable
internal fun MineQuickActions(cardShape: androidx.compose.ui.graphics.Shape, navigation: MineNavigation) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surfaceContainer)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MineQuickAction("离线缓存", Modifier.weight(1f), colors.onBackground, navigation.onOpenCache) {
            androidx.compose.material3.Icon(teakIcons.Download, null, Modifier.size(26.dp), tint = MineBlue)
        }
        MineQuickAction("历史记录", Modifier.weight(1f), colors.onBackground, navigation.onOpenHistory) {
            androidx.compose.material3.Icon(teakIcons.Recent, null, Modifier.size(26.dp), tint = MineBlue)
        }
        MineQuickAction("我的收藏", Modifier.weight(1f), colors.onBackground, { navigation.onOpenLibrary(0L) }) {
            ResourceGlyph(res = TeakIcon.Star, tint = MineBlue, size = 26.dp)
        }
        MineQuickAction("稍后再看", Modifier.weight(1f), colors.onBackground, navigation.onOpenWatchLater) {
            androidx.compose.material3.Icon(teakIcons.SearchDevice, null, Modifier.size(26.dp), tint = MineBlue)
        }
    }
}

@Composable
internal fun StatCell(label: String, value: Long, modifier: Modifier = Modifier) {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = formatCount(value),
            color = colors.onBackground,
            fontSize = 20.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(text = label, color = colors.onBackgroundVariant, fontSize = 11.sp)
    }
}

/** 我的页快捷入口：与全屏「更多」面板共用 [com.aritxonly.bdfun.design.TeakQuickAction] 的布局与按压反馈。 */
@Composable
private fun MineQuickAction(
    label: String,
    modifier: Modifier = Modifier,
    labelColor: Color,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) = com.aritxonly.bdfun.design.TeakQuickAction(
    label = label,
    modifier = modifier,
    onClick = onClick,
    boxSize = 30.dp,
    boxShape = androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
    glyphSize = 26.dp,
    labelColor = labelColor,
) { icon() }


