package com.aritxonly.bdfun.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.teakui.icons.AppGlyph
import com.aritxonly.teakui.icons.AdaptiveTeakUIIcons.Companion.current as teakIcons
import com.kyant.shapes.Capsule

/** 关注胶囊：「关注 ↔ 已关注」切换时宽度随内容平滑伸缩，加号图标淡入淡出。 */
@Composable
fun FollowChip(followed: Boolean, surface: Color, accent: Color, secondary: Color,
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    label: String = if (followed) "已关注" else "关注", showIcon: Boolean = !followed,
) {
    Row(modifier.clip(Capsule()).background(if (followed) surface else accent)
        .animateContentSize(animationSpec = Motion.spring<androidx.compose.ui.unit.IntSize>(dampingRatio = 0.86f, stiffness = 380f))
        .clickable(interactionSource = null, indication = null, enabled = enabled, onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        AnimatedVisibility(
            visible = showIcon,
            enter = fadeIn(Motion.tween(Motion.QuickMs)) + expandHorizontally(Motion.tween(Motion.QuickMs)),
            exit = fadeOut(Motion.tween(Motion.QuickMs)) + shrinkHorizontally(Motion.tween(Motion.QuickMs)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppGlyph(teakIcons.Add, Color.White, size = 12.dp)
                Spacer(Modifier.width(3.dp))
            }
        }
        Text(label, color = if (followed) secondary else Color.White, fontSize = 12.sp)
    }
}
