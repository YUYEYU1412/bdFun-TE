package com.aritxonly.bdfun.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.aritxonly.bdfun.core.model.video.Quality
import com.aritxonly.bdfun.core.model.video.VideoDetail
import com.aritxonly.bdfun.core.model.video.VideoItem

/**
 * 判断竖屏视频用的画面宽高比（宽/高）。
 *
 * 按可信度依次取：当前清晰度（播放源已返回）→ 详情接口的 dimension → 入口快照带入的 dimension。
 * 入口快照在进入详情页的第一帧就可用，避免竖屏视频先按 16:9 排成横屏、加载完才跳成竖屏。
 */
fun resolveVideoAspectRatio(quality: Quality?, detail: VideoDetail?, video: VideoItem?): Float? {
    quality?.let { aspectRatioOf(it.width, it.height) }?.let { return it }
    detail?.let { aspectRatioOf(it.videoWidth, it.videoHeight) }?.let { return it }
    video?.let { aspectRatioOf(it.videoWidth, it.videoHeight) }?.let { return it }
    return null
}

/** 与半屏窗口判断竖屏视频的区间保持一致（正方形仍按横屏处理）。 */
fun isPortraitAspectRatio(aspectRatio: Float?): Boolean =
    aspectRatio != null && aspectRatio in 0.05f..0.999f

internal fun aspectRatioOf(width: Int, height: Int): Float? =
    if (width > 0 && height > 0) width.toFloat() / height.toFloat() else null

/**
 * 切集/换源瞬间播放源还没回来，宽高比会短暂读不到；记住本视频/本季最近一次有效比例，
 * 避免竖屏视频判定在全屏展开与收起之间来回翻转、导致播放器高度（底部信息区）上下抽动。
 *
 * 番剧的详情接口 dimension 有时和真实流相反（横屏番剧标成竖屏、竖屏番剧标成横屏），
 * 所以优先用播放源（清晰度）给出的真实比例，切集空档沿用上一次真实流比例，详情元数据只作首帧兜底。
 */
@Composable
fun rememberStableVideoAspectRatio(
    quality: Quality?, detail: VideoDetail?, video: VideoItem?, key: Any?,
): Float? {
    val streamRatio = quality?.let { aspectRatioOf(it.width, it.height) }
    val resolved = resolveVideoAspectRatio(quality, detail, video)
    val lastStream = remember(key) { mutableStateOf(streamRatio) }
    val last = remember(key) { mutableStateOf(resolved) }
    SideEffect {
        if (streamRatio != null && lastStream.value != streamRatio) lastStream.value = streamRatio
        if (resolved != null && last.value != resolved) last.value = resolved
    }
    return streamRatio ?: lastStream.value ?: resolved ?: last.value
}
