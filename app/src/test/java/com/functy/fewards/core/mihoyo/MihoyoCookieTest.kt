package com.functy.fewards.core.mihoyo

import com.functy.fewards.data.repository.AccountRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject

class MihoyoCookieTest {

    private val v2 = "stoken=v2_abc; mid=xyz123; account_id=10001; cookie_token=tok"

    @Test
    fun parseCookieRequiresStokenAndUid() {
        val parsed = MihoyoApi.parseCookie(v2)!!
        assertEquals("v2_abc", parsed.stoken)
        assertEquals("10001", parsed.stuid)
        assertEquals("xyz123", parsed.mid)
    }

    @Test
    fun parseCookieRejectsMissingStoken() {
        assertNull(MihoyoApi.parseCookie("account_id=1; mid=x"))
    }

    @Test
    fun parseCookieRejectsMissingUid() {
        assertNull(MihoyoApi.parseCookie("stoken=v2_abc; mid=x"))
    }

    @Test
    fun parseCookieAcceptsWebCredentialsWithoutStoken() {
        val parsed = MihoyoApi.parseCookie(
            "ltuid=10001; ltoken_v2=v2_lt; cookie_token_v2=v2_ct; ltmid_v2=xyz123"
        )
        assertNotNull(parsed)
        assertEquals("", parsed!!.stoken)
        assertEquals("10001", parsed.stuid)
        assertEquals("xyz123", parsed.mid)
        assertTrue(MihoyoApi.hasLToken(parsed.cookie))
        assertTrue(MihoyoApi.hasCookieToken(parsed.cookie))
    }

    @Test
    fun parseCookieRejectsUidWithoutSessionToken() {
        assertNull(MihoyoApi.parseCookie("ltuid=10001; mid=xyz123"))
    }

    @Test
    fun parseCookieUsesMidForStableAccountId() {
        val first = MihoyoApi.parseCookie("stoken=v2_abc; account_id=10001; mid=xyz123")!!
        val second = MihoyoApi.parseCookie("stoken=v2_abc; account_id=10001; mid=xyz123")!!
        assertEquals("mhy_xyz123", first.id)
        assertEquals(first.id, second.id)
    }

    @Test
    fun guessUidFallsBackThroughKnownKeys() {
        assertEquals("9", MihoyoApi.guessUid("ltuid=9"))
        assertEquals("8", MihoyoApi.guessUid("stuid=8"))
        assertEquals("7", MihoyoApi.guessUid("login_uid=7"))
    }

    @Test
    fun stokenCookieRequiresMidForV2() {
        val account = AccountRepository.MihoyoAccount(
            id = "1", nickname = "n", stoken = "v2_abc", stuid = "10001", mid = "", cookie = ""
        )
        val err = runCatching { MihoyoApi.stokenCookie(account) }.exceptionOrNull()
        assertTrue(err is IllegalArgumentException)
        assertTrue(err!!.message!!.contains("mid"))
    }

    @Test
    fun stokenCookieEmitsStuidStokenMid() {
        val account = AccountRepository.MihoyoAccount(
            id = "1", nickname = "n", stoken = "v2_abc", stuid = "10001", mid = "xyz123", cookie = v2
        )
        assertEquals("stuid=10001;stoken=v2_abc;mid=xyz123", MihoyoApi.stokenCookie(account))
    }

    @Test
    fun replaceCookieTokenKeepsOtherFields() {
        val api = MihoyoApi(okhttp3.OkHttpClient())
        val next = api.replaceOrAppendCookieValue(v2, "cookie_token", "NEW")
        assertTrue(next.contains("cookie_token=NEW"))
        assertTrue(next.contains("stoken=v2_abc"))
    }

    @Test
    fun parseSetCookieDropsAttributes() {
        val cookies = MihoyoApi.parseSetCookie(
            listOf(
                "ltoken_v2=v2_abc==; Path=/; Domain=.miyoushe.com; Secure",
                "ltuid_v2=12345; Path=/",
            )
        )
        assertEquals("v2_abc==", cookies["ltoken_v2"])
        assertEquals("12345", cookies["ltuid_v2"])
        assertFalse(cookies.containsKey("Path"))
        assertFalse(cookies.containsKey("Secure"))
    }

    @Test
    fun extractWebQrCredentialsFromSetCookieAndUserInfo() {
        val json = JSONObject("""{"data":{"user_info":{"aid":"10001","mid":"xyz123"}}}""")
        val cookies = MihoyoApi.extractQrCredentials(
            json,
            listOf(
                "ltoken_v2=v2_lt==; Path=/; Domain=.miyoushe.com; Secure",
                "cookie_token_v2=v2_ct==; Path=/",
            ),
        )
        assertEquals("v2_lt==", cookies["ltoken_v2"])
        assertEquals("v2_lt==", cookies["ltoken"])
        assertEquals("v2_ct==", cookies["cookie_token_v2"])
        assertEquals("v2_ct==", cookies["cookie_token"])
        assertEquals("10001", cookies["ltuid"])
        assertEquals("10001", cookies["account_id"])
        assertEquals("10001", cookies["account_id_v2"])
        assertEquals("xyz123", cookies["ltmid_v2"])
        assertEquals("xyz123", cookies["account_mid_v2"])
        assertTrue(MihoyoApi.hasLToken(MihoyoApi.cookieHeader(cookies)))
    }

    @Test
    fun extractAppQrTokensByTokenType() {
        val json = JSONObject(
            """{"data":{"tokens":[
                {"token_type":1,"token":"v2_st"},
                {"token_type":2,"token":"v2_lt"},
                {"token_type":4,"token":"v2_ct"}
            ],"user_info":{"aid":"10001","mid":"xyz123"}}}"""
        )
        val cookies = MihoyoApi.extractQrCredentials(json, emptyList())
        assertEquals("v2_st", cookies["stoken_v2"])
        assertEquals("v2_lt", cookies["ltoken_v2"])
        assertEquals("v2_ct", cookies["cookie_token_v2"])
        assertEquals("10001", cookies["stuid"])
        assertEquals("xyz123", cookies["mid"])
    }

    @Test
    fun extractInlineCookieArrayIsAccepted() {
        val json = JSONObject(
            """{"data":{"cookies":["ltoken_v2=v2_lt; Path=/","cookie_token_v2=v2_ct"],
                "user_info":{"aid":"10001","mid":"xyz123"}}}"""
        )
        val cookies = MihoyoApi.extractQrCredentials(json, emptyList())
        assertEquals("v2_lt", cookies["ltoken_v2"])
        assertEquals("v2_ct", cookies["cookie_token_v2"])
    }

    @Test
    fun appCookiePrefersStokenForAppEndpoints() {
        val account = AccountRepository.MihoyoAccount(
            id = "1",
            nickname = "n",
            stoken = "v2_st",
            stuid = "10001",
            mid = "xyz123",
            cookie = "ltuid=10001; ltoken_v2=v2_lt; ltmid_v2=xyz123",
        )
        val cookie = MihoyoApi.appCookie(account)
        assertTrue(cookie.contains("stoken=v2_st"))
        assertTrue(cookie.contains("stuid=10001"))
        assertTrue(cookie.contains("mid=xyz123"))
        assertFalse(cookie.contains("ltoken_v2"))
    }

    @Test
    fun appCookieFallsBackToWebCookieWithoutStoken() {
        val account = AccountRepository.MihoyoAccount(
            id = "1",
            nickname = "n",
            stoken = "",
            stuid = "10001",
            mid = "xyz123",
            cookie = "ltuid=10001; ltoken_v2=v2_lt; ltmid_v2=xyz123",
        )
        val cookie = MihoyoApi.appCookie(account)
        assertTrue(cookie.contains("ltoken_v2=v2_lt"))
        assertFalse(cookie.contains("stoken="))
    }

    @Test
    fun appCookieFallsBackToStokenWhenWebSessionMissing() {
        val account = AccountRepository.MihoyoAccount(
            id = "1",
            nickname = "n",
            stoken = "v2_st",
            stuid = "10001",
            mid = "xyz123",
            cookie = "ltoken=; luid=10001",
        )
        val cookie = MihoyoApi.appCookie(account)
        assertTrue(cookie.contains("stuid=10001"))
        assertTrue(cookie.contains("stoken=v2_st"))
        assertTrue(cookie.contains("mid=xyz123"))
    }

    @Test
    fun mergeCookieHeadersKeepsBaseAndAddsFetchedTokens() {
        val merged = MihoyoApi.mergeCookieHeaders(
            "stoken=v2_st; ltoken=old; ltuid=10001",
            "cookie_token=new; ltoken_v2=v2_lt",
        )
        assertTrue(merged.contains("stoken=v2_st"))
        assertTrue(merged.contains("ltoken=old"))
        assertTrue(merged.contains("cookie_token=new"))
        assertTrue(merged.contains("ltoken_v2=v2_lt"))
    }

    @Test
    fun buildFetchedWebCookieInterpolatesV2Tokens() {
        val cookie = MihoyoApi.buildFetchedWebCookie(
            stuid = "10001",
            mid = "xyz123",
            cookieToken = "tok_real",
            ltoken = "lt_real",
        )
        assertTrue(cookie.contains("cookie_token_v2=tok_real"))
        assertTrue(!cookie.contains("cookie_token=${'$'}cookie_token"))
        assertTrue(cookie.contains("ltoken_v2=lt_real"))
        assertTrue(cookie.contains("account_id_v2=10001"))
        assertTrue(cookie.contains("account_mid_v2=xyz123"))
        assertEquals("tok_real", MihoyoApi.cookieValue(cookie, "cookie_token_v2"))
        assertEquals("lt_real", MihoyoApi.cookieValue(cookie, "ltoken_v2"))
    }

    @Test
    fun buildFetchedWebCookieOmitsEmptyTokens() {
        val cookie = MihoyoApi.buildFetchedWebCookie(
            stuid = "10001",
            mid = "xyz123",
            cookieToken = "",
            ltoken = "",
        )
        assertTrue(!cookie.contains("cookie_token="))
        assertTrue(!cookie.contains("ltoken="))
        assertTrue(cookie.contains("ltuid_v2=10001"))
        assertTrue(cookie.contains("ltmid_v2=xyz123"))
    }

    @Test
    fun buildExchangeBodyUsesExactBodyForSigning() {
        val body = MihoyoApi.buildExchangeBody("v2_st", "xyz123", 4)
        assertEquals(
            """{"dst_token_type":4,"src_token":{"token":"v2_st","token_type":1},"mid":"xyz123"}""",
            body,
        )
        val alternate = MihoyoApi.buildExchangeBody("v2_st", "xyz123", 2, midFirst = true)
        assertEquals(
            """{"mid":"xyz123","dst_token_type":2,"src_token":{"token_type":1,"token":"v2_st"}}""",
            alternate,
        )
    }
}
