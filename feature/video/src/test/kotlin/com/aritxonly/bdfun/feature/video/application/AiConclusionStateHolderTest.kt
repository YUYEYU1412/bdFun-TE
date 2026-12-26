package com.aritxonly.bdfun.feature.video.application

import com.aritxonly.bdfun.core.common.AppError
import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.domain.AiConclusionRepository
import com.aritxonly.bdfun.core.model.video.AiConclusion
import com.aritxonly.bdfun.core.model.video.AiOutlinePoint
import com.aritxonly.bdfun.core.model.video.AiOutlineSection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiConclusionStateHolderTest {
    private val sample = AiConclusion(
        summary = "总览",
        outline = listOf(AiOutlineSection("开场", listOf(AiOutlinePoint(12, "要点")))),
    )

    private class Fake(var result: Outcome<AiConclusion>) : AiConclusionRepository {
        var calls = 0
        var lastCid = 0L
        var lastUpMid = 0L
        var gate: CompletableDeferred<Unit>? = null
        override suspend fun conclusion(bvid: String, cid: Long, upMid: Long): Outcome<AiConclusion> {
            calls++
            lastCid = cid
            lastUpMid = upMid
            if (calls == 1) gate?.await()
            return result
        }
    }

    @Test fun loadsOncePerVideoAndPassesUpMid() = runBlocking {
        val fake = Fake(Outcome.Success(sample))
        val holder = AiConclusionStateHolder(fake)
        holder.load("BV1", 10, 99)
        assertEquals(AiConclusionUiState.Ready("BV1", 10, sample), holder.state.value)
        assertEquals(99L, fake.lastUpMid)
        holder.load("BV1", 10, 99)
        assertEquals(1, fake.calls)
        // 换分 P 重新请求；force 强制刷新。
        holder.load("BV1", 11, 99)
        assertEquals(2, fake.calls)
        assertEquals(11L, fake.lastCid)
        holder.load("BV1", 11, 99, force = true)
        assertEquals(3, fake.calls)
    }

    @Test fun staleResponseIsDroppedWhenEpisodeChanges() = runBlocking {
        val fake = Fake(Outcome.Success(sample)).apply { gate = CompletableDeferred() }
        val holder = AiConclusionStateHolder(fake)
        val first = launch(start = CoroutineStart.UNDISPATCHED) { holder.load("BV1", 10, 1) }
        holder.load("BV1", 11, 1)
        fake.gate!!.complete(Unit)
        first.join()
        assertEquals(11L, (holder.state.value as AiConclusionUiState.Ready).cid)
    }

    @Test fun emptyResultAndFailuresBecomeReadableMessages() = runBlocking {
        val fake = Fake(Outcome.Success(AiConclusion()))
        val holder = AiConclusionStateHolder(fake)
        holder.load("BV1", 10, 1)
        assertEquals("当前视频暂不支持 AI 总结", (holder.state.value as AiConclusionUiState.Failed).message)

        fake.result = Outcome.Failure(AppError.LoginExpired)
        holder.load("BV1", 10, 1, force = true)
        assertEquals("账号未登录，请先登录后再试", (holder.state.value as AiConclusionUiState.Failed).message)

        fake.result = Outcome.Failure(AppError.Unknown("AI 处理中，请稍后再试"))
        holder.load("BV1", 10, 1, force = true)
        assertEquals("AI 处理中，请稍后再试", (holder.state.value as AiConclusionUiState.Failed).message)

        fake.result = Outcome.Failure(AppError.Network(""))
        holder.load("BV1", 10, 1, force = true)
        assertEquals("获取 AI 总结失败，请稍后再试", (holder.state.value as AiConclusionUiState.Failed).message)

        holder.load("", 10, 1)
        assertEquals("当前视频暂不支持 AI 总结", (holder.state.value as AiConclusionUiState.Failed).message)
        holder.reset()
        assertEquals(AiConclusionUiState.Idle, holder.state.value)
        assertTrue(holder.state.value is AiConclusionUiState.Idle)
    }
}
