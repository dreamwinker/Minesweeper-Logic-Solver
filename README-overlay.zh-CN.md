# 实时屏幕推理

安卓端在「雷区寻宝」游戏画面上用天蓝色标出安全格。玩家自己点击和滑动。功能需要 Android 8.0 或以上，运行时需要系统屏幕捕获和悬浮窗授权。屏幕帧仅在设备内存中处理，不上传。游戏或系统禁止捕获、悬浮窗或触摸时，提示可能不可用。

## 使用

1. 打开应用，选择「实时屏幕推理」，点击「授权悬浮窗」。
2. 授权完成后点击「启动」。系统询问共享范围时请选择整个屏幕。默认总雷数为 10。
3. 切回游戏，可直接在当前区域推理。侧边面板默认位于屏幕左侧，按住带方向箭头的「拖动」调整位置。
4. 画面稳定后会更新天蓝色提示，也可点击「推理」重新计算。面板显示的毫秒数从按钮触发计至提示提交给界面，实际显示还需等待屏幕刷新。
5. 新局通常会在画面退出或线索明显冲突时清除旧记录。若新旧画面相似，请点「重置」。关闭助手需在侧边底部连续确认两次。

已推导的安全格会保留到格子翻开。棋盘移动时，助手暂时隐藏提示，重新定位并确认后按新位置显示剩余提示。线索明显冲突、退出活动、旋转屏幕或手动重置时会清除记录。画面无法保证区分恰好相似的新旧棋盘。

## 识别范围与限制

- 当前针对提供的 9×9 棋盘画面与固定配色。行号不确定时保留可能位置，仅显示各位置都能证明安全的格子。重叠线索不足时会丢弃无法关联的历史记录。
- 默认使用总雷数 10。左侧计数目前有 0、1、4 的数字样本，其他数字或低置信度画面会跳过。计数按插旗后递减的规则处理，若活动规则不同，请反馈截图。
- 已提供的数字模板为 1～4。5～8 缺少样本，识别不足时跳过该数字的约束。后续可补充模板并重新构建。当前尚未验证 5～8 的误识别率。
- 红旗作为未知格参与推理，避免把玩家可能标错的旗帜当作确定地雷。求解按标准八邻格规则执行，搜索超限或线索矛盾时不显示天蓝色提示。
- 天蓝色提示依赖画面识别、行号和游戏规则。识别错误仍可能产生错误提示，使用前请观察并核对。
- Android 12 及以上对覆盖窗口下的触摸有安全限制，部分游戏可能拒绝触摸或隐藏悬浮窗。需在目标手机上验证。

## 构建与测试

使用 Node.js 20+、JDK 21 和 Android SDK 35。以下命令适用于 Windows PowerShell。

```powershell
npm.cmd ci
npm.cmd test
npm.cmd run build
npx.cmd cap sync android
.\tools\test-overlay.ps1
Set-Location android
.\gradlew.bat assembleDebug testDebugUnitTest
```

调试 APK 位于 `android/app/build/outputs/apk/debug/app-debug.apk`，应用 ID 为 `com.minesweeper.logicsolver.overlay`。正式构建使用 `com.minesweeper.logicsolver.screen`，可与历史版本共存。运行 `gradlew.bat assembleRelease` 会生成未签名 APK，发布前需用自己的签名密钥签名。签名脚本见 `tools/sign-release.ps1`，密钥和密码请保存在仓库外。

可用原始截图运行识别回归与桌面计时。输入顺序为同一局从顶部向下的截图，其他局放在最后。

```powershell
.\tools\test-overlay.ps1 -Screenshots @(
  'D:\QQFile\Screenshot_20261220_163311.jpg',
  'D:\QQFile\Screenshot_20261220_163320.jpg',
  'D:\QQFile\Screenshot_20261220_163324.jpg',
  'D:\QQFile\Screenshot_20261201_224029.jpg'
)
```

脚本包含 500 组小棋盘穷举对照和截图状态断言。截图计时是桌面 JVM 的识别与求解耗时，无法代表安卓屏幕捕获和显示延迟。截图由用户自行提供，源码包仅包含数字特征模板。

如需补充数字模板，先安装 Python 和 Pillow，再用截图中格子的左上角及边长追加样本。下面的坐标仅为示例。

```powershell
python -m pip install Pillow
python .\tools\build_templates.py 'D:\sample.png' --append-digit 5 620 260 147
```

补充后重新运行截图回归测试并构建 APK。每种数字建议提供多个清晰样本。

## 实现

`BoardVision` 定位格子并匹配模板。`BoardTracker` 保留可能的行号和总雷数范围。`MineCounter` 读取剩余雷数，`HintMemory` 汇总各位置的安全证明。`SafetySolver` 使用 Java 约束搜索，原有网页求解器保持不变。`CaptureService` 负责捕获与更新，`OverlayWindow` 负责绘制和侧边面板。
