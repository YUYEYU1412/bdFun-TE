package com.aritxonly.bdfun.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.aritxonly.bdfun.core.model.video.VideoDetail
import com.aritxonly.bdfun.core.model.video.VideoEpisode

class PortraitMode(
    val bottomLift: Boolean,
    val search: () -> Unit,
    /** 普通视频页（详情页点「竖屏」进入）保留当前页直连输出；竖屏信息流入口仍走图层合成。 */
    val enteredFromDetail: Boolean = true,
) {
    var directExit: (() -> Unit)? = null
    var showEntry by mutableStateOf(true)
    var foreground: PortraitPlaybackSlot? = null
    var selected: PortraitPreparedVideo? = null
    val prepared = androidx.compose.runtime.mutableStateMapOf<String, PortraitPreparedVideo>()
    val residents = mutableMapOf<String, PortraitPlaybackSlot>()
    var manualPause by mutableStateOf(false)
    var detailTab by mutableStateOf<Int?>(null)
    var active by mutableStateOf(false)
    var bufferReady by mutableStateOf(false)
    var failedVideo by mutableStateOf<String?>(null)
    var consecutiveFailures = 0
    var blocked by mutableStateOf(false)
    /** 竖屏模式的画面上长按加速；由播放器布局写入，退出竖屏时清理。 */
    var boostActions: StoryBoostActions? = null
    /** 番剧/影视竖屏模式：本季正片剧集（UGC 为空，竖屏走信息流上下滑）。 */
    var pgcEpisodes by mutableStateOf<List<VideoEpisode>>(emptyList())
    /** 当前详情是否番剧/影视；null 表示详情还没回来（此时按路由判断）。 */
    var pgcContent: Boolean? by mutableStateOf(null)
    var pgcCurrentCid by mutableStateOf(0L)
    var pgcCurrentBvid by mutableStateOf("")
    /** 上下滑切换剧集的入口（由详情页注入）。 */
    var onSelectPgcEpisode: ((VideoEpisode) -> Unit)? = null
    /** 番剧/影视竖屏：按 cid 缓存的详情（当前集 + 预取的相邻集），滑动预览页直接画完整界面。 */
    val pgcPreviewDetails = androidx.compose.runtime.mutableStateMapOf<Long, VideoDetail>()
    /** 番剧竖屏预览页用：当前 UP 主的粉丝/投稿数与在线文案（同一季各集共用），保证预览和真实页一致。 */
    var pgcAuthorFollowers by mutableStateOf(0L)
    var pgcAuthorVideos by mutableStateOf(0L)
    var pgcOnlineText by mutableStateOf("")
}

val LocalPortraitSheetHeight = androidx.compose.runtime.compositionLocalOf { 0f }
val LocalPortraitMode = staticCompositionLocalOf<PortraitMode?> { null }
internal val LocalPortraitActions = staticCompositionLocalOf<VideoPlayerActions?> { null }
