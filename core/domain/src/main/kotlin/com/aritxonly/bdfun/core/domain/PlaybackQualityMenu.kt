package com.aritxonly.bdfun.core.domain

import com.aritxonly.bdfun.core.model.video.PlayInfo

data class PlaybackQualityOption(val id: Int, val label: String, val vipLocked: Boolean = false)

private val vipQualityIds = setOf(100, 112, 116, 120, 125, 126, 127)
/** 会员锁定占位里属于 HDR / 杜比视界的档位：超分辨率开启时不提供。 */
private val hdrLockedIds = setOf(125, 126)

fun playbackQualityMenu(info: PlayInfo?, viewerVip: Boolean, superResolution: Boolean = false): List<PlaybackQualityOption> {
    if (info == null) return emptyList()
    // 超分辨率开启时只列 SDR 档位：Media3 视频效果管线不能在同一播放器里切换 HDR / SDR 输入。
    val qualities = if (superResolution) info.qualities.filterNot(::isHdrOrDolbyQuality) else info.qualities
    val available = qualities.map { PlaybackQualityOption(it.id, it.label) }
    val visible = available.filter { it.id >= 64 }.ifEmpty { available }
    if (viewerVip) return visible

    val availableIds = available.mapTo(HashSet()) { it.id }
    val locked = info.supportedQualities.mapNotNull { (id, label) ->
        if (superResolution && id in hdrLockedIds) null
        else if (id in vipQualityIds && id !in availableIds) PlaybackQualityOption(id, label, vipLocked = true)
        else null
    }
    return (visible + locked).sortedByDescending { it.id }
}
