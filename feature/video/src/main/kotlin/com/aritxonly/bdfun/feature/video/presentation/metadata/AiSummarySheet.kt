package com.aritxonly.bdfun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.core.model.video.AiConclusion
import com.aritxonly.bdfun.core.model.video.AiOutlineSection
import com.aritxonly.bdfun.feature.video.application.AiConclusionUiState
import com.aritxonly.teakui.chrome.TeakLoadingIndicator
import com.aritxonly.teakui.icons.AppGlyph
import com.aritxonly.teakui.icons.TeakIcons
import com.aritxonly.teakui.icons.lucide.BrainCircuit
import com.aritxonly.teakui.modal.TeakActionSheet
import com.kyant.shapes.Capsule
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 视频详情页简介行里的「AI 总结」入口胶囊。 */
@Composable
fun AiSummaryEntryButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MiuixTheme.colorScheme
    val tapFeedback = com.aritxonly.teakui.theme.rememberTeakTapFeedback()
    Row(
        modifier = modifier
            .height(24.dp)
            .clip(Capsule())
            .background(colors.surfaceContainerHigh)
            .clickable(interactionSource = null, indication = null) { tapFeedback(); onClick() }
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppGlyph(TeakIcons.BrainCircuit, colors.primary, size = 13.dp)
        Spacer(Modifier.width(4.dp))
        Text("AI 总结", color = colors.primary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}

/** AI 总结底部面板：总览 + 章节要点；时间戳可点按跳到对应播放进度。 */
@Composable
fun AiSummarySheet(
    state: AiConclusionUiState, onDismiss: () -> Unit, onRetry: () -> Unit, onSeek: (Int) -> Unit, maxBodyHeight: Dp?,
) {
    TeakActionSheet(visible = true, onDismiss = onDismiss, title = "AI 总结", maxBodyHeight = maxBodyHeight) {
        when (state) {
            AiConclusionUiState.Idle, is AiConclusionUiState.Loading -> AiSummaryLoading()
            is AiConclusionUiState.Failed -> AiSummaryFailed(state.message, onRetry)
            is AiConclusionUiState.Ready -> AiSummaryContent(state.conclusion, onSeek)
        }
    }
}

@Composable
private fun AiSummaryLoading() {
    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
        TeakLoadingIndicator(label = "正在获取 AI 总结…")
    }
}

@Composable
private fun AiSummaryFailed(message: String, onRetry: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(message, color = colors.onBackgroundVariant, fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        Text(
            text = "重试",
            color = colors.primary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(Capsule())
                .background(colors.surfaceContainerHigh)
                .clickable(interactionSource = null, indication = null, onClick = onRetry)
                .padding(horizontal = 18.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun AiSummaryContent(conclusion: AiConclusion, onSeek: (Int) -> Unit) {
    val colors = MiuixTheme.colorScheme
    SelectionContainer {
        Column(Modifier.fillMaxWidth()) {
            if (conclusion.summary.isNotBlank()) {
                Text(conclusion.summary, color = colors.onSurface, fontSize = 15.sp, lineHeight = 23.sp)
            }
            if (conclusion.outline.isNotEmpty()) {
                if (conclusion.summary.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.onBackgroundVariant.copy(alpha = 0.12f)))
                    Spacer(Modifier.height(14.dp))
                }
                conclusion.outline.forEachIndexed { index, section ->
                    if (index > 0) Spacer(Modifier.height(14.dp))
                    AiOutlineSectionBlock(section, onSeek)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("内容由 AI 生成，仅供参考", color = colors.onBackgroundVariant, fontSize = 11.sp)
        }
    }
}

@Composable
private fun AiOutlineSectionBlock(section: AiOutlineSection, onSeek: (Int) -> Unit) {
    val colors = MiuixTheme.colorScheme
    if (section.title.isNotBlank()) {
        Text(section.title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
        Spacer(Modifier.height(6.dp))
    }
    section.points.forEachIndexed { index, point ->
        if (index > 0) Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(
                text = formatAiTimestamp(point.timestampSec),
                color = colors.primary,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                modifier = Modifier
                    .clip(Capsule())
                    .clickable(interactionSource = null, indication = null) { onSeek(point.timestampSec) },
            )
            Spacer(Modifier.width(8.dp))
            Text(point.content, color = colors.onSurface, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.weight(1f))
        }
    }
}

internal fun formatAiTimestamp(totalSec: Int): String {
    val sec = totalSec.coerceAtLeast(0)
    return "%d:%02d".format(sec / 60, sec % 60)
}
