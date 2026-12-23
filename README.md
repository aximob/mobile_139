# CloudPhone2K · 移动云手机 2K 客户端 (Android APK)

WebView 原生壳 + document-start 注入 `setGear:"2K"`，登录进云机后**实际串流即 2K**。
`targetSdk=34`（Android 14），`minSdk=21`。

## 原理
- `MainActivity` 用系统 WebView（Chromium）加载 `https://cloud.139.com/#/cloudAppList`；
- `assets/2k_inject.js` 在 `onPageStarted`（早于云机 WS 建立）注入，Hook `WebSocket`，
  向 RTC 信令通道（端口 10001）周期发 `{type:"setGear",gear:"2K"}`，并写 `profileMap=3`；
- 同时劫持页面自身 send，把任何 setGear 帧锁死为 2K，UI 无法回退。
- 抓包还原全过程见 `~/workspace/cloud139/report.md`。

## 出 APK（三选一）

### A. Android Studio（最简，推荐）
1. 本仓库 `CloudPhone2K/` 用 Android Studio（Hedgehog+，自带 JDK17）打开；
2. 首次 Sync 自动补全 Gradle wrapper / SDK；
3. `Build > Build Bundle(s)/APK(s) > Build APK(s)`；
4. 产物 `app/build/outputs/apk/debug/app-debug.apk`。

### B. 命令行一键（Linux/macOS）
```bash
chmod +x build.sh
./build.sh debug      # 或 release
# 脚本自动：拉 cmdline-tools -> 装 platform;android-34 + build-tools;34 -> 生成 wrapper -> assemble
# 产物打印路径
```

### C. GitHub Actions（免本机环境，本机构建一次即出 APK）
前提：有 GitHub 账号；本机装有 `git`（或直接用 gh CLI）。
```bash
cd CloudPhone2K
git init -b main
git add .
git commit -m "CloudPhone2K 2K client"
# 去 https://github.com/new 建空仓库(勿勾 README/.gitignore)，然后：
git remote add origin https://github.com/<你的用户名>/CloudPhone2K.git
git push -u origin main
```
推送后 GitHub 自动跑 Actions：仓库 **Actions** 页 → 点最新工作流 → 底部 **Artifacts** 下载
`CloudPhone2K-APK` → 解压得 `app-debug.apk`（可直接安装）与 `app-release-unsigned.apk`。

用 gh CLI 更快（一条命令建仓+推送）：
```bash
gh repo create CloudPhone2K --public --source=. --push
```

> 首次构建约 3~6 分钟（runner 拉依赖）。若平台 34 缺，workflow 已自动 sdkmanager 安装。

## 安装（Android 14）
```bash
adb install -r app-debug.apk
# 或传输到手机，允许“未知来源”后点击安装
```

## 正式签名（可选，release 上架/覆盖安装）
```bash
keytool -genkey -v -keystore cp2k.jks -alias cp2k -keyalg RSA -keysize 2048 -validity 10000
# app/build.gradle 内 release 加 signingConfigs 指向该 jks，再 ./build.sh release
```

## 改分辨率档位
编辑 `app/src/main/assets/2k_inject.js` 顶部：
```js
var GEAR = "2K";   // "1080P" | "720P" | "540P" | "auto"
var GEAR_NUM = 3;  // 对应 UI 数字档 2K=3,1080=2,720=1,540=0
```
重新构建即可。

## 真出 2K 画面的硬条件（工具层之外）
1. 云机实例规格本身支持 2K（服务端真实转码能力，无法凭空造）；
2. 手机 SoC 可硬解 1440×2560 / 2560×1440 H264/H265（安卓系统 WebView 走 MediaCodec 硬解）；
3. 带宽 ≥ 8~12 Mbps。
不满足时档位会显示 2K 但分辨率由服务端回落到规格上限——非客户端问题。

## 注意
- `onReceivedSslError` 当前 `handler.cancel()`（安全）。要配合抓包调试改 `handler.proceed()`。
- WebView 版 WebRTC 依赖系统 Android System WebView 组件，过旧请更新。
