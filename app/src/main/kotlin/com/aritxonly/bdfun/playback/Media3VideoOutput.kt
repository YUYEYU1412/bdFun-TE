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
    /** 当前 PlayerView 用的布局：只有布局不同（软解切 TextureView / 杜比）才需要重建视图。 */
    private var visibleLayout = 0
    private var videoSize = VideoSize.UNKNOWN
    /** 半屏播放器窗口高度逐帧变化，期间固定解码表面缓冲（见 applySurfaceSize）。 */
    private var fixedVideoSurface = false
    /** View 尺寸变化（AspectRatioFrameLayout 按新比例重新排布）后重新套用固定尺寸，刷新缩放矩阵。 */
    private val layoutListener = android.view.View.OnLayoutChangeListener { v, l, t, r, b, ol, ot, or, ob ->
        if (r - l != or - ol || b - t != ob - ot) applySurfaceSize()
    }

    override var resizeMode: Int = 0
        set(value) {
            field = value
            visible?.resizeMode = aspectMode()
        }

    init {
        controller.attachVideoOutput(this)
    }

    override fun show(player: Player, mode: PlaybackVideoOutputMode) {
        val current = visible
        if (current?.player === player && visibleMode == mode) return
        val layout = layoutFor(mode)
        // 同一个播放器、同一种视图：HDR ↔ 普通只是背景色和尺寸监听不同，原地更新即可。
        // 不能重建 PlayerView：超分辨率等 GL 视频效果管线挂在输出面上，换 Surface 会让画面再也出不来。
        if (current != null && current.player === player && visibleLayout == layout) {
            visibleMode = mode
            current.setBackgroundColor(if (mode == PlaybackVideoOutputMode.DolbyVision) Color.TRANSPARENT else Color.BLACK)
            syncSizeListener(player, current, mode)
            applySurfaceSize()
            return
        }
        remove(visible)
        visibleMode = mode
        visibleLayout = layout
        videoSize = player.videoSize
        visible = newView(player, mode, layout).also { view.addView(it, size()) }
        syncSizeListener(player, visible!!, mode)
        applySurfaceSize()
    }

    private fun layoutFor(mode: PlaybackVideoOutputMode): Int =
        if (decoderMode == 2 && mode != PlaybackVideoOutputMode.DolbyVision) R.layout.teak_player_view
        else R.layout.teak_player_view_surface

    /** 只有普通（非 HDR/杜比）输出才需要按视频尺寸固定解码表面缓冲。 */
    private fun syncSizeListener(player: Player, playerView: PlayerView, mode: PlaybackVideoOutputMode) {
        val wanted = mode == PlaybackVideoOutputMode.Standard && playerView.videoSurfaceView is SurfaceView
        if (wanted && sizeListener == null) {
            val listener = object : Player.Listener {
                override fun onVideoSizeChanged(newSize: VideoSize) {
                    videoSize = newSize
                    applySurfaceSize()
                }
            }
            sizeListener = listener
            player.addListener(listener)
        } else if (!wanted && sizeListener != null) {
            sizeListener?.let(player::removeListener)
            sizeListener = null
        }
    }

    override fun setSurfaceSizeFixed(fixed: Boolean) {
        if (fixedVideoSurface == fixed) return
        fixedVideoSurface = fixed
        applySurfaceSize()
    }

    /**
     * 始终按视频尺寸固定 Surface 的逻辑尺寸（长边封顶 1920），由 SurfaceView 按当前 View 尺寸
     * 重新计算缩放矩阵：半屏收起逐帧改高度时不会每帧重建解码缓冲；切集/进出全屏导致画面比例变化时
     * 也会在布局变化后重算。之前横屏视频全屏走 setSizeFromLayout，从竖屏集切到横屏集后缩放矩阵
     * 停留在旧比例上，画面只显示顶部一条并被纵向拉伸（4K 横屏最明显）。
     */
    private fun applySurfaceSize() {
        if (visibleMode != PlaybackVideoOutputMode.Standard) return
        val surface = visible?.videoSurfaceView as? SurfaceView ?: return
        if (videoSize.width <= 0 || videoSize.height <= 0) return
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

    private fun newView(player: Player, mode: PlaybackVideoOutputMode, layout: Int): PlayerView {
        // 统一走 SurfaceView：颜色交给硬件合成器按 dataspace 转换，和 PiliPlus/系统播放器一致。
        // 原实现在普通画质用 TextureView（为了纹理变换/抓帧），但 GL 采样不做色彩空间转换
        // （limited 不展开、BT.601/709 不换算），实测饱和度 0.364（PiliPlus 0.461）、
        // 黑位抬升、整体发白过曝，见 issue #248。
        // 例外：「只用软件解码」时 c2.android 的 YUV buffer 不带 dataspace，
        // SurfaceView 的合成器会把它当错格式处理（绿屏），这条路径保留纹理表面。
        return (LayoutInflater.from(view.context).inflate(layout, view, false) as PlayerView).apply {
            keepScreenOn = false
            setKeepContentOnPlayerReset(true)
            useController = false
            resizeMode = aspectMode()
            setShutterBackgroundColor(Color.BLACK)
            if (mode != PlaybackVideoOutputMode.DolbyVision) setBackgroundColor(Color.BLACK)
            // 竖屏视频在竖屏里展开/收起会逐帧改 View 高度；半屏收起见 setSurfaceSizeFixed。
            (videoSurfaceView as? SurfaceView)?.addOnLayoutChangeListener(layoutListener)
            this.player = player
        }
    }

    private fun remove(playerView: PlayerView?) {
        if (playerView == null) return
        (playerView.videoSurfaceView as? SurfaceView)?.removeOnLayoutChangeListener(layoutListener)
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
