package com.aritxonly.bdfun.ui

import com.aritxonly.teakui.icons.AdaptiveTeakUIIcons.Companion.current as teakIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.bdfun.BrandPink
import com.aritxonly.teakui.icons.AppGlyph

@Composable
internal fun LiveSettingsContent(
    qualities: List<Pair<Int, String>>,
    currentQuality: Int,
    showTitle: Boolean = true,
    onSelectQuality: (Int) -> Unit,
) {
    if (showTitle) Text(
        text = "清晰度",
        color = Color.White.copy(alpha = 0.92f),
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()

            .background(Color.White.copy(alpha = 0.055f), RoundedCornerShape(16.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        if (qualities.isEmpty()) {
            Text(
                text = "暂无可用清晰度",
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            )
        }
        qualities.forEach { (qn, name) ->
            val active = qn == currentQuality
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) BrandPink.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable(interactionSource = null, indication = null) {
                        onSelectQuality(qn)
                    }
                    .padding(horizontal = 12.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Text(
                    text = name,
                    color = if (active) BrandPink else Color.White,
                    fontSize = 15.sp,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                if (active) LiveCheckGlyph(BrandPink)
            }
        }
    }
}


@Composable
internal fun LiveCheckGlyph(tint: Color = Color.White) {
    AppGlyph(teakIcons.Ok, tint, size = 15.dp)
}

@Composable
internal fun LiveRoomRender.LivePlaybackOptions(dismiss: () -> Unit) {
    val settings = com.aritxonly.bdfun.feature.settings.presentation.LocalSettingsBindings.current
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LiveOptionButton("弹幕设置", Modifier.weight(1f)) { dismiss(); onOpenDanmakuSettings() }
        LiveOptionButton("重新加载", Modifier.weight(1f)) { dismiss(); onReload() }
    }
    MoreIconSwitchRow("后台播放", settings.backgroundPlay, BrandPink, { BackgroundListenGlyph() }) {
        settings.backgroundPlay = !settings.backgroundPlay
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun LiveOptionButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.08f))
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontSize = 14.sp)
    }
}
