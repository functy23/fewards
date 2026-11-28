<div align="center">

<img src="../docs/images/app-icon.png" width="112" alt="Fewards" />

# Fewards

**Android 自动签到：米游社（HoYoLAB）、WorkBuddy 与微软积分（Microsoft Rewards），一键跑完全部日常任务。**

[![Fewards](https://img.shields.io/badge/Fewards-AUTO-orange.svg)](https://github.com/functy23/fewards)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%2B-purple.svg?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Top Language](https://img.shields.io/github/languages/top/functy23/fewards?style=flat)](https://github.com/functy23/fewards)
[![Platform](https://img.shields.io/badge/platform-Android%2012%2B-lightgrey.svg?logo=android&logoColor=white)](https://github.com/functy23/fewards)

[![CI](https://img.shields.io/github/actions/workflow/status/functy23/fewards/test.yml?branch=main&label=CI&logo=githubactions&logoColor=white)](https://github.com/functy23/fewards/actions/workflows/test.yml)

[![Release](https://img.shields.io/github/v/release/functy23/fewards?style=flat&logo=github)](https://github.com/functy23/fewards/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/functy23/fewards/total?label=Downloads&logo=github)](https://github.com/functy23/fewards/releases)
[![Stars](https://img.shields.io/github/stars/functy23/fewards?style=flat&logo=github)](https://github.com/functy23/fewards/stargazers)
[![Repo Size](https://img.shields.io/github/repo-size/functy23/fewards?style=flat&logo=github)](https://github.com/functy23/fewards)
[![Contributors](https://img.shields.io/github/contributors/functy23/fewards?color=ee8449&logo=githubsponsors)](https://github.com/functy23/fewards/graphs/contributors)

[Issues](https://github.com/functy23/fewards/issues) • [AGENTS.md](AGENTS.md) • [Releases](https://github.com/functy23/fewards/releases)

[English](../README.md) | **简体中文**
</div>

---

Kotlin + Jetpack Compose，界面全程 **Miuix**（HyperOS 风格）。

<p align="center">
  <img src="docs/screenshots/home-light.png" width="24%" alt="首页（浅色）" />
  <img src="docs/screenshots/account-light.png" width="24%" alt="账号（浅色）" />
  <img src="docs/screenshots/settings-light.png" width="24%" alt="设置（浅色）" />
  <img src="docs/screenshots/theme-light.png" width="24%" alt="主题（浅色）" />
</p>
<p align="center">
  <sub>浅色 · 首页 · 账号 · 设置 · 主题</sub>
</p>

<p align="center">
  <img src="docs/screenshots/home-dark.png" width="24%" alt="首页（深色）" />
  <img src="docs/screenshots/account-dark.png" width="24%" alt="账号（深色）" />
  <img src="docs/screenshots/settings-dark.png" width="24%" alt="设置（深色）" />
  <img src="docs/screenshots/theme-dark.png" width="24%" alt="主题（深色）" />
</p>
<p align="center">
  <sub>深色 · 首页 · 账号 · 设置 · 主题</sub>
</p>

## 下载

到 [Releases](https://github.com/functy23/fewards/releases/latest) 下载最新 `Fewards-<版本>-release.apk`（release + R8）。

## 能做什么

| | |
|---|---|
| **米游社** | 通行证 App 通道扫码登录（SToken，换出 ltoken_v2 + cookie_token_v2）或 Cookie；原神 / 星铁 / 绝区零每日签到；米游币任务（社区签到 / 看帖 / 点赞 / 分享）；验证码策略（默认跳过，可选打码接口） |
| **WorkBuddy** | 微信 / QQ 扫码授权，或粘贴 accessToken / refreshToken 凭据；accessToken 到期自动用 refreshToken 续期，不用重登；每日积分自动签到 |
| **Bing**（微软积分） | 应用内嵌网页登录微软账号（OAuth 授权码 + refresh_token，登录一次长期免重登）；自动领取每日活动卡片 / 更多促销 / 阅读赚分，以及 Bing App 每日连签；并展示积分余额。**只做领取，绝不自动搜索** |

- **多账号** — 米游社、WorkBuddy 与微软积分都支持多个账号，同一账号重复授权按 uid 更新而非新增
- **一条链路** — 首页「开始执行」与控制中心「签到」磁贴走同一套流程，执行中实时进度通知
- **后台可续** — 执行走 WorkManager，进程被杀后仍能跑完
- **本地优先** — 凭据只存本机 SharedPreferences，日志不打印 token / cookie

## 使用

1. **账号** — 右上角「+」添加：米游社扫码或粘贴含 ltoken / cookie_token + uid 的 Cookie（stoken + mid 也兼容）；WorkBuddy 用微信 / QQ 扫码授权，或粘贴 accessToken / refreshToken（账号页复制按钮给出的就是「AccessToken: …」与「RefreshToken: …」两行）；微软积分在应用内网页登录微软账号，或粘贴 refresh_token
2. **设置** — 开关任务分项、验证码策略、通知与完成总览
3. **首页** — 勾选任务 → 开始执行

macOS 想直接取桌面端 token：

```bash
chmod +x scripts/workbuddy-token.sh
./scripts/workbuddy-token.sh
```

## 构建

给用户装的包必须是 **release + R8**：

```bash
./gradlew :app:assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

测试：`./gradlew :app:testDebugUnitTest`

工具链：AGP 9.4.0 / Kotlin 2.4.10 / Compose BOM 2026.08.00 / miuix 0.9.4 / miuix-nav 0.9.4 / minSdk 31 / target 37 / Java 21。

## 架构

```
app/src/main/java/com/functy/fewards/
├── core/mihoyo/          # DS 签名、常量、HTTP、引擎
├── core/workbuddy/       # 签到引擎、扫码授权协议
├── core/bing/            # 微软积分 dapi 客户端、OAuth、领取判定
├── data/repository/      # 设置、账号、配置导入导出
├── ui/screen/            # 主页 / 账号 / 设置 / 主题 / 关于（Miuix）
├── ui/viewmodel/
└── work/                 # WorkManager worker、通知
```

Agent 约定见 [AGENTS.md](AGENTS.md)。

## 接口与参考

- 米游社 DS salt、act_id、地址以 [MiyoQian](https://github.com/Womsxd/MiyoQian) 为准，抓包后可改 `DsSign.kt` / `MihoyoConstants.kt`。登录走通行证 App 扫码通道（`passport-api.mihoyo.com/account/ma-cn-passport/app/createQRLogin`），拿到 SToken 后再调 `passport-api.mihoyo.com/account/ma-cn-session/app/exchange` 换出 `ltoken_v2` / `cookie_token_v2`；旧的 `getCookieAccountInfoBySToken` / `getLTokenBySToken` 已于 2026-11 停用（-464 / 1002），只保留为老账号兜底。社区签到 signIn 只认 SToken，只有网页 Cookie 的账号需要重新用 App 通道扫码
- WorkBuddy 签到：`copilot.tencent.com/billing/meter/*`
- WorkBuddy 扫码授权：`copilot.tencent.com/v2/plugin/auth/state|token` + `/v2/plugin/login/account`（`platform=CLI`；未扫码返回非 0 码，属正常等待）
- 微软积分：OAuth 授权码走 `login.live.com/oauth20_authorize.srf`（公开客户端，`scope=service::prod.rewardsplatform.microsoft.com::MBI_SSL`，回跳 `oauth20_desktop.srf`），之后走 dapi —— `GET prod.rewardsplatform.microsoft.com/dapi/me?channel=SAAndroid&options=511` 与 `POST /dapi/me/activities`（`type:101` + `offerid` 领卡片，`type:103` 为 Bing App 每日连签）。**刻意不做自动搜索**
- 打码接口：POST `{gt, challenge}` → `{validate}`
- UI 参考 [KernelSU manager](https://github.com/tiann/KernelSU) 与 [InstallerX Revived](https://github.com/wxxsfxyzm/InstallerX-Revived)

早期同功能仓库已归档，请只用本仓库：[autofewards](https://github.com/functy23/autofewards)、[autorewards-runner](https://github.com/functy23/autorewards-runner)（Flutter 母本）。

## 免责声明

仅供学习交流，遵守各平台条款；账号风险自负。
