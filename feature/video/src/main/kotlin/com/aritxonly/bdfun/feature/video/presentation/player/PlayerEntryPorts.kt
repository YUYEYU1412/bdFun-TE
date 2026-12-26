package com.aritxonly.bdfun.ui

import androidx.compose.runtime.Composable
import com.aritxonly.bdfun.core.application.ForegroundPlaybackAttachment
import com.aritxonly.bdfun.core.domain.PlaybackProgressRepository
import com.aritxonly.bdfun.feature.video.presentation.VideoPlaybackPlatform

class PlayerEngineSettings(
    val backgroundPlay: () -> Boolean,
    val continueAfterVideoExit: () -> Boolean,
    val boostDefaultSpeed: () -> Float, val autoPlay: () -> Boolean,
    val resumePlayback: () -> Boolean, val autoPlayNextChanged: (Boolean) -> Unit,
    val loopModeChanged: (Int) -> Unit,
)
class PlayerEnginePorts(
    val page: PlayerPageHost, val background: ForegroundPlaybackAttachment,
    val progress: PlaybackProgressRepository, val exit: PlayerExitHooks,
    val diagnostics: PlayerDiagnostics, val settings: PlayerEngineSettings,
)

/** 高能进度条的数据入口与开关：关闭时不请求也不画曲线。 */
class PlayerDanmakuTrendPorts(
    val holder: () -> com.aritxonly.bdfun.feature.video.application.DanmakuTrendStateHolder,
    val enabled: () -> Boolean,
)

/** 空降助手：设置快照（全局模式 + 类别处理方式 + 最短时长 + 服务器）与跳过上报端口。 */
class PlayerSponsorBlockPorts(
    val config: () -> com.aritxonly.bdfun.core.domain.SponsorBlockConfig,
    val repository: com.aritxonly.bdfun.core.domain.SponsorBlockRepository,
)

/** 原remember初始化键和读取时机由入口保留，app只提供既有平台和设置接线。 */
class PlayerEntryPorts(
    val createPlayback: () -> VideoPlaybackPlatform,
    val tracking: () -> com.aritxonly.bdfun.feature.video.application.PlaybackTrackingStateHolder,
    val danmakuTrend: PlayerDanmakuTrendPorts,
    val defaultSpeed: () -> Float, val autoPlayNext: () -> Boolean,
    /** 上次的循环播放模式：新视频/新页面沿用，不再回到「不循环」。 */
    val loopMode: () -> Int,
    val sponsorBlock: PlayerSponsorBlockPorts, val danmakuOn: () -> Boolean,
    val bluetoothLatency: @Composable () -> Int,
    val engine: PlayerEnginePorts,
    val render: @Composable (VideoPlaybackPlatform, VideoMediaInput, VideoPlayerPresentation, VideoPlayerActions, VideoPlayerUiStateHolder) -> PlayerRenderPorts,
    val queue: kotlinx.coroutines.flow.StateFlow<com.aritxonly.bdfun.core.application.PlaybackQueueState>,
)
