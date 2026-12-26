package com.aritxonly.bdfun.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.aritxonly.bdfun.core.domain.SponsorSegmentAction
import com.aritxonly.bdfun.core.domain.SponsorSkipAction
import com.aritxonly.bdfun.core.domain.activeSponsorSegment
import com.aritxonly.bdfun.core.domain.sponsorSkipAction
import com.aritxonly.bdfun.core.domain.sponsorVisibleSegments
import com.aritxonly.bdfun.core.model.video.SponsorCategory
import com.aritxonly.bdfun.core.model.video.SponsorSegment
import com.aritxonly.bdfun.feature.video.application.PlaybackTrackingStateHolder
import kotlinx.coroutines.launch

/** [prompt] 用于右下角提示条，[autoSkip] 用于进入片段后直接跳转；两者互斥。 */
data class PlayerSponsorPresentation(
    val segments: List<SponsorSegment>,
    val prompt: SponsorSegment?,
    val autoSkip: SponsorSegment?,
    /** 手动跳过：跳到片段结尾、关闭提示，并按设置提示与上报。 */
    val skip: (SponsorSegment) -> Unit,
    /** 自动跳过完成后调用：记录「跳过一次」、按设置提示与上报。 */
    val onAutoSkipped: (SponsorSegment) -> Unit,
    val categoryColors: Map<SponsorCategory, Long> = emptyMap(),
)

private class PlayerSponsorUiStateHolder {
    val dismissed = mutableStateOf<Set<String>>(emptySet())
    val skippedOnce = mutableStateOf<Set<String>>(emptySet())
    fun dismiss(segment: SponsorSegment) { dismissed.value = dismissed.value + segment.uuid }
    fun markSkippedOnce(segment: SponsorSegment) { skippedOnce.value = skippedOnce.value + segment.uuid }
}

@Composable
fun rememberPlayerSponsor(
    bvid: String, cid: Long, tracking: PlaybackTrackingStateHolder, observed: PlayerObservedStateHolder,
    ports: PlayerSponsorBlockPorts, toast: (String) -> Unit,
): PlayerSponsorPresentation {
    val state by tracking.state.collectAsState()
    val config = ports.config()
    val ui = remember(bvid, cid) { PlayerSponsorUiStateHolder() }
    val dismissed by ui.dismissed
    val skippedOnce by ui.skippedOnce
    val enabled = sponsorSkipAction(config.mode) != SponsorSkipAction.Off
    LaunchedEffect(bvid, cid, enabled, config.server) { tracking.loadSegments(bvid, cid, enabled, config.server) }
    val loaded = enabled && state.bvid == bvid && state.cid == cid
    val segments = if (loaded) sponsorVisibleSegments(state.segments, config.mode, config.categoryActions) else emptyList()
    val positionMs by observed.positionMs
    val match = if (loaded) {
        activeSponsorSegment(state.segments, positionMs, config.mode, config.categoryActions,
            config.minDurationMs, dismissed, skippedOnce)
    } else {
        null
    }
    val scope = rememberCoroutineScope()
    fun announce(segment: SponsorSegment) {
        if (config.showToast) {
            val label = SponsorCategory.fromKey(segment.category)?.shortTitle ?: "片段"
            toast("已跳过${label}片段")
        }
        if (config.track) scope.launch { ports.repository.markViewed(config.server, segment.uuid) }
    }
    return PlayerSponsorPresentation(
        segments = segments,
        prompt = match?.takeIf { it.action == SponsorSegmentAction.Prompt }?.segment,
        autoSkip = match?.takeIf {
            it.action == SponsorSegmentAction.SkipAlways || it.action == SponsorSegmentAction.SkipOnce
        }?.segment,
        skip = { segment -> ui.dismiss(segment); announce(segment) },
        onAutoSkipped = { segment -> ui.markSkippedOnce(segment); announce(segment) },
        categoryColors = config.categoryColors,
    )
}
