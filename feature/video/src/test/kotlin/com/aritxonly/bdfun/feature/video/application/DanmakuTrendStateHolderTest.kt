package com.aritxonly.bdfun.feature.video.application

import com.aritxonly.bdfun.core.common.AppError
import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.domain.DanmakuTrendRepository
import com.aritxonly.bdfun.core.model.video.DanmakuTrend
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DanmakuTrendStateHolderTest {
    private val sample = DanmakuTrend(4, listOf(1f, 3f, 2f))

    private class Fake(private val result: Outcome<DanmakuTrend>) : DanmakuTrendRepository {
        var calls = 0
        var gate: CompletableDeferred<Unit>? = null
        var lastCid = 0L
        override suspend fun trend(aid: Long, bvid: String, cid: Long): Outcome<DanmakuTrend> {
            calls++
            lastCid = cid
            if (calls == 1) gate?.await()
            return result
        }
    }

    @Test fun loadsTrendForCurrentVideoAndSkipsRepeatRequests() = runBlocking {
        val fake = Fake(Outcome.Success(sample))
        val holder = DanmakuTrendStateHolder(fake)
        holder.load(1, "BV1", 10, enabled = true)
        assertEquals(DanmakuTrendState("BV1", 10, sample), holder.state.value)
        holder.load(1, "BV1", 10, enabled = true)
        assertEquals(1, fake.calls)
        holder.load(1, "BV1", 11, enabled = true)
        assertEquals(2, fake.calls)
        assertEquals(11L, fake.lastCid)
    }

    @Test fun switchingEpisodeDropsStaleResponse() = runBlocking {
        val fake = Fake(Outcome.Success(sample)).apply { gate = CompletableDeferred() }
        val holder = DanmakuTrendStateHolder(fake)
        val first = launch(start = CoroutineStart.UNDISPATCHED) { holder.load(1, "BV1", 10, enabled = true) }
        holder.load(1, "BV1", 11, enabled = true)
        fake.gate!!.complete(Unit)
        first.join()
        // 第二次请求（11）已同步完成，旧请求（10）的曲线不能覆盖它。
        assertEquals(2, fake.calls)
        assertEquals(11L, holder.state.value.cid)
        assertEquals(sample, holder.state.value.trend)
    }

    @Test fun disabledClearsTrendWithoutRequesting() = runBlocking {
        val fake = Fake(Outcome.Success(sample))
        val holder = DanmakuTrendStateHolder(fake)
        holder.load(1, "BV1", 10, enabled = true)
        holder.load(1, "BV1", 10, enabled = false)
        assertEquals(1, fake.calls)
        assertTrue(holder.state.value.trend == DanmakuTrend.Empty)
    }

    @Test fun failureFallsBackToEmptyTrend() = runBlocking {
        val fake = Fake(Outcome.Failure(AppError.Network("offline")))
        val holder = DanmakuTrendStateHolder(fake)
        holder.load(1, "BV1", 10, enabled = true)
        assertEquals(DanmakuTrendState("BV1", 10, DanmakuTrend.Empty), holder.state.value)
    }
}
