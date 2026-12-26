package com.aritxonly.bdfun.ui

data class HalfMoreState(
    val speed: Float,
    val autoPlayNext: Boolean,
    val loopMode: Int,
    val mirror: Boolean,
    val backgroundPlay: Boolean,
    val subtitlesOn: Boolean,
    val sleepAtMs: Long,
    val danmakuTrend: Boolean = false,
    /** 超分辨率档位：0 关闭 / 1 效率 / 2 画质（与设置页「超分辨率」同一个设置）。 */
    val superResolutionMode: Int = 0,
)

data class HalfMoreQuickActions(
    val onDislike: () -> Unit,
    val onWatchLater: () -> Unit,
    val onPictureInPicture: () -> Unit,
    val onCast: () -> Unit,
    val onCache: () -> Unit,
)

data class HalfMoreSettingsActions(
    val onSpeed: (Float) -> Unit,
    val onAutoPlayNext: () -> Unit,
    val onLoopMode: (Int) -> Unit,
    val onMirror: () -> Unit,
    val onBackgroundPlay: () -> Unit,
    val onSubtitlesToggle: () -> Unit,
    /** 关闭「更多」并打开独立的弹幕设置 sheet。 */
    val onDanmakuSettings: () -> Unit,
    /** 关闭「更多」并打开 CDN 设置：只有这一刻才允许测速。 */
    val onCdnSettings: () -> Unit = {},
    val onSleepAt: (Long) -> Unit,
    /** 高能进度条开关：与设置页「弹幕 → 高能进度条」是同一个持久化设置。 */
    val onDanmakuTrend: () -> Unit = {},
    /** 超分辨率档位切换（0/1/2）：与设置页「超分辨率」同一个持久化设置。 */
    val onSuperResolutionMode: (Int) -> Unit = {},
)
