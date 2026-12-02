# 扫雷逻辑助手

一款离线优先的扫雷推理与游玩应用。它既可以根据你录入的线索推导确定安全格和地雷，也可以直接开始一局完整扫雷。

**语言：** 中文（本页） · [English](README.en.md)

## 在线体验与下载

- **在线版：** [打开扫雷逻辑助手](https://dreamwinker.github.io/Minesweeper-Logic-Solver/)
- **Android APK：** [下载最新版 APK](https://github.com/dreamwinker/Minesweeper-Logic-Solver/releases/latest/download/app-release.apk) · [全部发行版](https://github.com/dreamwinker/Minesweeper-Logic-Solver/releases)

## 功能设计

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
- **Android：** 使用 Capacitor 将 Web 构建产物封装进 Android WebView，并由 Gradle 构建原生应用。Android 原生工程由 Capacitor 生成，使用 Android Studio 管理、运行和签名。
- **验证：** 使用 Node.js 内置测试运行器测试游戏逻辑和推理逻辑。

## Android Studio：生成并安装签名 APK

### 1. 准备 Android 工程

在项目根目录打开终端，运行：

~~~bash
npm ci
npm run build
npx cap add android
npx cap sync android
npx cap open android
~~~

如果项目中已经存在 android/ 目录，跳过 npx cap add android；后续更新网页资源时，先运行 npm run build 和 npx cap sync android，再用 Android Studio 打开工程。

### 2. 在 Android Studio 生成签名 APK

1. 等待 Gradle 同步完成，并确认已安装 Android SDK。
2. 选择 **Build > Generate Signed Bundle / APK**。
3. 选择 **APK**，点击 **Next**，确认模块为 app。
4. 在 **Key store path** 选择 **Create new**，创建 keystore 文件和密钥别名，填写密码及证书信息。
5. 选择 **release** 构建变体，完成签名设置，然后点击 **Create**。
6. 构建完成后，点击 Android Studio 通知中的 **Locate**。通常 APK 位于 android/app/build/outputs/apk/release/。

### 3. 安装到手机

将生成的 APK 传到 Android 手机上并打开安装。如果系统提示，允许当前文件管理器或浏览器安装未知来源应用。也可以把手机连接电脑，在 Android Studio 中运行应用。

**请妥善保存 keystore 文件、别名和密码，并制作安全备份。** 后续更新必须使用相同应用 ID 和签名密钥，否则无法作为原应用直接覆盖安装。不要把 keystore 或密码提交到 Git。

## 本地开发与验证

需要 Node.js 20 或更高版本。

~~~bash
npm ci
npm run dev
~~~

运行测试和生产构建：

~~~bash
npm test
npm run build
~~~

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
├── android/          # Capacitor 生成的 Android Studio 工程
├── dist/             # Vite 生成的 Web 构建产物
├── capacitor.config.ts
├── package.json
└── vite.config.js
~~~

android/ 和 dist/ 是生成目录；首次生成 Android 工程前，仓库可能尚无 android/ 目录。
