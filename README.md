<div align="center">
  <img src="docs/icon.png" alt="App Icon" width="100" />
  <h1>Tuzi</h1>
  <p>一个安卓上的 AI 聊天客户端 / An Android AI chat client</p>

  [![License](https://img.shields.io/badge/License-AGPL--3.0-blue.svg)](LICENSE)
</div>

A personal fork of RikkaHub. 中文在前，English below.
A native Android LLM chat client that supports switching between different providers for
conversations 🤖💬

---

## 中文

### 简介

Tuzi 是一个安卓上的 AI 聊天客户端。它基于 RikkaHub 二次开发，并把另一个非官方二改版本「橘瓣」中的部分功能移植回来，主要用于个人日常使用。

本仓库为个人自用版本，非官方发行版，与 RikkaHub、橘瓣的作者均无隶属或合作关系。

### 上游项目

| 项目 | 说明 |
| --- | --- |
| [rikkahub/rikkahub](https://github.com/rikkahub/rikkahub) | 项目本体，应用架构与主要界面来自该项目 |
| [sue1231513/orangechat](https://github.com/sue1231513/orangechat) | 橘瓣，本地工具、通知保活等功能的来源 |

两个上游项目均为开源项目，本仓库同样以开源方式发布。

### 相对上游多出的功能

本地工具（可在「系统工具」页统一开关）：

- 闹钟与倒计时
- 手电筒、音量、亮度、震动、电量、存储、提示条、亮屏
- 短信读取，系统通知的发送与读取
- 相册刷新、系统分享、相机、音乐控制
- 应用控制（打开应用与网页、回到聊天）
- 设备信息（网络状态、SIM 卡信号、应用使用时长）
- 手表健康（读取 Gadgetbridge 导出的数据库）
- 位置与探索周边（需要定位权限，可选配置高德地图 key）

其他：

- 后台保活：常驻通知 + 开机自启 + 被清理后自动恢复；通知文案可自定义或自动轮换
- 主动消息：按固定时间点或随机间隔主动发消息
- 激进模式：每次切应用、亮屏锁屏、回桌面都会触发一次思考，由 AI 自行决定要不要开口
- 应用锁：基于无障碍服务，对指定应用加解锁页
- 云端同步：定时把设备状态（位置、应用使用、通知、手表数据）写入 Supabase
- 云编译：推送后由 GitHub Actions 自动构建并发布安装包

计划继续移植：插件系统、工作流、记忆库。

### 构建

仓库内置两条 GitHub Actions 工作流：`Build Debug APK` 与 `Build Release APK`，可手动触发，产物发布在 Releases 页面。

本地构建需要自行提供 `app/google-services.json` 占位文件，否则 Gradle 配置阶段会失败。

### 免责声明

- 本项目为个人自用修改版，不是官方版本，与 RikkaHub、橘瓣的作者没有任何关系。
- 本项目未经完整测试，可能存在缺陷、崩溃、数据丢失或权限异常等风险。
- 使用本项目所产生的一切后果由使用者自行承担，与上游作者无关。
- 需要稳定版本请通过官方渠道获取并使用原版应用。
- 请勿在对外分发本版本时声称其为原作者的成果。

### 许可

本项目以 [GNU Affero General Public License v3.0](LICENSE) 许可发布。原项目版权归原作者所有，本仓库仅包含个人自用范围内的修改，并继续以 AGPL-3.0 开源。
<div align="center">
  <img src="docs/img/poster.png" alt="RikkaHub" width="800" />
</div>

---

## English

### Overview

Tuzi is an Android AI chat client. It is a fork of RikkaHub, with parts of another community fork called OrangeChat (橘瓣) ported back in. It is maintained for personal daily use.

This repository is a personal fork. It is not an official release, and it is not affiliated with the authors of RikkaHub or OrangeChat.

### Upstream projects
> <a href="https://sub2api.sin.fan/?utm_source=github&utm_medium=sponsor&utm_campaign=rikkahub"><img src="docs/sponsors/miyu.png" alt="MIYU's AI" width="20" /></a> <b><a href="https://sub2api.sin.fan/?utm_source=github&utm_medium=sponsor&utm_campaign=rikkahub">MIYU's AI</a></b> · <sub>Sponsor</sub><br />
> <sub><b>0.04 倍率不降智 GPT</b>，<b>0.65 倍率满血 CC Max</b>，散客可用。注册可申请试用额度 👉 <a href="https://sub2api.sin.fan/?utm_source=github&utm_medium=sponsor&utm_campaign=rikkahub">立即体验</a></sub>

## 💖 Sponsors

| Sponsor | Description |
|:---:|:---|
| <img src="docs/sponsors/yuncai.png" alt="云彩 AI" width="120" /><br /><b><a href="https://yuncai.chat/sign-up?utm_source=rik">云彩 AI☁️</a></b> | <b>云彩 AI — 让每一次心动，都在云彩相逢</b><br />站内主打 <b>AI RP（AI 角色扮演）</b>，稳定提供 <b>Claude、Gemini</b>，更有<b>自部署 DeepSeek 毫无限制</b>，畅聊无阻！价格实惠，<b>入站即送免费额度</b> 👉 <a href="https://yuncai.chat/sign-up?utm_source=rik">点击立即体验</a> |
| <img src="docs/sponsors/cheapai.png" alt="CheapAI" width="50" /><br /><b><a href="https://cheapai.info/sign-up?utm_source=rik">CheapAI💸</a></b> | <b>CheapAI — 人如其名，把 API 价格打下来</b><br />独创<b>动态倍率</b>机制，随号池实时调价，花更少的钱跑更多 Token。预算有限直接冲高折扣的<b>跌破底价</b>；需要高稳也有<b>Pro / 官 Key 分组</b>可选，支持多种便捷支付 👉 <a href="https://cheapai.info/sign-up?utm_source=rik">立马省钱</a> |
| <img src="docs/sponsors/sta1n.png" alt="STA1N API" width="50" /><br /><b><a href="https://sta1n.ai">STA1N API🍪</a></b> | 感谢<a href="https://sta1n.ai">STA1N API</a>对本项目的赞助！STA1N API 是一家专注于 RP（角色扮演）的 API 提供商。 |
| <img src="docs/sponsors/api-mart.png" alt="APIMart" width="50" /><br /><b><a href="https://go.apimart.ai/gh-rikkahub">APIMart</a></b> | Thanks to APIMart for sponsoring this project! APIMart is a low-cost API platform for AI image & video generation — GPT-Image-2 from $0.006/image, 160+ images per dollar. One async API covers both image and video: submit a task, get an ID, fetch results via polling or callback. Batch tens of thousands of images without timeouts, switch models without changing code. Pay-as-you-go with no monthly fee — <a href="https://go.apimart.ai/gh-rikkahub">sign up here</a> to get started. |
| <img src="docs/sponsors/naapi.png" alt="NaAPI 钠API" width="50" /><br /><b><a href="https://naapi.cc/register?aff=rikkahub">NaAPI 钠API</a></b> | 感谢<a href="https://naapi.cc/register?aff=rikkahub">NaAPI</a>（naapi.cc）对本项目的赞助！NaAPI 是一个兼容 OpenAI 的 LLM 网关，以优惠价格稳定提供 OpenAI、Anthropic、Google 等厂商的 300+ 款模型。只需一个 Base URL 和一个 Key 即可接入；多线路冗余、自动故障切换，长链路 SSE 不中断；严格按量付费，充值 1:1，无需订阅，无隐藏加价。 |
| <img src="docs/sponsors/maru.png" alt="MaruCode" width="50" /><br /><b><a href="https://api.muteki.site/register?aff=Rikkahub&promo=Rikkahub">MaruCode</a></b> | <b><a href="https://api.muteki.site/register?aff=Rikkahub&promo=Rikkahub">MaruCode</a></b> 是一家偶尔做做慈善的小破站 API，自营号池，主要提供 Codex、Claude Code、GPT Image 等主流模型，支持 Websocket 协议，明码标价(Codex 0.25x, CC 1.5x)，透明汇率(1:1)，<a href="https://api.muteki.site/register?aff=Rikkahub&promo=Rikkahub">新用户注册送 2 刀</a>。<a href="https://images-2.muteki.site">生图工作台🖼️</a> |

| Project | Description |
| --- | --- |
| [rikkahub/rikkahub](https://github.com/rikkahub/rikkahub) | The base project. App architecture and most of the UI come from here |
| [sue1231513/orangechat](https://github.com/sue1231513/orangechat) | OrangeChat. Source of the local tools, notification keep-alive, and related features |

Both upstream projects are open source, and this repository is released the same way.

### Features added on top of upstream

Local tools (can be toggled together on the "System Tools" settings page):
- 🎨 Material 3 Expressive design
- 📦 Workspace: a proot-based Linux agent environment
- 📱 Phone Use: let the AI operate your phone
- 🎬 Media generation (image and video)
- 🔄 Multiple AI Provider Support: custom API / URL / models (all OpenAI, Google, Anthropic compatible api)
- 🖥️ Web access for multi-platform use
- 🛠️ MCP and Skills support
- 📝 Markdown Rendering (with code highlighting, Latex formulas, tables, Mermaid)
- 🔍 Search capabilities (Exa, Tavily, Zhipu, LinkUp, Brave, Perplexity, etc.)
- 🧩 Prompt variables (model name, time, etc.)
- 🤳 QR code export and import for providers
- 🤖 Agent customization
- 🧠 File-based memory
- 📝 AI Translation
- 🌐 Custom HTTP request headers and request bodies
- 💌 Silly Tavern character card import

## ✨ Development

> [!IMPORTANT]
> This project does not accept pull requests (PRs).

This project is developed using [Android Studio](https://developer.android.com/studio).

- Alarm and countdown timer
- Torch, volume, brightness, vibration, battery, storage, toast, keep screen awake
- Read SMS, post and read system notifications
- Media scan, system share, camera, music control
- App control (open apps and URLs, bring the chat to front)
- Device info (network state, SIM signal, per-app usage time)
- Wearable health (reads the database exported by Gadgetbridge)
- Location and explore nearby (requires location permission; optional Amap API key)

Others:
- [Kotlin](https://kotlinlang.org/) (Development language)
- [Koin](https://insert-koin.io/) (Dependency Injection)
- [Jetpack Compose](https://developer.android.com/jetpack/compose) (UI framework)
- [DataStore](https://developer.android.com/topic/libraries/architecture/datastore) (Preference data
  storage)
- [Room](https://developer.android.com/training/data-storage/room) (Database)
- [Coil](https://coil-kt.github.io/coil/) (Image loading)
- [Material 3 Expressive](https://m3.material.io/) (UI design)
- [Navigation 3](https://developer.android.com/guide/navigation/navigation-3) (Navigation)
- [Okhttp](https://square.github.io/okhttp/) (HTTP client)
- [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) (JSON serialization)

- Keep-alive: a persistent notification, auto start on boot, and recovery after being killed; the notification text can be customized or rotated automatically
- Proactive messages: send a message on fixed times or at random intervals
- Aggressive mode: every app switch, screen on/off, or return to home triggers a thought, and the AI decides whether to speak up
- App lock: blocks selected apps with an unlock screen, built on the accessibility service
- Cloud sync: periodically writes device state (location, app usage, notifications, wearable data) to Supabase
- Cloud build: GitHub Actions builds and publishes the APK on push

Planned ports: plugin system, workflows, memory bank.

### Build

The repository ships two GitHub Actions workflows: `Build Debug APK` and `Build Release APK`. They can be triggered manually, and the artifacts are published on the Releases page.
## 💰 Donate

* [Ko-fi](https://ko-fi.com/reovodev)
* [爱发电](https://afdian.com/a/reovo)

For a local build, you need to provide your own `app/google-services.json` placeholder file, otherwise the Gradle configuration step will fail.

### Disclaimer

- This is a personal modified build, not an official release, and it has no relationship with the authors of RikkaHub or OrangeChat.
- It has not been fully tested, and it may contain defects, crashes, data loss, or permission issues.
- Any consequence of using this build is borne by the user alone and is unrelated to the upstream authors.
- If you need a stable version, please obtain and use the original application through its official channel.
- Do not redistribute this build while claiming it to be the work of the original authors.

### License

This project is released under the [GNU Affero General Public License v3.0](LICENSE). Copyright of the original project belongs to its original authors. This repository contains personal-use modifications only, and remains open source under AGPL-3.0.
