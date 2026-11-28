package com.functy.fewards.core.mihoyo

import com.functy.fewards.data.repository.AccountRepository

/**
 * 凭据可用后立刻补全米游社昵称 / 头像（不再等到点「开始执行」）。
 */
object MihoyoProfileHydrator {

    private val attempted = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun needsHydration(account: AccountRepository.MihoyoAccount): Boolean =
        account.avatarUrl.isEmpty() || account.nickname.startsWith("账号")

    fun markAttempted(id: String): Boolean = attempted.add(id)

    suspend fun hydrate(
        api: MihoyoApi,
        account: AccountRepository.MihoyoAccount,
    ): AccountRepository.MihoyoAccount {
        var fixed = account
        val stoken = MihoyoApi.stokenOf(account)
        val canTryExchange = stoken.isNotEmpty() &&
            (!MihoyoApi.hasCookieToken(account.cookie) || !MihoyoApi.hasLToken(account.cookie))
        if (canTryExchange) {
            val deviceId = MihoyoApi.deviceIdOf(account)
            val deviceFp = MihoyoApi.deviceFpOf(account)
            val full = api.fetchWebCookie(stoken, account.stuid, account.mid, deviceId, deviceFp)
            if (full != null) {
                fixed = fixed.copy(cookie = MihoyoApi.mergeCookieHeaders(fixed.cookie, full))
            }
        }
        val deviceId = MihoyoApi.deviceIdOf(fixed)
        val deviceFp = MihoyoApi.deviceFpOf(fixed)
        val info = (if (MihoyoApi.stokenOf(fixed).isNotEmpty()) {
            api.fetchUserInfo(MihoyoApi.stokenOf(fixed), fixed.stuid, fixed.mid, deviceId, deviceFp)
        } else null) ?: api.fetchUserInfoByCookie(fixed.cookie, fixed.stuid, deviceId, deviceFp) ?: return fixed
        if (info.nickname.isNotEmpty() && (fixed.nickname.startsWith("账号") || fixed.nickname.isEmpty())) {
            fixed = fixed.copy(nickname = info.nickname)
        }
        if (info.avatarUrl.isNotEmpty() && fixed.avatarUrl.isEmpty()) {
            fixed = fixed.copy(avatarUrl = info.avatarUrl)
        }
        return fixed
    }
}
