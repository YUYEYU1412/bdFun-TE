@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.aritxonly.bdfun.infra.playback

import com.aritxonly.bdfun.core.model.video.SuperResolutionMode
import com.aritxonly.bdfun.infra.playback.enhance.superResolutionEffects

/**
 * 播放中切换超分辨率档位。
 *
 * Media3 只在创建播放器时已经调用过 `setVideoEffects`（即创建时开着超分辨率）才会建立视频效果管线，
 * 此时运行中再改效果列表可以实时生效（包括改回关闭）。
 * 创建时是关闭的话不会建立管线，返回 false，界面据此提示「重新进入视频后生效」。
 */
fun Media3PlaybackController.setSuperResolutionMode(mode: Int): Boolean {
    if (!superResolutionLiveSwitchable) return false
    player.setVideoEffects(superResolutionEffects(SuperResolutionMode.fromLevel(mode)))
    return true
}

/**
 * 退出页面时释放播放器。
 *
 * 开着超分时播放器挂着 Media3 的 GL 效果管线，`player.release()` 会同步等 GL 线程收尾，
 * 卡住主线程（表现就是退出视频页必卡一下）。这里先停播，把真正的释放延后到退出转场结束之后；
 * 没开超分没有这条管线，照旧立即释放。
 */
internal fun releasePlaybackPlayer(player: androidx.media3.exoplayer.ExoPlayer, superResolution: Boolean) {
    if (!superResolution) {
        player.release()
        return
    }
    player.pause()
    player.playWhenReady = false
    android.os.Handler(player.applicationLooper).postDelayed({ runCatching { player.release() } }, 350L)
}
