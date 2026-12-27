package com.functy.fewards.core.mihoyo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** API 契约钉：改 act_id / 域名 / 路径必须同步改测试，避免静默过期。 */
class MihoyoConstantsContractTest {

    @Test
    fun sixGamesPresentWithActIds() {
        assertEquals(6, MihoyoConstants.GAMES.size)
        assertEquals("e202311201442471", MihoyoConstants.GAMES.getValue("genshin").actId)
        assertEquals("e202304121516551", MihoyoConstants.GAMES.getValue("starrail").actId)
        assertEquals("e202406242138391", MihoyoConstants.GAMES.getValue("zzz").actId)
        assertEquals("e202306201626331", MihoyoConstants.GAMES.getValue("honkai3rd").actId)
        assertEquals("e202202251749321", MihoyoConstants.GAMES.getValue("tears").actId)
        assertEquals("e202203291431091", MihoyoConstants.GAMES.getValue("honkai2").actId)
    }

    @Test
    fun signTargetsStayOnDefaultThreeGamesAndTwoForums() {
        assertEquals(listOf("genshin", "starrail", "zzz"), MihoyoConstants.SIGN_GAME_KEYS)
        assertEquals(listOf(5, 2), MihoyoConstants.BBS_SIGN_FORUM_GIDS)
        assertTrue(MihoyoConstants.SIGN_GAME_KEYS.all { it in MihoyoConstants.GAMES })
        assertTrue(MihoyoConstants.BBS_SIGN_FORUM_GIDS.all { it in MihoyoConstants.BBS_FORUMS })
    }

    @Test
    fun zzzUsesNapHost() {
        val zzz = MihoyoConstants.GAMES.getValue("zzz")
        assertTrue(zzz.signUrl.startsWith(MihoyoConstants.ZZZ_ACT_API))
        assertEquals("zzz", zzz.extraHeaders["x-rpc-signgame"])
    }

    @Test
    fun lunaEndpointsArePerGameAndCarrySigngameHeader() {
        val signgames = mapOf(
            "genshin" to "hk4e",
            "starrail" to "hkrpg",
            "zzz" to "zzz",
            "honkai3rd" to "bh3",
            "tears" to "nxx",
            "honkai2" to "bh2",
        )
        signgames.forEach { (key, signgame) ->
            val game = MihoyoConstants.GAMES.getValue(key)
            assertTrue("$key home", game.homeUrl.contains("/event/luna/$signgame/home?lang=zh-cn"))
            assertTrue("$key info", game.infoUrl.contains("/event/luna/$signgame/info?lang=zh-cn"))
            assertTrue("$key sign", game.signUrl.endsWith("/event/luna/$signgame/sign"))
            assertEquals("$key x-rpc-signgame", signgame, game.extraHeaders["x-rpc-signgame"])
        }
    }

    @Test
    fun cookieRefreshUsesLegacySTokenPath() {
        assertTrue(MihoyoConstants.STOKEN_COOKIE_URL.contains("getCookieAccountInfoBySToken"))
        assertTrue(MihoyoConstants.COOKIE_TOKEN_BY_STOKEN_URL.contains("getCookieAccountInfoBySToken"))
    }

    @Test
    fun webQrUsesMiyoushePassportChannel() {
        assertTrue(MihoyoConstants.WEB_QRCODE_FETCH_URL.startsWith(MihoyoConstants.PASSPORT_WEB_API))
        assertTrue(MihoyoConstants.WEB_QRCODE_FETCH_URL.endsWith("/web/createQRLogin"))
        assertTrue(MihoyoConstants.WEB_QRCODE_QUERY_URL.endsWith("/web/queryQRLoginStatus"))
    }

    @Test
    fun tokenExchangeUsesMaCnSessionAppExchange() {
        assertEquals(
            "https://passport-api.mihoyo.com/account/ma-cn-session/app/exchange",
            MihoyoConstants.TOKEN_EXCHANGE_URL,
        )
    }

    @Test
    fun bbsMissionIdsMatchMiyoQian() {
        assertEquals(58, MihoyoConstants.MISSION_SIGN)
        assertEquals(59, MihoyoConstants.MISSION_READ)
        assertEquals(60, MihoyoConstants.MISSION_LIKE)
        assertEquals(61, MihoyoConstants.MISSION_SHARE)
        assertEquals(3, MihoyoConstants.READ_COUNT)
        assertEquals(5, MihoyoConstants.LIKE_COUNT)
        assertEquals(1, MihoyoConstants.SHARE_COUNT)
    }

    @Test
    fun workBuddyPathsStayOnCopilotBillingMeter() {
        assertEquals("https://copilot.tencent.com", com.functy.fewards.core.workbuddy.WorkBuddyEngine.API_BASE)
        assertEquals("/billing/meter/checkin-status", com.functy.fewards.core.workbuddy.WorkBuddyEngine.PATH_STATUS)
        assertEquals("/billing/meter/daily-checkin", com.functy.fewards.core.workbuddy.WorkBuddyEngine.PATH_DAILY)
    }
}
