package com.aritxonly.bdfun.feature.settings.application

import com.aritxonly.bdfun.core.common.AppError
import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.domain.SponsorBlockRepository
import com.aritxonly.bdfun.core.model.video.SponsorUserInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SponsorBlockSettingsStateHolderTest {
    private class Fake(
        var readyResult: Boolean = true,
        var info: Outcome<SponsorUserInfo> = Outcome.Success(SponsorUserInfo(3, 12, 4.5)),
    ) : SponsorBlockRepository {
        var gate: CompletableDeferred<Unit>? = null
        var readyCalls = 0
        var infoCalls = 0
        var lastServer = ""
        var lastUser = ""
        override suspend fun ready(server: String): Boolean {
            readyCalls++; lastServer = server
            if (readyCalls == 1) gate?.await()
            return readyResult
        }
        override suspend fun userInfo(server: String, userId: String): Outcome<SponsorUserInfo> {
            infoCalls++; lastServer = server; lastUser = userId
            return info
        }
        override suspend fun markViewed(server: String, uuid: String) = Outcome.Success(Unit)
    }

    @Test fun checkStatusReportsReadyAndFailed() = runBlocking {
        val fake = Fake(readyResult = true)
        val holder = SponsorBlockSettingsStateHolder(fake)
        holder.checkStatus("https://a.example")
        assertEquals(SponsorServerStatus.Ready, holder.state.value.status)
        assertEquals("https://a.example", fake.lastServer)
        fake.readyResult = false
        holder.checkStatus("https://b.example")
        assertEquals(SponsorServerStatus.Failed, holder.state.value.status)
    }

    @Test fun staleStatusResponseIsDropped() = runBlocking {
        val fake = Fake(readyResult = true).apply { gate = CompletableDeferred() }
        val holder = SponsorBlockSettingsStateHolder(fake)
        val first = launch(start = CoroutineStart.UNDISPATCHED) { holder.checkStatus("https://a.example") }
        fake.readyResult = false
        holder.checkStatus("https://b.example")
        fake.gate!!.complete(Unit)
        first.join()
        assertEquals(SponsorServerStatus.Failed, holder.state.value.status)
        assertEquals("https://b.example", fake.lastServer)
    }

    @Test fun userInfoSuccessAndFailureStates() = runBlocking {
        val fake = Fake()
        val holder = SponsorBlockSettingsStateHolder(fake)
        holder.loadUserInfo("https://a.example", "0123456789abcdef0123456789abcdef")
        assertEquals(SponsorUserInfo(3, 12, 4.5), holder.state.value.userInfo)
        assertNull(holder.state.value.userInfoError)
        assertFalse(holder.state.value.userInfoLoading)
        fake.info = Outcome.Failure(AppError.Network("offline"))
        holder.loadUserInfo("https://a.example", "0123456789abcdef0123456789abcdef")
        assertNull(holder.state.value.userInfo)
        assertEquals("获取失败，点按重试", holder.state.value.userInfoError)
        // 空用户 ID 不发请求。
        val before = fake.infoCalls
        holder.loadUserInfo("https://a.example", "")
        assertEquals(before, fake.infoCalls)
        assertTrue(holder.state.value.userInfoError != null)
    }
}
