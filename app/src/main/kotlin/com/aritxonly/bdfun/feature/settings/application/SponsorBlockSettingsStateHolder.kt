package com.aritxonly.bdfun.feature.settings.application

import com.aritxonly.bdfun.core.common.Outcome
import com.aritxonly.bdfun.core.domain.SponsorBlockRepository
import com.aritxonly.bdfun.core.model.video.SponsorUserInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 空降助手服务器状态检测结果。 */
enum class SponsorServerStatus { Unknown, Checking, Ready, Failed }

internal data class SponsorBlockSettingsUiState(
    val status: SponsorServerStatus = SponsorServerStatus.Unknown,
    val userInfoLoading: Boolean = false,
    val userInfo: SponsorUserInfo? = null,
    val userInfoError: String? = null,
)

/** 「空降助手」设置页的服务器状态与个人统计；只在页面主动检查或点按刷新时发请求。 */
internal class SponsorBlockSettingsStateHolder(private val repository: SponsorBlockRepository) {
    private val mutable = MutableStateFlow(SponsorBlockSettingsUiState())
    val state = mutable.asStateFlow()
    private var statusRevision = 0L
    private var userInfoRevision = 0L

    suspend fun checkStatus(server: String) {
        val version = ++statusRevision
        mutable.update { it.copy(status = SponsorServerStatus.Checking) }
        val ready = repository.ready(server)
        if (version != statusRevision) return
        mutable.update { it.copy(status = if (ready) SponsorServerStatus.Ready else SponsorServerStatus.Failed) }
    }

    suspend fun loadUserInfo(server: String, userId: String) {
        val version = ++userInfoRevision
        if (userId.isBlank()) {
            mutable.update { it.copy(userInfoLoading = false, userInfo = null, userInfoError = "缺少用户 ID") }
            return
        }
        mutable.update { it.copy(userInfoLoading = true, userInfoError = null) }
        val result = repository.userInfo(server, userId)
        if (version != userInfoRevision) return
        mutable.update {
            when (result) {
                is Outcome.Success -> it.copy(userInfoLoading = false, userInfo = result.value, userInfoError = null)
                is Outcome.Failure -> it.copy(userInfoLoading = false, userInfo = null, userInfoError = "获取失败，点按重试")
            }
        }
    }
}
