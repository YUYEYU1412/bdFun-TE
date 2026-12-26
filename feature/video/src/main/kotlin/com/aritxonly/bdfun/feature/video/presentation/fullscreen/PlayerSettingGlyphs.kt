package com.aritxonly.bdfun.ui

import com.aritxonly.teakui.icons.AdaptiveTeakUIIcons.Companion.current as teakIcons
import com.aritxonly.teakui.icons.TeakIcons
import com.aritxonly.teakui.icons.lucide.Cast
import com.aritxonly.teakui.icons.lucide.ChartSpline
import com.aritxonly.teakui.icons.lucide.CircleGauge
import com.aritxonly.teakui.icons.lucide.Globe
import com.aritxonly.teakui.icons.lucide.ImageUpscale
import com.aritxonly.teakui.icons.lucide.PictureInPicture2
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aritxonly.teakui.icons.AppGlyph

/** 播放器设置行的小图标，统一 22dp 线性风格。 */

@Composable
fun AutoPlayNextGlyph(tint: Color = Color.White) {
    AppGlyph(teakIcons.drawables.CircleFadingPlay, tint, size = 22.dp)
}

@Composable
fun LoopGlyph(tint: Color = Color.White) {
    AppGlyph(teakIcons.drawables.Repeat2, tint, size = 22.dp)
}

@Composable
fun MirrorGlyph(tint: Color = Color.White) {
    AppGlyph(teakIcons.drawables.MirrorRectangular, tint, size = 22.dp)
}

/** 高能进度条：折线图图标，与进度条上方的弹幕密度曲线同义。 */
@Composable
fun DanmakuTrendGlyph(tint: Color = Color.White) {
    AppGlyph(TeakIcons.ChartSpline, tint, size = 22.dp)
}

/** 超分辨率：Lucide 的 ImageUpscale（图片放大）图标，和设置页「超分辨率」同义。 */
@Composable
fun SuperResolutionGlyph(tint: Color = Color.White) {
    AppGlyph(TeakIcons.ImageUpscale, tint, size = 22.dp)
}

@Composable
fun BackgroundListenGlyph(tint: Color = Color.White) {
    AppGlyph(teakIcons.drawables.BookHeadphonesFilled, tint, size = 22.dp)
}

@Composable
internal fun ResizeGlyph(tint: Color = Color.White) {
    AppGlyph(teakIcons.ExpandMore, tint, size = 22.dp)
}

@Composable
internal fun ColorAssistGlyph(tint: Color = Color.White) {
    AppGlyph(teakIcons.drawables.CirclePile, tint, size = 22.dp)
}

@Composable
fun SpeedGlyph(tint: Color = Color.White) {
    AppGlyph(TeakIcons.CircleGauge, tint, size = 22.dp)
}

@Composable
fun TimerGlyph(tint: Color = Color.White) {
    AppGlyph(teakIcons.drawables.Timer, tint, size = 22.dp)
}

@Composable
fun SubtitleGlyph(tint: Color = Color.White) {
    AppGlyph(teakIcons.drawables.Captions, tint, size = 22.dp)
}

@Composable
fun DanmakuSettingGlyph(tint: Color = Color.White) {
    AppGlyph(teakIcons.Tune, tint, size = 22.dp)
}

/** CDN 设置入口：节点线路语义，用地球网络图标，不再和播放速度共用仪表盘。 */
@Composable
fun CdnSettingGlyph(tint: Color = Color.White) {
    AppGlyph(TeakIcons.Globe, tint, size = 22.dp)
}

@Composable
fun DislikeGlyph(tint: Color = Color.White, sizeDp: androidx.compose.ui.unit.Dp = 24.dp) {
    AppGlyph(teakIcons.drawables.FaceSlightlyFrowning, tint, size = sizeDp)
}

@Composable
fun PipGlyphSmall(tint: Color = Color.White, sizeDp: androidx.compose.ui.unit.Dp = 24.dp) {
    AppGlyph(TeakIcons.PictureInPicture2, tint, size = sizeDp)
}

@Composable
fun CastGlyphSmall(tint: Color = Color.White, sizeDp: androidx.compose.ui.unit.Dp = 24.dp) {
    AppGlyph(TeakIcons.Cast, tint, size = sizeDp)
}
