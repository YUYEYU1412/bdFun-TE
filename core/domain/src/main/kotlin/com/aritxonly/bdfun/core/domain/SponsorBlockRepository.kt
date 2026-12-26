package com.aritxonly.bdfun.core.domain

import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.model.video.SponsorUserInfo

/** 空降助手服务器端口：片段查询走 [SponsorRepository]，这里是在设置页与跳过上报用到的其余接口。 */
interface SponsorBlockRepository {
    /** `GET /api/ready`：服务器可用返回 true。 */
    suspend fun ready(server: String): Boolean
    /** `GET /api/userInfo`：当前用户 ID 的提交与节省统计。 */
    suspend fun userInfo(server: String, userId: String): Outcome<SponsorUserInfo>
    /** `POST /api/viewedVideoSponsorTime`：上报一次跳过，用于社区统计。 */
    suspend fun markViewed(server: String, uuid: String): Outcome<Unit>
}
