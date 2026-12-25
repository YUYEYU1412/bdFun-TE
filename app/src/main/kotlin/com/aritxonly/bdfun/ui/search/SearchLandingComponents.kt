package com.aritxonly.bdfun.ui

import com.aritxonly.teakui.icons.AdaptiveTeakUIIcons.Companion.current as teakIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.teakui.icons.AppGlyph
import com.kyant.shapes.Capsule
import com.aritxonly.teakui.settings.TeakCheckbox
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SearchSuggestGlyph() {
    AppGlyph(teakIcons.Search, MiuixTheme.colorScheme.onBackgroundVariant, size = 16.dp)
}

/** 历史胶囊最多展示的字数，超出部分用省略号。 */
private const val HISTORY_PILL_MAX_CHARS = 7

/**
 * 搜索历史胶囊：对齐 MIUIX / Megurine 搜索历史规格——40dp 高、全圆角、18dp 横向内边距、
 * 15sp 主文字、`surfaceContainerHigh` 底色，直接平铺在页面背景上不再套大卡片。
 *
 * 编辑态下右上角出现和投币「同时点赞」同款的 MIUIX 勾选框，点击胶囊只切换勾选。
 */
@Composable
internal fun HistoryPill(
    word: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    roomy: Boolean = false,
    /** 长按进入编辑；为 null 时不做长按（媒体库搜索不走编辑态）。 */
    onLongClick: (() -> Unit)? = null,
    /** 编辑态是否已经勾选。 */
    selected: Boolean = false,
    /** 是否显示右上角勾选框。 */
    showCheck: Boolean = false,
) {
    val colors = MiuixTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = modifier
            // 整体高度含上方 10dp / 右侧 12dp 的角标溢出空间：TeakParticleFlow 的
            // animateBounds 会按 item bounds 裁剪内容，留出这块后压在胶囊右上 R 角
            // 外沿的勾选框才能完整显示，而胶囊本身的尺寸和视觉位置都不变。
            .height(if (roomy) 54.dp else 50.dp)
            .padding(top = 10.dp, end = 12.dp)
            // 不 clip：勾选框要能压在胶囊右上角外侧；胶囊底色用 shape 直接画。
            .background(colors.surfaceContainerHigh, Capsule())
            .combinedClickable(
                interactionSource = null,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick?.let { longPress ->
                    { haptics.performHapticFeedback(HapticFeedbackType.LongPress); longPress() }
                },
            )
            .padding(
                start = if (roomy) 20.dp else 18.dp,
                // 勾选不参与布局：胶囊在编辑前后保持完全相同的尺寸。
                end = if (roomy) 20.dp else 18.dp,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = historyPillText(word),
            color = colors.onSurface,
            fontSize = if (roomy) 16.sp else 15.sp,
            maxLines = 1,
            softWrap = false,
        )
        if (showCheck) {
            // matchParentSize 叠一层角标：Checkbox 内部固定 26.dp，直接放在 Box 里会参与
            // 胶囊宽度测量、把胶囊额外撑宽一块；放进 matchParentSize 的覆盖层后，
            // 编辑前后胶囊尺寸完全一致，勾选框仍落在原本胶囊右上 R 角的位置。
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.TopEnd) {
                TeakCheckbox(
                    state = if (selected) ToggleableState.On else ToggleableState.Off,
                    onClick = null,
                    // 勾选圆心压在胶囊右上 R 角外沿，上半圆落在页面背景上；
                    // 0.10f 太淡会和背景融在一起显得「只显示半边」，提到 0.22f 让整个圆都清楚。
                    uncheckedBackground = colors.onBackground.copy(alpha = 0.22f),
                    modifier = Modifier
                        // Miuix 的 Checkbox 内部用 requiredSize(26.dp) 固定了尺寸，外层 size 不生效；
                        // 0.5 倍缩到 13dp，offset 保持与原版一致，压在胶囊右上圆角起弧处。
                        .offset(x = 17.dp, y = (-10.5).dp)
                        .scale(0.5f),
                )
            }
        }
    }
}

/** 按 code point 截断，避免把 emoji 之类的代理对拆成半个字。 */
internal fun historyPillText(word: String, maxChars: Int = HISTORY_PILL_MAX_CHARS): String {
    if (word.codePointCount(0, word.length) <= maxChars) return word
    return word.take(word.offsetByCodePoints(0, maxChars)) + "…"
}

@Composable
internal fun SectionHeader(
    title: String,
    action: String?,
    onAction: (() -> Unit)?,
    /** 第一颗右侧按钮是否危险色（搜索记录的「删除」）。 */
    actionDanger: Boolean = false,
    /** 第二颗右侧按钮（编辑态的「取消」）；为空时只有 [action] 一颗。 */
    primaryAction: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    /** 非编辑态的「清空」用 MIUIX Symbol.Delete 图标，编辑态仍用文字按钮。 */
    clearIcon: Boolean = false,
    /** 标题下方留白；搜索记录首行自带 10dp 角标溢出空间，这里减掉以维持原间距。 */
    bottomPadding: androidx.compose.ui.unit.Dp = 12.dp,
) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(
                start = if (com.aritxonly.teakui.theme.TeakUiStyle.isClassic) 16.dp else 0.dp,
                end = if (com.aritxonly.teakui.theme.TeakUiStyle.isClassic) 16.dp else 0.dp,
                bottom = bottomPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = colors.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.weight(1f))
        if (action != null && onAction != null) {
            if (clearIcon) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                    contentDescription = action,
                    tint = colors.onSurfaceVariantSummary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(interactionSource = null, indication = null, onClick = onAction)
                        .padding(8.dp)
                        .size(20.dp),
                )
            } else {
                Text(
                    text = action,
                    color = if (actionDanger) Color(0xFFE5484D) else colors.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(interactionSource = null, indication = null, onClick = onAction)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
        if (primaryAction != null && onPrimaryAction != null) {
            Spacer(Modifier.width(4.dp))
            Text(
                text = primaryAction,
                color = colors.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(interactionSource = null, indication = null, onClick = onPrimaryAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

/** 热搜 / 搜索发现的两列网格单元：一行一个词条，两个字列等宽。 */
@Composable
internal fun HotWordCell(
    word: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** 词条后面的小标（B 站下发的透明 PNG，例如「独家」）；空串表示没有。 */
    badgeIcon: String = "",
) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = modifier
            // 按压水波纹也按全 App 的平滑圆角裁，不用普通圆角。
            .clip(ContinuousCornerShape(12.dp))
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = word,
            color = colors.onSurface,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (badgeIcon.isNotBlank()) {
            // 认识的小标直接本地画（省一次图片请求，边缘也更清楚）；不认识的仍走图片兜底。
            val badge = hotBadgeFor(badgeIcon)
            if (badge != null) {
                HotBadgeChip(badge)
            } else {
                coil.compose.AsyncImage(
                    model = rememberImageRequest(
                        com.aritxonly.bdfun.core.common.biliImageUrl(badgeIcon),
                        crossfade = false,
                    ),
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .height(15.dp)
                        .widthIn(max = 44.dp),
                )
            }
        }
    }
}

/**
 * 热搜词条后面的小标。
 *
 * B 站下发的是一张 42×42（「独家」是 72×42）的 PNG：底色 + 白色单字。
 * 常见就这几枚且文件名固定，所以按文件名认出来本地画，不再为每个词条拉一张图。
 */
private data class HotBadge(val label: String, val color: Color, val wide: Boolean = false)

private fun hotBadgeFor(iconUrl: String): HotBadge? {
    val file = iconUrl.substringBefore('?').substringAfterLast('/').substringBeforeLast('.').lowercase()
    return when (file) {
        "lrx9rnko24" -> HotBadge("热", Color(0xFFF75858))
        "uf7b1wvkt2" -> HotBadge("新", Color(0xFFFFAF28))
        "eeuqbmwao9" -> HotBadge("梗", Color(0xFFFF6897))
        "obqyphmtcv" -> HotBadge("独家", Color(0xFFFF6897), wide = true)
        else -> null
    }
}

@Composable
private fun HotBadgeChip(badge: HotBadge) {
    Box(
        modifier = Modifier
            .padding(start = 4.dp)
            .height(15.dp)
            .widthIn(min = 15.dp)
            // 跟全 App 一致用连续曲率圆角（squircle），不是普通圆角。
            .clip(ContinuousCornerShape(3.dp))
            .background(badge.color)
            .padding(horizontal = if (badge.wide) 3.dp else 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = badge.label,
            color = Color.White,
            fontSize = 9.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
