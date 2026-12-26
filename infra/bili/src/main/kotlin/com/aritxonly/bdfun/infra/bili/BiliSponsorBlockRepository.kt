package com.aritxonly.bdfun.infra.bili

import com.aritxonly.bdfun.core.domain.SponsorBlockRepository

/** 空降助手服务器状态、个人统计与跳过上报；服务器地址由调用方传入。 */
class BiliSponsorBlockRepository(private val backend: BiliBackend) : SponsorBlockRepository {
    override suspend fun ready(server: String): Boolean = runCatching { backend.sponsorServerReady(server) }.getOrDefault(false)
    override suspend fun userInfo(server: String, userId: String) = biliOutcome { backend.sponsorUserInfo(server, userId) }
    override suspend fun markViewed(server: String, uuid: String) = biliOutcome { backend.sponsorMarkViewed(server, uuid) }
}
