package com.functy.fewards.core.mihoyo

import com.functy.fewards.data.repository.AccountRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MihoyoOutcomeTest {

    @Test
    fun alreadySignedRetcodeIsSuccess() {
        assertTrue(MihoyoEngine.isAlreadyDoneRet(MihoyoConstants.RET_ALREADY_SIGNED, ""))
    }

    @Test
    fun alreadySignedMessageIsSuccess() {
        assertTrue(MihoyoEngine.isAlreadyDoneRet(-1, "已签到"))
        assertTrue(MihoyoEngine.isAlreadyDoneRet(-1, "already signed"))
    }

    @Test
    fun okRetcodeIsNotAlreadyDone() {
        assertFalse(MihoyoEngine.isAlreadyDoneRet(MihoyoConstants.RET_OK, "ok"))
    }

    @Test
    fun cookieExpiredAndCaptchaFlags() {
        assertTrue(MihoyoEngine.isCookieExpired(MihoyoConstants.RET_COOKIE_EXPIRED))
        assertFalse(MihoyoEngine.isCookieExpired(0))
        assertTrue(MihoyoEngine.isCaptcha(MihoyoConstants.RET_CAPTCHA))
        assertFalse(MihoyoEngine.isCaptcha(0))
    }

    @Test
    fun loginExpiredCoversServerVariants() {
        listOf(-100, -111, 10001, 10010).forEach { code ->
            assertTrue("retcode $code 应视为登录失效", MihoyoEngine.isCookieExpired(code))
        }
    }

    @Test
    fun notBoundIsNotLoginExpired() {
        listOf(-1002, 1016).forEach { code ->
            assertTrue("retcode $code 应视为未绑定角色", MihoyoEngine.isNotBound(code))
            assertFalse("retcode $code 不应视为登录失效", MihoyoEngine.isCookieExpired(code))
        }
    }

    @Test
    fun bbsIdleWhenCanGetPointsZero() {
        assertTrue(MihoyoEngine.isBbsIdle(0))
        assertFalse(MihoyoEngine.isBbsIdle(1))
    }

    @Test
    fun refreshBeforeRunNeedsStoken() {
        val withStoken = AccountRepository.MihoyoAccount(
            id = "1", nickname = "n", stoken = "v2_st", stuid = "10001", mid = "m", cookie = "ltuid=10001"
        )
        val noStoken = withStoken.copy(stoken = "", cookie = "ltuid=10001; ltoken_v2=v2_lt")
        assertTrue(MihoyoEngine.shouldRefreshBeforeRun(withStoken))
        assertFalse(MihoyoEngine.shouldRefreshBeforeRun(noStoken))
    }
}
