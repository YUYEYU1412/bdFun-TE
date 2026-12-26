package com.aritxonly.bdfun.core.domain

import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.model.video.AiConclusion

/** AI 视频总结：按稿件与当前分 P 请求（需要登录态，B 站侧按账号生成）。 */
interface AiConclusionRepository {
    suspend fun conclusion(bvid: String, cid: Long, upMid: Long): Outcome<AiConclusion>
}
