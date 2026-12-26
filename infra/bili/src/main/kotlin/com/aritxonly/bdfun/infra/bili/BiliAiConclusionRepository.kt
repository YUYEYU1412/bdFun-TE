package com.aritxonly.bdfun.infra.bili

import com.aritxonly.bdfun.core.domain.AiConclusionRepository

class BiliAiConclusionRepository(private val backend: BiliBackend) : AiConclusionRepository {
    override suspend fun conclusion(bvid: String, cid: Long, upMid: Long) =
        biliOutcome { backend.aiConclusion(bvid, cid, upMid) }
}
