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
