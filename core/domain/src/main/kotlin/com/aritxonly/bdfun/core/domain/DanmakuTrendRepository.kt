package com.aritxonly.bdfun.core.domain

import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.model.video.DanmakuTrend

/** 高能进度条：按视频与分 P 返回弹幕活跃度曲线。 */
interface DanmakuTrendRepository {
    /** 暂无数据（弹幕不足、番剧等）返回 [DanmakuTrend.Empty]，不视为失败。 */
    suspend fun trend(aid: Long, bvid: String, cid: Long): Outcome<DanmakuTrend>
}
