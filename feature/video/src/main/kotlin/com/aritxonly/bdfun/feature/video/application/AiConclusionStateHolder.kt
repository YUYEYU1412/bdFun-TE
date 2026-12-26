package com.aritxonly.bdfun.feature.video.application

import com.aritxonly.bdfun.core.common.AppError
import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.common.messageOr
import com.aritxonly.bdfun.core.domain.AiConclusionRepository
import com.aritxonly.bdfun.core.model.video.AiConclusion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface AiConclusionUiState {
    data object Idle : AiConclusionUiState
    data class Loading(val bvid: String, val cid: Long) : AiConclusionUiState
    data class Ready(val bvid: String, val cid: Long, val conclusion: AiConclusion) : AiConclusionUiState
    data class Failed(val bvid: String, val cid: Long, val message: String) : AiConclusionUiState
}

/** AI 总结按「稿件 + 分 P」加载：同一分 P 已有结果或正在加载时不重复请求，过期响应直接丢弃。 */
class AiConclusionStateHolder(private val repository: AiConclusionRepository) {
    private val mutable = MutableStateFlow<AiConclusionUiState>(AiConclusionUiState.Idle)
    val state = mutable.asStateFlow()
    private var revision = 0L

    fun reset() {
        revision++
        mutable.value = AiConclusionUiState.Idle
    }

    suspend fun load(bvid: String, cid: Long, upMid: Long, force: Boolean = false) {
        if (bvid.isBlank() || cid <= 0L) {
            mutable.value = AiConclusionUiState.Failed(bvid, cid, "当前视频暂不支持 AI 总结")
            return
        }
        if (!force && sameVideo(mutable.value, bvid, cid)) return
        val version = ++revision
        mutable.value = AiConclusionUiState.Loading(bvid, cid)
        val result = repository.conclusion(bvid, cid, upMid)
        if (version != revision) return
        mutable.value = when (result) {
            is Outcome.Success -> if (result.value.isEmpty) {
                AiConclusionUiState.Failed(bvid, cid, "当前视频暂不支持 AI 总结")
            } else {
                AiConclusionUiState.Ready(bvid, cid, result.value)
            }
            is Outcome.Failure -> AiConclusionUiState.Failed(bvid, cid, aiConclusionErrorText(result.error))
        }
    }

    private fun sameVideo(state: AiConclusionUiState, bvid: String, cid: Long): Boolean = when (state) {
        is AiConclusionUiState.Ready -> state.bvid == bvid && state.cid == cid
        is AiConclusionUiState.Loading -> state.bvid == bvid && state.cid == cid
        else -> false
    }
}

internal fun aiConclusionErrorText(error: AppError): String = when (error) {
    AppError.LoginExpired -> "账号未登录，请先登录后再试"
    else -> error.messageOr("获取 AI 总结失败，请稍后再试")
}
