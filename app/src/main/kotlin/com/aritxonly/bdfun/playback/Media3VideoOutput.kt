@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.aritxonly.bdfun.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.view.LayoutInflater
import android.view.SurfaceView
import android.view.TextureView
import androidx.media3.common.VideoSize
import android.widget.FrameLayout
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.aritxonly.bdfun.R
import com.aritxonly.bdfun.core.application.PlaybackVideoOutputMode
import com.aritxonly.bdfun.feature.video.presentation.VideoOutput
import com.aritxonly.bdfun.infra.playback.Media3PlaybackController
import com.aritxonly.bdfun.infra.playback.Media3VideoHandoffOutput

internal class Media3VideoOutput(
    context: Context,
    private val controller: Media3PlaybackController,
    /** 0 自动 / 1 优先硬解 / 2 只用软解 / 3 只硬解；软解的输出缓冲不带 dataspace。 */
    private val decoderMode: Int = 0,
) : VideoOutput, Media3VideoHandoffOutput {
    override val view = FrameLayout(context)
    private var visible: PlayerView? = null
    private var sizeListener: Player.Listener? = null
    private var visibleMode = PlaybackVideoOutputMode.Standard
    private var videoSize = VideoSize.UNKNOWN
    /** 半屏播放器窗口高度逐帧变化，期间固定解码表面缓冲（见 applySurfaceSize）。 */
    private var fixedVideoSurface = false

    override var resizeMode: Int = 0
        set(value) {
            field = value
            visible?.resizeMode = aspectMode()
        }

    init {
        controller.attachVideoOutput(this)
    }

    override fun show(player: Player, mode: PlaybackVideoOutputMode) {
        if (visible?.player === player && visibleMode == mode) return
        remove(visible)
        visibleMode = mode
        videoSize = player.videoSize
        visible = newView(player, mode).also { view.addView(it, size()) }
        applySurfaceSize()
    }

    override fun setSurfaceSizeFixed(fixed: Boolean) {
        if (fixedVideoSurface == fixed) return
        fixedVideoSurface = fixed
        applySurfaceSize()
    }

    /** 逐帧改 View 高度时解码缓冲保持视频尺寸，由合成器缩放显示，避免每帧重建 Surface 缓冲。 */
    private fun applySurfaceSize() {
        if (visibleMode != PlaybackVideoOutputMode.Standard) return
        val surface = visible?.videoSurfaceView as? SurfaceView ?: return
        if (videoSize.width <= 0 || videoSize.height <= 0) return
        if (fixedVideoSurface || videoSize.height > videoSize.width) {
            val longSide = maxOf(videoSize.width, videoSize.height)
            if (longSide > MAX_FIXED_SURFACE_LONG_SIDE) {
                val scale = MAX_FIXED_SURFACE_LONG_SIDE.toFloat() / longSide
                surface.holder.setFixedSize(
                    (videoSize.width * scale).toInt().coerceAtLeast(1),
                    (videoSize.height * scale).toInt().coerceAtLeast(1),
                )
            } else {
                surface.holder.setFixedSize(videoSize.width, videoSize.height)
            }
        } else {
            surface.holder.setSizeFromLayout()
        }
    }

    override fun captureThirdSize(): Bitmap? {
        val texture = visible?.videoSurfaceView as? TextureView ?: return null
        if (texture.width <= 0 || texture.height <= 0) return null
        val width = (texture.width / 3).coerceAtLeast(1)
        val height = (texture.height / 3).coerceAtLeast(1)
        return runCatching { texture.getBitmap(width, height) }.getOrNull()
    }

    override suspend fun portraitTransitionFrame(): Bitmap? {
        if (visibleMode != PlaybackVideoOutputMode.Standard) return null
        val surface = visible?.videoSurfaceView as? SurfaceView ?: return captureThirdSize()
        if (!surface.isAttachedToWindow || !surface.holder.surface.isValid ||
            surface.width <= 0 || surface.height <= 0) return null
        // 只复制视频面，避开控件和弹幕。限制长边，避免全分辨率 GPU 回读。
        val scale = minOf(1f, 720f / maxOf(surface.width, surface.height))
        val frame = Bitmap.createBitmap((surface.width * scale).toInt().coerceAtLeast(1),
            (surface.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        return kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
            try {
                android.view.PixelCopy.request(surface, frame, { result ->
                    val valid = result == android.view.PixelCopy.SUCCESS && surface === visible?.videoSurfaceView
                    continuation.resumeWith(Result.success(if (valid) frame else null))
                }, android.os.Handler(android.os.Looper.getMainLooper()))
            } catch (_: IllegalArgumentException) {
                continuation.resumeWith(Result.success(null))
            }
        }
    }

    override fun release() {
        controller.detachVideoOutput(this)
        remove(visible)
        visible = null
    }

    private fun newView(player: Player, mode: PlaybackVideoOutputMode): PlayerView {
        // 统一走 SurfaceView：颜色交给硬件合成器按 dataspace 转换，和 PiliPlus/系统播放器一致。
        // 原实现在普通画质用 TextureView（为了纹理变换/抓帧），但 GL 采样不做色彩空间转换
        // （limited 不展开、BT.601/709 不换算），实测饱和度 0.364（PiliPlus 0.461）、
        // 黑位抬升、整体发白过曝，见 issue #248。
        // 例外：「只用软件解码」时 c2.android 的 YUV buffer 不带 dataspace，
        // SurfaceView 的合成器会把它当错格式处理（绿屏），这条路径保留纹理表面。
        val layout = if (decoderMode == 2 && mode != PlaybackVideoOutputMode.DolbyVision) {
            R.layout.teak_player_view
        } else R.layout.teak_player_view_surface
        return (LayoutInflater.from(view.context).inflate(layout, view, false) as PlayerView).apply {
            keepScreenOn = false
            setKeepContentOnPlayerReset(true)
            useController = false
            resizeMode = aspectMode()
            setShutterBackgroundColor(Color.BLACK)
            if (mode != PlaybackVideoOutputMode.DolbyVision) setBackgroundColor(Color.BLACK)
            // 竖屏视频在竖屏里展开/收起会逐帧改 View 高度；半屏收起见 setSurfaceSizeFixed。
            val surface = videoSurfaceView as? SurfaceView
            if (surface != null && mode == PlaybackVideoOutputMode.Standard) {
                val listener = object : Player.Listener {
                    override fun onVideoSizeChanged(newSize: VideoSize) {
                        videoSize = newSize
                        applySurfaceSize()
                    }
                }
                sizeListener = listener
                player.addListener(listener)
            }
            this.player = player
        }
    }

    private fun remove(playerView: PlayerView?) {
        if (playerView == null) return
        sizeListener?.let { playerView.player?.removeListener(it) }
        sizeListener = null
        playerView.player = null
        view.removeView(playerView)
    }

    private fun size() = FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT,
    )

    private fun aspectMode() = when (resizeMode) {
        1 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        2 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }

    private companion object {
        /** 固定解码缓冲的尺寸上限（长边）：4K 视频半屏播放也只按 1080p 输出，避免白白多出几倍带宽。 */
        const val MAX_FIXED_SURFACE_LONG_SIDE = 1920
    }
}
