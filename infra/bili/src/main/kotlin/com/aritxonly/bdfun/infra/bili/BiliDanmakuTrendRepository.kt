package com.aritxonly.bdfun.infra.bili

import com.aritxonly.bdfun.core.domain.DanmakuTrendRepository

class BiliDanmakuTrendRepository(private val backend: BiliBackend) : DanmakuTrendRepository {
    override suspend fun trend(aid: Long, bvid: String, cid: Long) = biliOutcome { backend.danmakuTrend(aid, bvid, cid) }
}
