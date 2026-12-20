# 扫雷逻辑助手

Android 新增「实时屏幕推理」，可在雷区活动画面上用天蓝色标出推理出的安全格。使用方法与限制见 [实时屏幕推理指南](README-overlay.zh-CN.md)。

一款离线优先的扫雷推理与游玩应用。它既可以根据你录入的线索推导确定安全格和地雷，也可以直接开始一局完整扫雷。

**语言：** 中文（本页） · [English](README.en.md)

## 在线体验与下载

- **在线版：** [打开扫雷逻辑助手](https://dreamwinker.github.io/Minesweeper-Logic-Solver/)
- **Android 历史版 APK：** [下载原版签名 APK](https://github.com/dreamwinker/Minesweeper-Logic-Solver/raw/refs/heads/main/android/app/release/app-release.apk)。此文件不包含实时屏幕推理；新功能可从本仓库源码构建。

## 功能设计

### 实时屏幕推理（Android）

- 授权悬浮窗与系统屏幕捕获后，在游戏画面上显示安全格。玩家自行点击和滑动。
- 支持分段查看 9×9 棋盘，默认总雷数为 10。侧边面板默认位于左侧，可拖动、推理、重置和关闭。
- 屏幕帧在设备内存中处理。识别受画面样式、遮挡和系统限制，详情见[使用指南](README-overlay.zh-CN.md)。

### 推理助手

- 设置棋盘行数、列数和总雷数；默认棋盘为 9×9，总雷数为 10。
- 在棋盘中录入已揭开的数字，并用 F 标记自己已经确认的地雷。
- 推理必然安全格和必然地雷，并在录入新线索时保留结果颜色。
- 当安全格周围所有格子的状态都已确定时，自动填入该格的数字。
- 检测矛盾或不可能的输入并提示检查。

### 扫雷游戏

- 随机布雷、首次点击保护、插旗、空白区域展开，以及胜利和失败提示。
- Android 手机上轻触揭开方格，长按插旗；电脑上可右键插旗。
- 可在游戏中请求推理。游戏推理会将玩家插旗视为已确认地雷。

## 推理原理

每个已揭开的数字都构成一个邻格约束：

> 相邻未知格中的地雷数 = 已揭开数字 − 相邻已确认地雷数

求解器会枚举相连边界区域中的有效地雷排列，并根据棋盘总雷数联合不同区域的解。只有在所有符合线索和总雷数的解中都一致的格子，才会标记为必然安全或必然地雷。这是确定性逻辑推理，不是概率预测；没有足够信息时，格子会保持未确定。未知格不会被默认当作 0。

## 技术方案

- **Web：** 使用原生 JavaScript、HTML 和 CSS，通过 Vite 开发与构建；网页可离线运行。
- **Android：** 使用 Capacitor 封装 Web 页面，原生 Java 服务负责屏幕捕获、棋盘识别和悬浮提示。Gradle 构建应用。
- **验证：** Node.js 测试网页逻辑，JUnit 和桌面 Java 检查覆盖 Android 推理与识别逻辑。

## 本地开发与验证

需要 Node.js 20 或更高版本。Android 构建还需要 JDK 21 和 Android SDK 35。

~~~bash
npm ci
npm run dev
~~~

运行测试和生产构建：

~~~bash
npm test
npm run build
~~~

Windows PowerShell 下构建并检查 Android 调试包

~~~powershell
npx.cmd cap sync android
.\tools\test-overlay.ps1
Set-Location android
.\gradlew.bat assembleDebug testDebugUnitTest
~~~

正式构建可运行 `gradlew.bat assembleRelease`。Gradle 默认生成未签名包，签名说明见[实时屏幕推理指南](README-overlay.zh-CN.md)。正式版应用 ID 为 `com.minesweeper.logicsolver.screen`，可与历史版本共存。

## 目录结构

~~~text
.
├── src/
│   ├── main.js       # 页面渲染、模式切换和交互
│   ├── solver.js     # 确定性推理求解器
│   ├── game.js       # 布雷、揭开、插旗和胜负逻辑
│   └── style.css     # 页面与棋盘样式
├── tests/            # 求解器和游戏逻辑测试
├── public/           # 静态资源
├── .github/workflows/ # Web 部署和 Android 构建流程
├── android/          # Android 工程及原生屏幕推理服务
│   └── app/release/app-release.apk  # 签名 APK
├── tools/            # 识别回归和签名脚本
├── README-overlay.zh-CN.md # 实时屏幕推理指南
├── dist/             # Vite 生成的 Web 构建产物
├── capacitor.config.ts
├── package.json
└── vite.config.js
~~~
