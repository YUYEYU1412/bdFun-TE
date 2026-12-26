package com.aritxonly.bdfun.feature.video.application

import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.domain.DanmakuTrendRepository
import com.aritxonly.bdfun.core.model.video.DanmakuTrend
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DanmakuTrendState(
    val bvid: String = "",
    val cid: Long = 0L,
    val trend: DanmakuTrend = DanmakuTrend.Empty,
)

/**
 * 高能进度条数据按「视频 + 分 P」加载：切换分 P 先清空旧曲线，请求返回时若已切走或关掉开关则丢弃结果。
 */
class DanmakuTrendStateHolder(private val trends: DanmakuTrendRepository) {
    private val mutableState = MutableStateFlow(DanmakuTrendState())
    val state = mutableState.asStateFlow()
    private var revision = 0L

    suspend fun load(aid: Long, bvid: String, cid: Long, enabled: Boolean) {
        val version = ++revision
        if (!enabled || aid <= 0L || bvid.isBlank() || cid <= 0L) {
            mutableState.value = DanmakuTrendState(bvid, cid)
            return
        }
        val current = mutableState.value
        // 同一分 P 已经拿到可用曲线就不再重复请求（控件显隐、开关来回切都不重拉）。
        if (current.bvid == bvid && current.cid == cid && current.trend.usable) return
        if (current.bvid != bvid || current.cid != cid) mutableState.value = DanmakuTrendState(bvid, cid)
        val result = trends.trend(aid, bvid, cid)
        if (version != revision) return
        val trend = (result as? Outcome.Success)?.value ?: DanmakuTrend.Empty
        mutableState.value = DanmakuTrendState(bvid, cid, trend)
    }
}
