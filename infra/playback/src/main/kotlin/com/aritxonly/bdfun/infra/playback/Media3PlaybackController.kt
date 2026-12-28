package com.aritxonly.bdfun.infra.playback

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.aritxonly.bdfun.core.application.reducePlaybackSnapshot
import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.aritxonly.bdfun.core.application.*
import kotlinx.coroutines.*
import com.aritxonly.bdfun.core.domain.playbackNetworkRetryDelay
import com.aritxonly.bdfun.core.domain.playbackRestartPositionMs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArrayList

@OptIn(UnstableApi::class)
class Media3PlaybackController(
    context: Context,
    decoderMode: Int,
    private val buffering: com.aritxonly.bdfun.core.domain.buffering.BufferSession,
    private val bufferOptions: () -> Pair<String, Boolean>,
    loudnessEqMode: Int,
    diagnosticLog: ((String) -> Unit)? = null,
    concurrentPlayback: kotlinx.coroutines.flow.Flow<Boolean> = kotlinx.coroutines.flow.emptyFlow(),
    private val superResolutionMode: Int = 0, voiceEnhance: Boolean = false, // 超分辨率档位 0/1/2；人声增强
) : PlaybackController {
    private val receivedBytes = java.util.concurrent.atomic.AtomicLong()
    override val transferredBytes: Long get() = receivedBytes.get()
    private val transferCounter = PlaybackTransferCounter(receivedBytes)
    private val appContext = context.applicationContext
    private val network = PlaybackNetworkMonitor(appContext, diagnosticLog)
    val player: ExoPlayer = buildPlayer(appContext, decoderMode, buffering, loudnessEqMode, diagnosticLog, network, superResolutionMode, voiceEnhance)
    internal val superResolutionLiveSwitchable: Boolean get() = superResolutionMode != 0 && !released // 建播放器时已开超分才建了视频效果管线，可实时切档
    private val diagnostics = diagnosticLog?.let { PlaybackDiagnostics(appContext, it) }
    private val mutableState = MutableStateFlow(PlaybackSnapshot())
    override val state = mutableState.asStateFlow()
    override val currentMediaUrl: String?
        get() = lastSource?.let { it.castUrl?.takeIf(String::isNotBlank) ?: it.videoUrl }
            ?.takeIf { it.isNotBlank() }
    private val listeners = CopyOnWriteArrayList<PlaybackController.Listener>()
    private var released = false
    private var lastSource: PlaybackSource? = null
    private var sourceRevision = 0L
    private var retryCount = 0
    private val recoveryScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val videoHandoff = Media3VideoHandoff(player)
    val videoOutputTarget = videoHandoff.target
    private var retryJob: Job? = null
    private var mediaKey: String? = null

    // ---- DASH 自适应源 ----
    // 同一内容的换档只改轨道选择；这些字段记录当前播放器里装的是哪份 MPD。
    private var dashMediaKey: String? = null
    private var dashManifestSignature: String? = null
    private var dashTracks: List<PlaybackDashTrack> = emptyList()
    private var dashQuality = 0
    private var pendingDashQuality: Int? = null
    /** DASH 棣栧抚鍓嶅け璐ユ椂鍙洖閫€涓€娆℃笎杩涙祦锛岄伩鍏嶅潖 MPD 鎶婇〉闈㈠崱姝汇€?*/
    private var dashFallbackDone = false
    private var renderedFirstFrame = false
    private var dashWatchdogJob: Job? = null

    private val observer = object : Player.Listener {
        override fun onRenderedFirstFrame() {
            renderedFirstFrame = true
            dashWatchdogJob?.cancel()
            listeners.forEach { it.onRenderedFirstFrame() }
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            refresh()
            if (isPlaying) mutableState.value = mutableState.value.copy(ended = false)
            listeners.forEach { it.onPlayingChanged(isPlaying) }
        }
        override fun onPlaybackStateChanged(playbackState: Int) {
            refresh()
            listeners.forEach { it.onPhaseChanged(mutableState.value.phase) }
        }
        override fun onTracksChanged(tracks: Tracks) {
            // 轨道表刚就绪时补一次挂起的换档；换档本身不会再重建 MediaSource。
            pendingDashQuality?.let { quality -> applyDashVideoQuality(quality) }
        }
        override fun onPlayerError(error: PlaybackException) {
            buffering.invalidate()
            val failure = PlaybackFailure(error.errorCodeName, error.message)
            mutableState.value = mutableState.value.copy(error = failure)
            // 本地 MPD 的兼容性因设备而异：首帧前失败先退回渐进流，别让整页直接报错。
            val source = lastSource
            if (!renderedFirstFrame && !dashFallbackDone && source?.dash != null) {
                dashFallbackDone = true
                clearDash()
                prepareSource(source.copy(dash = null), recovering = true)
                return
            }
            if (!retryNetworkFailure(failure)) listeners.forEach { it.onError(failure) }
        }
    }
    init {
        player.addListener(observer)
        // 同一播放器交接给后台后仍响应设置，释放时由 recoveryScope 一并取消。
        recoveryScope.launch {
            concurrentPlayback.collect { allowed ->
                player.setAudioAttributes(player.audioAttributes, !allowed)
            }
        }
        diagnostics?.let(player::addAnalyticsListener)
    }

    override fun currentPositionMs(): Long = if (released) 0L else player.currentPosition

    override fun refresh(): PlaybackSnapshot {
        if (released) return mutableState.value
        network.update(player)
        diagnostics?.sample(player)
        val phase = when (player.playbackState) {
            Player.STATE_BUFFERING -> PlaybackPhase.Buffering
            Player.STATE_READY -> PlaybackPhase.Ready
            Player.STATE_ENDED -> PlaybackPhase.Ended
            else -> PlaybackPhase.Idle
        }
        val (owner, enabled) = bufferOptions()
        buffering.configure(owner, enabled)
        buffering.sample(android.os.SystemClock.elapsedRealtime(), player.isPlaying,
            phase == PlaybackPhase.Buffering, phase == PlaybackPhase.Ended)
        val videoSize = videoHandoff.videoSize
        // 值没变就不重新发布：暂停/缓冲时 refresher 仍可安全调用，但不会无意义地惊动观察者。
        val next = reducePlaybackSnapshot(mutableState.value,
            phase, player.isPlaying, player.playWhenReady, player.currentPosition,
            player.bufferedPosition, player.duration, player.playbackParameters.speed,
        ).copy(videoWidth = videoSize.width.coerceAtLeast(0), videoHeight = videoSize.height.coerceAtLeast(0))
        if (next != mutableState.value) mutableState.value = next
        return mutableState.value
    }

    override fun prepare(source: PlaybackSource) {
        if (released) return
        videoHandoff.showPrimary(source.videoTarget)
        val dash = source.dash
        // 同一视频/分 P 只换画质：直接改轨道选择，播放位置和音频轨都不动。
        if (dash != null && canSwitchDashInPlace(source)) {
            if (selectDashQuality(dash.videoQualityId)) {
                lastSource = source
                refresh()
                return
            }
        }
        prepareSource(source, recovering = false)
    }

    private fun canSwitchDashInPlace(source: PlaybackSource): Boolean {
        val dash = source.dash ?: return false
        return dashMediaKey != null && dashMediaKey == source.mediaKey &&
            dashManifestSignature == dash.manifest.playbackSignature()
    }

    private fun prepareSource(source: PlaybackSource, recovering: Boolean) {
        if (released) return
        if (recovering) videoHandoff.showPrimary(source.videoTarget)
        if (!recovering) {
            sourceRevision++
            retryJob?.cancel()
            retryCount = 0
            dashFallbackDone = false
        }
        lastSource = source
        val continued = continuePlaybackSource(mediaKey, source, refresh())
        buffering.begin(source.mediaKey ?: source.videoUrl)
        val data = dataSource(source)
        val dash = source.dash
        val media = (dash?.let { createDashMediaSource(it, data) })
            ?: createProgressiveMediaSource(source, data)
        mutableState.value = mutableState.value.copy(error = null)
        // 起始位置随媒体源一次提交，避免 prepare 后再 seek 短暂发布零进度。
        mediaKey = continued.mediaKey
        renderedFirstFrame = false
        if (dash != null && media is DashMediaSource) {
            dashMediaKey = continued.mediaKey
            dashManifestSignature = dash.manifest.playbackSignature()
            dashTracks = dash.videoTracks
            dashQuality = dash.videoQualityId
            pendingDashQuality = dash.videoQualityId
            constrainInitialVideo(dash)
            armDashWatchdog()
        } else {
            clearDash()
        }
        player.setMediaSource(media, continued.resumePositionMs.coerceAtLeast(0))
        player.prepare()
        player.playWhenReady = continued.autoPlay
        // 与 BiliPai 一致：显式给 pitch=1.0，避免某些设备 Sonic 组合把音高带偏。
        player.playbackParameters = PlaybackParameters(continued.speed.coerceAtLeast(0.1f), 1f)
        refresh()
    }

    private fun dataSource(source: PlaybackSource): androidx.media3.datasource.DataSource.Factory {
        val http = DefaultHttpDataSource.Factory()
            .setTransferListener(transferCounter)
            .setConnectTimeoutMs(5_000).setReadTimeoutMs(10_000)
            .setUserAgent(source.userAgent).setDefaultRequestProperties(source.headers)
        return PlaybackReplayCache.wrap(appContext, AlternateDataSource.Factory(
            network.forSource(source.audioUrl), DefaultDataSource.Factory(appContext, http),
        ))
    }
    fun attachVideoOutput(output: Media3VideoHandoffOutput) {
        if (!released) videoHandoff.attach(output)
    }
    fun detachVideoOutput(output: Media3VideoHandoffOutput) = videoHandoff.detach(output)
    fun setVideoEnabled(enabled: Boolean) {
        if (!released) videoHandoff.setEnabled(enabled)
    }

    private fun createProgressiveMediaSource(source: PlaybackSource, data: androidx.media3.datasource.DataSource.Factory): MediaSource {
        val video: MediaSource = ProgressiveMediaSource.Factory(data).createMediaSource(MediaItem.fromUri(source.videoUrl))
        val audioUrl = source.audioUrl
        return if (audioUrl.isNullOrBlank()) video else MergingMediaSource(video,
            ProgressiveMediaSource.Factory(data).createMediaSource(MediaItem.fromUri(audioUrl)))
    }

    /** 棣栧抚鍓嶆妸鍙€夊垎杈ㄧ巼鍘嬪埌鐩爣妗ｄ綅锛氬惁鍒?ExoPlayer 鍙兘鍏堟寜鏈€楂樼爜鐜囪捣鎾啀琚?override 鍒囦笅鏉ャ€?*/
    private fun constrainInitialVideo(dash: PlaybackDashSource) {
        val track = dash.videoTracks.firstOrNull { it.id == dash.videoQualityId } ?: return
        if (track.width <= 0 || track.height <= 0) return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setMaxVideoSize(track.width, track.height)
            .apply {
                if (track.bandwidth > 0) {
                    setMaxVideoBitrate(track.bandwidth.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
                }
            }
            .build()
    }
    /**
     * MPD 鑳藉嚭澹颁絾瑙嗛杞ㄤ竴鐩翠笉鍑哄抚鏃?ExoPlayer 涓嶄細鎶ラ敊锛氶甯у墠瓒呮椂涔熼€€鍥炰竴娆℃笎杩涙祦锛?
     * 瀹佸彲鍥炲埌鏃х殑鎹㈡簮鏂瑰紡锛屼篃涓嶈璁╃敤鎴峰鐫€涓€鍧楅粦灞忋€?
     */
    private fun armDashWatchdog() {
        dashWatchdogJob?.cancel()
        val revision = sourceRevision
        dashWatchdogJob = recoveryScope.launch {
            val watch = DashStartupWatch(transferredBytes)
            do {
                delay(2_000)
                if (released || renderedFirstFrame || dashFallbackDone || revision != sourceRevision) return@launch
            } while (!watch.expired(transferredBytes, player.playWhenReady && videoHandoff.primaryVideoEnabled,
                    player.playbackState == Player.STATE_READY))
            val source = lastSource ?: return@launch
            if (released || renderedFirstFrame || dashFallbackDone) return@launch
            if (revision != sourceRevision || source.dash == null) return@launch
            dashFallbackDone = true
            clearDash()
            prepareSource(source.copy(dash = null), recovering = true)
        }
    }
    /** 鍦ㄥ綋鍓?TrackGroup 閲屾壘鍒扮洰鏍囨。浣嶅苟閿佸畾锛涢煶棰戠粍涓嶇銆?*/
    private fun applyDashVideoQuality(qualityId: Int): Boolean {
        val track = dashTracks.firstOrNull { it.id == qualityId } ?: return false
        val group = player.currentTracks.groups.firstOrNull { it.type == C.TRACK_TYPE_VIDEO } ?: return false
        val index = (0 until group.length).indexOfFirst { i ->
            val format = group.getTrackFormat(i)
            format.id == qualityId.toString() ||
                (format.width == track.width && format.height == track.height &&
                    (track.bandwidth <= 0 || format.bitrate.toLong() == track.bandwidth))
        }
        if (index < 0) return false
        pendingDashQuality = null
        dashQuality = qualityId
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !videoHandoff.primaryVideoEnabled)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
            .build()
        return true
    }
    private fun selectDashQuality(qualityId: Int): Boolean {
        if (dashTracks.none { it.id == qualityId }) return false
        if (player.currentTracks.groups.isEmpty()) {
            pendingDashQuality = qualityId
            dashQuality = qualityId
            return true
        }
        return applyDashVideoQuality(qualityId)
    }
    private fun clearDash() {
        dashWatchdogJob?.cancel()
        dashWatchdogJob = null
        dashMediaKey = null
        dashManifestSignature = null
        dashTracks = emptyList()
        dashQuality = 0
        pendingDashQuality = null
    }

    private fun retryNetworkFailure(failure: PlaybackFailure): Boolean {
        if (released || lastSource == null) return false
        val waitMs = playbackNetworkRetryDelay(failure.code, retryCount) ?: return false
        val revision = sourceRevision
        retryCount++
        retryJob?.cancel()
        retryJob = recoveryScope.launch {
            delay(waitMs)
            if (released || revision != sourceRevision) return@launch
            val current = refresh()
            val source = lastSource ?: return@launch
            if (retryCount <= 1) {
                // 第一次重试只在同一媒体源内恢复：已经缓冲的片段和解码器都留着，
                // 网络抖一下不用整条重搭，恢复更快。
                player.seekTo(current.positionMs)
                player.playWhenReady = current.playWhenReady
                player.prepare()
                refresh()
            } else {
                // 再不行才换一次新地址重搭（和原来一致）。
                prepareSource(source.copy(resumePositionMs = current.positionMs,
                    autoPlay = current.playWhenReady, speed = current.speed), recovering = true)
            }
        }
        return true
    }
    override fun play() {
        if (released) return
        // ExoPlayer 停在 Ended 时 playWhenReady 仍是 true，单叫 play() 是空操作；
        // 必须先回到起点，用户点播放才真的能重看（拖进度条能重播就是这个原因）。
        playbackRestartPositionMs(player.playbackState == Player.STATE_ENDED)?.let {
            player.seekTo(it)
            // seek 之后到 Ready 之间 phase 仍是 Ended，「播放完成」会多挂一会儿，这里直接收掉。
            mutableState.value = mutableState.value.copy(ended = false)
        }
        player.play()
        refresh()
    }
    override fun pause() { if (!released) { player.pause(); refresh() } }
    override fun seekTo(positionMs: Long) {
        if (!released) {
            player.seekTo(positionMs)
            refresh()
        }
    }
    override fun seekToAndPlay(positionMs: Long) {
        if (released) return
        val target = positionMs.coerceAtLeast(0L)
        // 先 seek 再 play：seek 让 ExoPlayer 离开 Ended，play() 里的「回到起点重看」分支就不会命中；
        // 结束后每次点击时间点都被拉回 0 的问题也一起没了。
        player.seekTo(target)
        mutableState.value = mutableState.value.copy(ended = false)
        player.playWhenReady = true
        player.play()
        refresh()
    }
    override fun setSpeed(speed: Float) {
        if (!released) {
            player.playbackParameters = PlaybackParameters(speed.coerceAtLeast(0.1f), 1f)
            refresh()
        }
    }
    override fun acknowledgeEnd() { mutableState.value = mutableState.value.copy(ended = false) }
    override fun addListener(listener: PlaybackController.Listener) { listeners.addIfAbsent(listener) }
    override fun removeListener(listener: PlaybackController.Listener) { listeners.remove(listener) }
    override fun release() {
        // 后台退出的入口可能从清理执行器调用，Media3 仍须在 applicationLooper 释放。
        if (android.os.Looper.myLooper() != player.applicationLooper) {
            android.os.Handler(player.applicationLooper).post { release() }
            return
        }
        if (released) return
        refresh()
        buffering.finish()
        released = true
        sourceRevision++
        recoveryScope.cancel()
        player.removeListener(observer)
        listeners.clear()
        clearDash()
        mutableState.value = mutableState.value.copy(playing = false, playWhenReady = false, phase = PlaybackPhase.Idle)
        releasePlaybackPlayer(player, superResolutionMode != 0)
    }
}

