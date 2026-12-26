package com.aritxonly.bdfun.design

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.atomic.AtomicLong

data class TeakToastMessage(val text: String, val id: Long)

/**
 * 全局胶囊 Toast 事件流：app 的 `Context.showToast` 与 feature 模块都往这里推消息，
 * 各 Activity 根部的宿主负责展示（见 app 的 TeakToastHost）。
 *
 * 用无回放的 SharedFlow 而不是 StateFlow：新 Activity 的宿主订阅时只会收到之后的新消息，
 * 不会把上一个页面弹过的提示再重播一遍（曾出现「每进一个视频页又弹一次上次的提示」）。
 */
object TeakToastCenter {
    private val mutable = MutableSharedFlow<TeakToastMessage>(extraBufferCapacity = 8)
    val events: SharedFlow<TeakToastMessage> = mutable.asSharedFlow()
    private val counter = AtomicLong(0L)

    fun show(text: String) {
        if (text.isNotBlank()) mutable.tryEmit(TeakToastMessage(text, counter.incrementAndGet()))
    }
}
