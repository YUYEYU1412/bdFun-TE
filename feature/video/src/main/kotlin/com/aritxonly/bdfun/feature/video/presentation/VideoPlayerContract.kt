package com.aritxonly.bdfun.ui

import com.aritxonly.bdfun.core.model.video.*

data class VideoMediaInput(
    val bvid: String, val info: PlayInfo?, val quality: Quality?, val autoQuality: Boolean,
    val cover: String, val title: String, val author: String, val danmaku: List<DanmakuItem>,
    /** [danmaku] 的归属 cid；渲染层只接受与当前播放 cid 一致的列表。 */
    val danmakuCid: Long = 0L,
    /** 可缓存的总集数（多 P / 合集单集）；≤1 时不显示“缓存全部”。 */
    val cacheEpisodeCount: Int = 0,
    val detail: VideoDetail? = null,
)
data class VideoPlayerPresentation(
    val fullscreenInfo: FullscreenPlayerInfo, val fullscreen: Boolean,
    val resumePositionMs: Long, val immersiveStatusBar: Boolean, val pictureInPicture: Boolean,
    val autoFullscreen: Boolean = false, val autoExitFullscreen: Boolean = false,
    val related: List<VideoItem> = emptyList(),
    /** 半屏（非全屏/非小窗）播放：窗口高度会随上滑收起逐帧变化，视频表面固定解码缓冲。 */
    val fixedVideoSurface: Boolean = false,
)
class VideoTransportActions(
    val onPlayStateChanged: (Boolean) -> Unit, val onPageSelected: (VideoPage) -> Unit,
    val onSubtitleSelected: (SubtitleTrack?) -> Unit, val onQualitySelected: (Int) -> Unit,
    val onCacheVideo: (Quality) -> Unit,
    /** 选集缓存：一次把当前视频的全部分 P / 合集单集加入队列。 */
    val onCacheAll: (Quality) -> Unit = {},
    val onRetrySubtitles: () -> Unit = {},
)
class VideoInteractionActions(
    val onLikeClick: () -> Unit, val onDislikeClick: () -> Unit, val onCommentClick: () -> Unit,
    val onShareClick: () -> Unit, val onOpenSpaceClick: () -> Unit,
    /** 番剧/影视追番（追剧）按钮：与关注 UP 主分开。 */
    val onToggleSeasonFollow: () -> Unit = {},
    val onCommandFollow: () -> Unit = {}, val onCommandCoin: () -> Unit = {}, val onCommandFavorite: () -> Unit = {},
    val onToggleFolder: (Long) -> Unit, val onRequestFavorites: () -> Unit, val onAddWatchLater: () -> Unit,
)
class VideoNavigationActions(
    val onToggleFullscreen: () -> Unit, val onBackClick: () -> Unit, val onHomeClick: () -> Unit,
    val onRelatedClick: (VideoItem) -> Boolean = { false },
    val onAuthorClick: () -> Unit = {},
    val onEnterFullscreen: () -> Unit = {},
    val onExitFullscreen: () -> Unit = {},
)
class VideoPlayerActions(
    val transport: VideoTransportActions, val interaction: VideoInteractionActions, val navigation: VideoNavigationActions,
)
