package com.aritxonly.bdfun.feature.account.application

import com.aritxonly.bdfun.data.BiliApi
import com.aritxonly.bdfun.infra.bili.SavedAccount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AccountCenterState(
    val accounts: List<SavedAccount> = emptyList(),
    val activeMid: Long = 0L,
    val privacyMode: Boolean = false,
    val anonymousBuvid: String = "",
    val loggedIn: Boolean = false,
)

/**
 * 账号管理页状态：多账号切换/删除、隐私模式开关与匿名身份。
 * 所有写操作都落到 BiliApi（CookieJar + BiliAccountStore），切号后刷新会话资料让全 App 的 identity 跟着变。
 */
class AccountCenterStateHolder(
    private val backend: BiliApi,
    private val refreshSession: suspend () -> Unit,
    private val userMid: () -> Long? = { null },
) {
    private val mutable = MutableStateFlow(AccountCenterState())
    val state = mutable.asStateFlow()

    fun refresh() {
        mutable.value = AccountCenterState(
            accounts = backend.savedAccounts(),
            activeMid = backend.mid,
            privacyMode = backend.privacyMode,
            anonymousBuvid = backend.anonymousBuvid(),
            loggedIn = backend.isLoggedIn,
        )
    }

    /** 切换账号；成功返回 true，并等待会话资料刷新完成。目标账号 Cookie 失效时回退到未登录并返回 false。 */
    suspend fun switchTo(mid: Long): Boolean {
        if (!backend.switchAccount(mid)) { refresh(); return false }
        refreshSession()
        val ok = backend.mid == mid && userMid() == mid
        if (!ok) {
            backend.logout()
            refreshSession()
        }
        refresh()
        return ok
    }

    suspend fun remove(mid: Long) {
        backend.removeAccount(mid)
        refreshSession()
        refresh()
    }

    /** 隐私模式开关：立即落盘并刷新界面；匿名 buvid 的获取放到 [ensureAnonymousIdentity] 后台完成，避免开关卡顿。 */
    fun setPrivacy(enabled: Boolean) {
        backend.privacyMode = enabled
        refresh()
    }

    /** 开启隐私模式后补一次匿名 buvid（账号页展示用）；期间用户又关掉就不再回写。 */
    suspend fun ensureAnonymousIdentity() {
        if (!backend.privacyMode) return
        backend.ensureAnonymousBuvid()
        if (backend.privacyMode) refresh()
    }

    suspend fun resetAnonymous() {
        backend.resetAnonymousIdentity()
        if (backend.privacyMode) backend.ensureAnonymousBuvid()
        refresh()
    }

    suspend fun logout() {
        backend.logout()
        refreshSession()
        refresh()
    }
}
