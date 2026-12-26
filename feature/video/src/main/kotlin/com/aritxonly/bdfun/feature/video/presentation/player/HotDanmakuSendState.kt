package com.aritxonly.bdfun.ui

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap

/**
 * 页面级「发一条同款弹幕」确认弹窗状态。
 *
 * 弹窗挂在页面最顶层的窗口内浮层里画，不再新建 Dialog 窗口：在视频 SurfaceView 上再叠一个
 * 独立窗口会让视频画面跳动/抽搐。播放器组合时登记发送与取帧端口，离开时解绑。
 */
class HotDanmakuSendState {
    /** 待发送的同款弹幕文本；null 表示弹窗已关闭（退场动画可能还在播）。 */
    var target by mutableStateOf<String?>(null)
        private set
    var sending by mutableStateOf(false)
        private set
    /** 全屏玻璃底片：打开时抓取的一帧视频画面，拿不到时退回深色底。 */
    var frame by mutableStateOf<ImageBitmap?>(null)
        private set
    private var owner: Any? = null
    private var sender: (suspend (String) -> Boolean)? = null
    private var capture: (suspend () -> Bitmap?)? = null

    fun bind(owner: Any, send: suspend (String) -> Boolean, captureFrame: suspend () -> Bitmap?) {
        this.owner = owner
        sender = send
        capture = captureFrame
        close()
    }

    fun unbind(owner: Any) {
        if (this.owner !== owner) return
        this.owner = null
        sender = null
        capture = null
        close()
        frame = null
    }

    fun open(text: String) {
        target = text
        sending = false
        frame = null
    }

    fun dismiss() {
        if (!sending) target = null
    }

    /** 关闭弹窗；底片留给退场动画，播完由 [releaseFrame] 释放。 */
    fun close() {
        target = null
        sending = false
    }

    fun markSending(value: Boolean) {
        sending = value
    }

    fun setFrame(text: String, image: ImageBitmap?) {
        if (target == text) frame = image
    }

    /** 退场动画播完后释放底片，别让一帧 720p 位图一直挂在页面上。 */
    fun releaseFrame() {
        frame = null
    }

    suspend fun send(text: String): Boolean = sender?.invoke(text) == true

    suspend fun captureFrame(): Bitmap? = capture?.invoke()
}
