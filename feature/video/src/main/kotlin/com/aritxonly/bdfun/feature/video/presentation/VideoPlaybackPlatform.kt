package com.aritxonly.bdfun.feature.video.presentation

import android.content.Context
import android.graphics.Bitmap
import android.view.View
import com.aritxonly.bdfun.core.application.ForegroundMediaSession
import com.aritxonly.bdfun.core.application.PlaybackController
import com.aritxonly.bdfun.core.application.PlaybackVideoTarget
import kotlinx.coroutines.flow.StateFlow

/** 一个播放器组合的原生接缝；展示不读取解码器、Media3 轨道或平台会话实现。 */
interface VideoPlaybackPlatform : PlaybackController {
    val userAgent: String

    val videoOutputTarget: StateFlow<PlaybackVideoTarget?>
    fun createOutput(context: Context): VideoOutput
    fun setVideoEnabled(enabled: Boolean)
    /**
     * 播放中切换超分辨率档位（0 关闭 / 1 效率 / 2 画质）。
     * 返回 true 表示已实时生效；false 表示当前播放器没建视频效果管线，需要重进视频才生效。
     */
    fun setSuperResolutionMode(mode: Int): Boolean = false
    fun createMediaSession(
        context: Context, title: String, artist: String, artworkUrl: String?, shareUrl: String,
        onQueueSelected: (Int) -> Unit,
    ): ForegroundMediaSession
}

interface VideoOutput {
    val view: View
    var resizeMode: Int

    /**
     * 半屏播放器窗口高度会随上滑收起/下拉展开逐帧变化：固定解码表面缓冲为视频尺寸（有上限），
     * 由合成器缩放显示，避免每帧重建 Surface 缓冲、也不在收起边界来回切换尺寸导致画面颤动；
     * 全屏/小窗传 false 恢复跟随布局（全屏输出分辨率最高）。
     */
    fun setSurfaceSizeFixed(fixed: Boolean) {}

    /** 只有纹理输出能抓帧；直通表面返回 null，调用方按“没有背景图”处理。 */
    fun captureThirdSize(): Bitmap?

    /** 仅在用户主动展开竖屏时请求一帧，受保护或未就绪的输出可跳过。 */
    suspend fun portraitTransitionFrame(): Bitmap? = null

    /** 换输出表面前先解绑，避免旧视图把新表面清掉。 */
    fun release()
}
