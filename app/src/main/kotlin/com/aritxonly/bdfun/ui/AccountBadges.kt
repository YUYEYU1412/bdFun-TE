package com.aritxonly.bdfun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.BrandPink
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 个人空间和直播聊天共用的粉丝牌。 */
@Composable
internal fun FansMedal(name: String, level: Int, rgb: Int) {
    val tint = if (rgb != 0) Color(0xFF000000L or (rgb.toLong() and 0xFFFFFFL))
        else MiuixTheme.colorScheme.primary
    Box(
        Modifier.clip(com.kyant.shapes.Capsule()).background(tint.copy(alpha = 0.16f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = if (level > 0) "$name Lv.$level" else name,
            color = tint, fontSize = 9.sp, lineHeight = 10.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/** 个人空间与「我的」页共用的大会员胶囊：粉底白字，非会员为灰色。 */
@Composable
internal fun AccountVipBadge(text: String, active: Boolean = true, modifier: Modifier = Modifier) {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (active) BrandPink else colors.onBackground.copy(alpha = 0.10f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = text,
            color = if (active) Color.White else colors.onBackgroundVariant,
            fontSize = 8.5.sp,
            lineHeight = 11.sp,
            maxLines = 1,
        )
    }
}

