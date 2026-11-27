package com.functy.fewards.core.mihoyo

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
}
