package com.aritxonly.bdfun.infra.bili

import com.aritxonly.bdfun.core.model.user.UserProfile

internal fun BiliApiContext.savedAccounts(): List<SavedAccount> = accounts.accounts()

/** 登录成功 / 资料刷新后把当前会话写入账号列表并标为当前账号。 */
internal fun BiliApiContext.rememberAccount(profile: UserProfile) {
    if (!isLoggedIn || profile.mid <= 0L) return
    val cookies = cookieJar.exportSession()
    if (cookies.isBlank()) return
    val existing = accounts.accounts().firstOrNull { it.mid == profile.mid }
    accounts.save(
        SavedAccount(
            mid = profile.mid,
            uname = profile.name.ifBlank { existing?.uname.orEmpty() },
            face = profile.face.ifBlank { existing?.face.orEmpty() },
            cookies = cookies,
            updatedAt = System.currentTimeMillis(),
        ),
    )
    accounts.setActiveMid(profile.mid)
}

/** 切换账号：先把当前登录会话写回列表，再整体换入目标账号的 Cookie。 */
internal fun BiliApiContext.switchAccount(mid: Long): Boolean {
    if (mid <= 0L) return false
    if (mid == cookieJar.mid) {
        accounts.setActiveMid(mid)
        return true
    }
    val saved = accounts.accounts()
    val currentMid = cookieJar.mid
    if (currentMid > 0L && cookieJar.hasSession) {
        val current = saved.firstOrNull { it.mid == currentMid }
        accounts.save(
            SavedAccount(
                mid = currentMid,
                uname = current?.uname.orEmpty(),
                face = current?.face.orEmpty(),
                cookies = cookieJar.exportSession(),
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }
    val target = saved.firstOrNull { it.mid == mid } ?: return false
    cookieJar.importSession(target.cookies)
    accounts.setActiveMid(mid)
    wbiSigner.clear()
    return true
}

internal fun BiliApiContext.removeAccount(mid: Long) {
    if (mid <= 0L) return
    if (mid == cookieJar.mid) logout()
    accounts.remove(mid)
}

internal fun BiliApiContext.setPrivacyMode(enabled: Boolean) {
    accounts.privacyMode = enabled
}

internal fun BiliApiContext.anonymousBuvid(): String = anonymousJar.value("buvid3")

internal fun BiliApiContext.resetAnonymousIdentity() {
    anonymousJar.clear()
    anonymousBuvidRetryAt = 0L
}
