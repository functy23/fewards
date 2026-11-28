<div align="center">

<img src="docs/images/app-icon.png" width="112" alt="Fewards" />

# Fewards

**Android auto check-in for HoYoLAB (米游社), WorkBuddy and Microsoft Rewards — one tap runs every daily task.**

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

**English** | [简体中文](doc/README_zh-CN.md)
</div>

---

Kotlin + Jetpack Compose, with a **Miuix** UI throughout (HyperOS style).

<p align="center">
  <img src="docs/screenshots/home-light.png" width="24%" alt="Home (light)" />
  <img src="docs/screenshots/account-light.png" width="24%" alt="Accounts (light)" />
  <img src="docs/screenshots/settings-light.png" width="24%" alt="Settings (light)" />
  <img src="docs/screenshots/theme-light.png" width="24%" alt="Theme (light)" />
</p>
<p align="center">
  <sub>Light · Home · Accounts · Settings · Theme</sub>
</p>

<p align="center">
  <img src="docs/screenshots/home-dark.png" width="24%" alt="Home (dark)" />
  <img src="docs/screenshots/account-dark.png" width="24%" alt="Accounts (dark)" />
  <img src="docs/screenshots/settings-dark.png" width="24%" alt="Settings (dark)" />
  <img src="docs/screenshots/theme-dark.png" width="24%" alt="Theme (dark)" />
</p>
<p align="center">
  <sub>Dark · Home · Accounts · Settings · Theme</sub>
</p>

## Download

Download the latest `Fewards-<version>-release.apk` (release + R8) from [Releases](https://github.com/functy23/fewards/releases/latest).

## What it can do

| | |
|---|---|
| **HoYoLAB (米游社)** | QR-code login through the passport App channel (SToken, then exchanged for ltoken_v2 + cookie_token_v2), or Cookie; daily check-in for Genshin Impact / Honkai: Star Rail / Zenless Zone Zero; 米游币 (Miyoushe Coin) tasks (community check-in / read posts / like / share); CAPTCHA strategy (skipped by default, optional captcha-solving API) |
| **WorkBuddy** | WeChat / QQ QR-code authorization, or paste an accessToken / refreshToken pair; the access token renews itself from the refresh token, so you stay signed in; automatic daily points check-in |
| **Bing** (Microsoft Rewards) | Sign in to your Microsoft account in an embedded WebView (OAuth authorization code + refresh_token, so you stay signed in); claims the daily set / more promotions / read-to-earn cards and the Bing app daily check-in, and shows your points balance. **Claiming only — it never automates searches** |

- **Multiple accounts** — HoYoLAB (米游社), WorkBuddy and Microsoft Rewards all support several accounts; re-authorizing the same account updates it instead of adding a new one
- **One pipeline** — the home screen's "Start" button and the Control Center "check-in" tile run the same flow, with live progress notifications while it runs
- **Keeps running in the background** — execution goes through WorkManager, so it still finishes after the process is killed
- **Local-first** — credentials are stored only in the device's own SharedPreferences, and logs never print tokens / cookies

## Usage

1. **Accounts** — add one with "+" in the top-right corner: scan the QR code for HoYoLAB (米游社), or paste a Cookie containing ltoken / cookie_token + uid (stoken + mid also works); for WorkBuddy, authorize by scanning with WeChat / QQ, or paste an accessToken / refreshToken pair (the account list's copy button gives you "AccessToken: …" and "RefreshToken: …" on two lines); for Microsoft Rewards, sign in with your Microsoft account in the built-in page, or paste a refresh_token
2. **Settings** — toggle individual tasks, the CAPTCHA strategy, notifications and the completion overview
3. **Home** — tick the tasks → Start

On macOS, to grab the desktop token directly:

```bash
chmod +x scripts/workbuddy-token.sh
./scripts/workbuddy-token.sh
```

## Build

The package you ship to users must be **release + R8**:

```bash
./gradlew :app:assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk
```

Tests: `./gradlew :app:testDebugUnitTest`

Toolchain: AGP 9.4.0 / Kotlin 2.4.10 / Compose BOM 2026.08.00 / miuix 0.9.4 / miuix-nav 0.9.4 / minSdk 31 / target 37 / Java 21.

## Architecture

```
app/src/main/java/com/functy/fewards/
├── core/mihoyo/          # DS signing, constants, HTTP, engine
├── core/workbuddy/       # check-in engine, QR authorization protocol
├── core/bing/            # Microsoft Rewards dapi client, OAuth, claim rules
├── data/repository/      # settings, accounts, config import/export
├── ui/screen/            # home / accounts / settings / theme / about (Miuix)
├── ui/viewmodel/
└── work/                 # WorkManager workers, notifications
```

Agent conventions live in [AGENTS.md](AGENTS.md).

## APIs and references

- HoYoLAB (米游社) DS salt, act_id and endpoints follow [MiyoQian](https://github.com/Womsxd/MiyoQian); after sniffing traffic you can edit `DsSign.kt` / `MihoyoConstants.kt`. Login uses the passport App QR channel (`passport-api.mihoyo.com/account/ma-cn-passport/app/createQRLogin`), then exchanges the SToken for `ltoken_v2` / `cookie_token_v2` at `passport-api.mihoyo.com/account/ma-cn-session/app/exchange`. The old stoken → cookie endpoints (`getCookieAccountInfoBySToken` / `getLTokenBySToken`) were retired by miHoYo in Nov 2026 (-464 / 1002) and remain only as a best-effort fallback. The BBS community sign-in endpoint only accepts the SToken, so accounts imported with a web Cookie alone must re-scan through the App channel
- WorkBuddy check-in: `copilot.tencent.com/billing/meter/*`
- WorkBuddy QR authorization: `copilot.tencent.com/v2/plugin/auth/state|token` + `/v2/plugin/login/account` (`platform=CLI`; a non-zero code before the QR code is scanned is the normal waiting state)
- Microsoft Rewards: OAuth authorization code against `login.live.com/oauth20_authorize.srf` (public client, `scope=service::prod.rewardsplatform.microsoft.com::MBI_SSL`, redirect `oauth20_desktop.srf`), then the dapi backend — `GET prod.rewardsplatform.microsoft.com/dapi/me?channel=SAAndroid&options=511` and `POST /dapi/me/activities` (`type:101` + `offerid` to claim a card, `type:103` for the Bing app daily check-in). Searches are deliberately **not** automated
- Captcha-solving API: POST `{gt, challenge}` → `{validate}`
- UI references: [KernelSU manager](https://github.com/tiann/KernelSU) and [InstallerX Revived](https://github.com/wxxsfxyzm/InstallerX-Revived)

Earlier repositories with the same functionality are archived — use only this one: [autofewards](https://github.com/functy23/autofewards), [autorewards-runner](https://github.com/functy23/autorewards-runner) (the Flutter original).

## Disclaimer

For learning and study only; comply with each platform's terms; you bear the account risk yourself.
