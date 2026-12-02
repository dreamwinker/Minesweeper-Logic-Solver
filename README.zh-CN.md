# 扫雷逻辑助手

离线优先的扫雷推理助手，也可以切换到完整游玩模式，支持浏览器和 Android。

## 快速入口

- **在线版：** [打开扫雷逻辑助手](https://dreamwinker.github.io/Minesweeper-Logic-Solver/)
- **Android APK：** [下载最新版 APK](https://github.com/dreamwinker/Minesweeper-Logic-Solver/releases/latest/download/app-debug.apk) · [查看全部发行版](https://github.com/dreamwinker/Minesweeper-Logic-Solver/releases)
- **English:** [README.md](README.md)

Android 工作流会在发布 `v*` 标签时构建 APK 并上传到 GitHub Release。目前仓库尚未发布 Release，因此 APK 下载链接要等首次发布后生效。

## v1.2.0 更新

- 可设置总雷数，默认 10；求解器会将它作为全盘约束，联合多个独立边界区域进行推理。
- 推理出的安全格和地雷在录入新线索时保留颜色；输入矛盾时会弹出提示。
- 只有当安全格周围每个格子的状态都已确定时，才会自动填入该格数字。
- 新增游玩模式，支持首格保护、插旗、空白区域展开，以及胜负提示。
- 棋盘可设置为 2–30 行和 2–30 列，默认 9×9；界面支持中英文切换。
- 支持粘贴文本棋盘：0–8 表示已揭开数字，F 表示已确认地雷，. 表示未知格。

**注意：** 未知格不会被当作 0。请只把自己独立确认的地雷标记为 F。

## 本地运行

需要 Node.js 20 或更高版本。

```bash
npm ci
npm run dev
```

生产构建和测试：

```bash
npm run build
npm test
```

## Android Studio

首次生成 Android 原生项目后，在 Android Studio 中打开：

```bash
npx cap add android
npm run build
npx cap sync android
npx cap open android
```

Android CI 工作流会在仓库缺少 `android/` 目录时自动生成项目，并构建 debug APK。Debug APK 用于测试；公开分发前应创建签名版本。不要提交签名密钥或密码。

## 文本棋盘格式

每行对应棋盘的一行，格子数量必须与当前列数一致。以下为 4×5 示例：

```text
..1F.
..121
.....
.....
```

字符说明：`0`–`8` 表示已揭开的数字，`F` 表示已确认地雷，`.` 表示未知格。每行也可以使用空格或逗号分隔。

## 推理方式

对于每个已揭开的数字，求解器使用“相邻未知格中的地雷数 = 数字 − 相邻已确认地雷数”建立约束。它会枚举相连边界区域的有效排列，再将各区域可能的雷数与全盘总雷数联合计算。只有所有有效排列都一致时，格子才会被标为安全或地雷。这是确定性逻辑推理，不是概率预测。超过搜索预算的区域会保持未确定。

## 许可证

MIT。
