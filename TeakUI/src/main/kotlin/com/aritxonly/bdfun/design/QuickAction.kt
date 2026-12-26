package com.aritxonly.bdfun.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/**
 * 公共快捷入口（我的页常用功能 / 全屏「更多」面板）：圆角方块图标 + 一行文案 + 按压缩放。
 * 尺寸、底色与文字色由调用方传入，布局与按压反馈只有这一份实现。
 */
@Composable
fun TeakQuickAction(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    boxSize: Dp = 34.dp,
    boxShape: Shape = RoundedCornerShape(TeakRadius.md),
    boxColor: Color = Color.Transparent,
    glyphSize: Dp = 26.dp,
    labelColor: Color = LocalContentColor.current,
    labelSize: TextUnit = TeakTextSize.footnote,
    glyph: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.teakPressable(onClick = onClick).padding(horizontal = 2.dp, vertical = 2.dp),
    ) {
        Box(
            modifier = Modifier.size(boxSize).clip(boxShape).background(boxColor),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(glyphSize), contentAlignment = Alignment.Center) { glyph() }
        }
        Spacer(Modifier.height(TeakSpacing.xs + 1.dp))
        Text(text = label, color = labelColor, fontSize = labelSize, maxLines = 1)
    }
}
