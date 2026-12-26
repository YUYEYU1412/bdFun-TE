package com.aritxonly.bdfun.ui

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HotDanmakuSendStateTest {
    @Test fun openSetsTargetAndResetsSendingAndFrame() {
        val state = HotDanmakuSendState()
        state.open("同款弹幕")
        assertEquals("同款弹幕", state.target)
        state.markSending(true)
        assertTrue(state.sending)
        state.open("另一条")
        assertEquals("另一条", state.target)
        assertFalse(state.sending)
        assertNull(state.frame)
    }

    @Test fun dismissIgnoredWhileSendingButCloseAlwaysWorks() {
        val state = HotDanmakuSendState()
        state.open("同款弹幕")
        state.markSending(true)
        state.dismiss()
        assertEquals("同款弹幕", state.target)
        state.close()
        assertNull(state.target)
        assertFalse(state.sending)
    }

    @Test fun frameOnlyAcceptedForCurrentTarget() {
        val state = HotDanmakuSendState()
        state.open("同款弹幕")
        state.setFrame("旧弹幕", null)
        assertNull(state.frame)
        state.releaseFrame()
        assertNull(state.frame)
    }

    @Test fun sendUsesBoundPlayerAndUnbindOnlyClearsOwnBinding() = runBlocking {
        val state = HotDanmakuSendState()
        val first = Any()
        val second = Any()
        assertFalse(state.send("同款弹幕"))
        state.bind(first, send = { it == "同款弹幕" }, captureFrame = { null })
        assertTrue(state.send("同款弹幕"))
        assertFalse(state.send("别的弹幕"))
        state.bind(second, send = { false }, captureFrame = { null })
        // 旧播放器释放不能清掉新播放器登记的端口
        state.unbind(first)
        assertFalse(state.send("同款弹幕"))
        state.open("同款弹幕")
        state.unbind(second)
        assertNull(state.target)
        assertFalse(state.send("同款弹幕"))
    }
}
