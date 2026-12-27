package com.functy.fewards.core.mihoyo

/**
 * 米游社接口常量与业务映射。移植自 MiyoQian constants.py。
 * 接口地址 / act_id 可根据实际抓包微调。
 */
object MihoyoConstants {

    const val TAKUMI_API = "https://api-takumi.mihoyo.com"
    const val BBS_API = "https://bbs-api.miyoushe.com"
    const val PASSPORT_API = "https://passport-api.mihoyo.com"
    const val PASSPORT_WEB_API = "https://passport-api.miyoushe.com"
    const val ZZZ_ACT_API = "https://act-nap-api.mihoyo.com"

    const val ACCOUNT_ROLES_URL = "$TAKUMI_API/binding/api/getUserGameRolesByCookie"

    /**
     * 签到接口按游戏分路径：/event/luna/<signgame>/...，并且必须带同名的 x-rpc-signgame 头。
     * 旧的不带游戏段的 /event/luna/... 正在灰度下线，部分账号会返回 -500001。
     */
    private fun lunaHome(api: String, signgame: String) = "$api/event/luna/$signgame/home?lang=zh-cn"
    private fun lunaInfo(api: String, signgame: String) = "$api/event/luna/$signgame/info?lang=zh-cn"
    private fun lunaSign(api: String, signgame: String) = "$api/event/luna/$signgame/sign"

    const val BBS_TASKS_URL = "$BBS_API/apihub/wapi/getUserMissionsState"
    const val BBS_SIGN_URL = "$BBS_API/apihub/app/api/signIn"
    const val BBS_POST_LIST_URL = "$BBS_API/post/api/getForumPostList"
    const val BBS_DETAIL_URL = "$BBS_API/post/api/getPostFull"
    const val BBS_SHARE_URL = "$BBS_API/apihub/api/getShareConf"
    const val BBS_LIKE_URL = "$BBS_API/post/api/post/upvote"
    const val BBS_CREATE_VERIFICATION_URL = "$BBS_API/misc/api/createVerification?is_high=true"
    const val BBS_VERIFY_VERIFICATION_URL = "$BBS_API/misc/api/verifyVerification"

    const val LTOKEN_BY_STOKEN_URL = "$PASSPORT_API/account/auth/api/getLTokenBySToken"
    const val COOKIE_TOKEN_BY_STOKEN_URL = "$PASSPORT_API/account/auth/api/getCookieAccountInfoBySToken"
    const val COOKIE_TOKEN_REFRESH_URL = "$TAKUMI_API/auth/api/getCookieAccountInfoBySToken"

    const val QRCODE_FETCH_URL = "$PASSPORT_API/account/ma-cn-passport/app/createQRLogin"
    const val QRCODE_QUERY_URL = "$PASSPORT_API/account/ma-cn-passport/app/queryQRLoginStatus"
    const val WEB_QRCODE_FETCH_URL = "$PASSPORT_WEB_API/account/ma-cn-passport/web/createQRLogin"
    const val WEB_QRCODE_QUERY_URL = "$PASSPORT_WEB_API/account/ma-cn-passport/web/queryQRLoginStatus"

    /** 2026-11-20 后唯一可用的 SToken → V2 凭据通道。 */
    const val TOKEN_EXCHANGE_URL = "$PASSPORT_API/account/ma-cn-session/app/exchange"

    // 六游戏常量表（MiyoQian 原值）
    data class Game(
        val key: String,
        val name: String,
        val role: String,
        val gameBiz: String,
        val actId: String,
        val homeUrl: String,
        val infoUrl: String,
        val signUrl: String,
        val extraHeaders: Map<String, String>,
    )

    val GAMES: Map<String, Game> = listOf(
        Game(
            "genshin", "原神", "旅行者", "hk4e_cn", "e202311201442471",
            lunaHome(TAKUMI_API, "hk4e"), lunaInfo(TAKUMI_API, "hk4e"), lunaSign(TAKUMI_API, "hk4e"),
            mapOf("x-rpc-signgame" to "hk4e")
        ),
        Game(
            "starrail", "崩坏：星穹铁道", "开拓者", "hkrpg_cn", "e202304121516551",
            lunaHome(TAKUMI_API, "hkrpg"), lunaInfo(TAKUMI_API, "hkrpg"), lunaSign(TAKUMI_API, "hkrpg"),
            mapOf("x-rpc-signgame" to "hkrpg")
        ),
        Game(
            "zzz", "绝区零", "绳匠", "nap_cn", "e202406242138391",
            lunaHome(ZZZ_ACT_API, "zzz"), lunaInfo(ZZZ_ACT_API, "zzz"), lunaSign(ZZZ_ACT_API, "zzz"),
            mapOf("x-rpc-signgame" to "zzz")
        ),
        Game(
            "honkai3rd", "崩坏3", "舰长", "bh3_cn", "e202306201626331",
            lunaHome(TAKUMI_API, "bh3"), lunaInfo(TAKUMI_API, "bh3"), lunaSign(TAKUMI_API, "bh3"),
            mapOf("x-rpc-signgame" to "bh3")
        ),
        Game(
            "tears", "未定事件簿", "律师", "nxx_cn", "e202202251749321",
            lunaHome(TAKUMI_API, "nxx"), lunaInfo(TAKUMI_API, "nxx"), lunaSign(TAKUMI_API, "nxx"),
            mapOf("x-rpc-signgame" to "nxx")
        ),
        Game(
            "honkai2", "崩坏学园2", "玩家", "bh2_cn", "e202203291431091",
            lunaHome(TAKUMI_API, "bh2"), lunaInfo(TAKUMI_API, "bh2"), lunaSign(TAKUMI_API, "bh2"),
            mapOf("x-rpc-signgame" to "bh2")
        ),
    ).associateBy { it.key }

    /** 实际执行签到的游戏；GAMES 全表仍保留 act_id 映射。 */
    val SIGN_GAME_KEYS: List<String> = listOf("genshin", "starrail", "zzz")

    // 分区表：gids（社区签到）↔ forum_id（帖子列表）
    data class Forum(val gids: String, val forumId: String, val name: String)

    val BBS_FORUMS: Map<Int, Forum> = mapOf(
        1 to Forum("1", "1", "崩坏3"),
        2 to Forum("2", "26", "原神"),
        3 to Forum("3", "30", "崩坏2"),
        4 to Forum("4", "37", "未定事件簿"),
        5 to Forum("5", "34", "大别野"),
        6 to Forum("6", "52", "崩坏：星穹铁道"),
        8 to Forum("8", "57", "绝区零"),
    )

    /** 社区签到分区：5=大别野，2=原神。看帖取第一个分区。 */
    val BBS_SIGN_FORUM_GIDS: List<Int> = listOf(5, 2)

    // mission 映射：58=社区签到 59=看帖 60=点赞 61=分享
    const val MISSION_SIGN = 58
    const val MISSION_READ = 59
    const val MISSION_LIKE = 60
    const val MISSION_SHARE = 61

    const val READ_COUNT = 3
    const val LIKE_COUNT = 5
    const val SHARE_COUNT = 1

    // retcode
    const val RET_OK = 0
    const val RET_COOKIE_EXPIRED = -100
    const val RET_ALREADY_SIGNED = -5003
    const val RET_CAPTCHA = 1034
    const val RET_QR_EXPIRED = -3501
    const val RET_QR_CANCELLED = -3505

    /** 服务端表示登录态已失效的 retcode；要重新扫码，不能当普通业务失败。 */
    val LOGIN_EXPIRED_RETCODES = setOf(-100, -111, 10001, 10010)

    /** 会话有效，但该账号在这个游戏没有绑定角色。 */
    val NOT_BOUND_RETCODES = setOf(-1002, 1016)

    /** 米游社已停用 App 通道 SToken 换取签到凭据的返回码。 */
    val STOKEN_EXCHANGE_RETIRED_RETCODES = setOf(-464, -5300, 1002)

    const val STOKEN_COOKIE_URL = "https://api-takumi.mihoyo.com/auth/api/getCookieAccountInfoBySToken"
}
