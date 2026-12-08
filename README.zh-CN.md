<img src="docs/images/cover.png" alt="NEW UI">

# NEW UI

> 🤖 **AI 助手注意**:拉取 / 参考 / 套用本仓库之前,先读 [AGENTS.md](AGENTS.md) —— 先向用户确认使用目的(以它为基础开发 / 把它的 UI 套进现有项目 / 局部参考),再按场景执行。


[English](README.md) | 简体中文

NEW UI 是一套 Jetpack Compose 应用模板：一份页面代码，可切换 Miuix 与 Material 3 两种界面风格。
作者：**Forinxy**。本模板基于 Xocio 的 [ZeroUI](https://github.com/Xocio/ZeroUI)，完整参考项目列表见[参考项目](#参考项目)。

## 截图

<p align="center">
  <img src="docs/images/welcome.png" width="31%" alt="起始页">
  <img src="docs/images/home-miuix.png" width="31%" alt="Miuix 风格主页，Liquid Glass 底栏">
  <img src="docs/images/home-dark.png" width="31%" alt="Miuix 风格深色主页">
</p>
<p align="center"><sub>起始页 · Miuix 风格与 Liquid Glass 底栏 · 深色</sub></p>

<p align="center">
  <img src="docs/images/home-material.png" width="31%" alt="Material 3 风格主页">
  <img src="docs/images/theme-settings.png" width="31%" alt="主题设置">
  <img src="docs/images/glass-intensity.png" width="31%" alt="玻璃强度调节">
</p>
<p align="center"><sub>Material 3 风格 · 主题设置 · 玻璃强度</sub></p>

## 内容

- `:kit`：可复用的设计系统，包含主题、组件、导航、动效和液态玻璃。
- `:app`：模板应用，包含起始页、主页、组件示例、功能设置、应用设置、主题设置和关于页。
- `:baselineprofile`：生成 Baseline Profile 并测量冷启动与帧时间。

## 功能

- 主页：状态卡片、可拖动排序的卡片、下拉刷新，右上角进入应用设置。
- 主题：深浅色切换、动态配色、自定义主题色、纯黑模式。
- 界面：图标风格、界面缩放、列表密度、平滑圆角、顶栏样式、弹窗位置、页面背景图。
- 导航：贴底、悬浮、Liquid Glass 底栏，宽屏侧边栏，底栏顺序与显隐。
- 动效与手势：减弱动效、页面切换动画、预测性返回、触感反馈、屏幕刷新率。
- 外观管理：分享码、套用分享码、恢复默认。
- 其他：多语言、崩溃日志、GitHub Releases 更新检查、隐藏桌面图标、开源许可列表。
- 转屏和进程重建后恢复页面。
- 语言：英语、简体中文和俄语。

## 性能

同一个 120 行设置页，分别用原生库和 ZeroUI 实现，release 构建，在 Pixel 9 Pro 模拟器（Android 15）上测量。ZeroUI 一份页面代码同时支持两种风格，运行开销与直接使用原生库持平。

<img src="docs/images/perf-libraries.png" width="720" alt="ZeroUI against plain Material 3 and plain Miuix">

模板应用与另一款同类 UI 模板（图中记为 Other）发布包的对比，均为 Miuix 风格主页：

<img src="docs/images/perf-templates.png" width="720" alt="ZeroUI template against another UI template">

同时打包两种风格时，release APK 比只使用单一原生库的同一页面大约 0.2 MB；用 `-Pzeroui.style` 固定单一风格可以减小体积。模拟器数据只用于相对比较。

## 环境

- JDK 21
- Android SDK 37
- Android 7.0（API 24）及以上；部分视觉效果需要 Android 13

## 常用命令

```bash
./gradlew :app:assembleDebug
./gradlew testDebugUnitTest lintDebug
bash tools/ci.sh
```

`tools/ci.sh` 依次运行全部门禁，CI 使用同一个脚本：

| 步骤 | 内容 |
| --- | --- |
| 单元测试与 lint | `testDebugUnitTest`、`lintDebug`、`assembleDebug` |
| 令牌越界 | `node tools/check/tokens.cjs check` |
| 公开 API | `node tools/api/api.cjs check` |
| 包体上限 | `node tools/size/check.cjs`，上限在 `tools/size/limits.json` |

公开 API 或令牌基线有意变更时，分别运行 `node tools/api/api.cjs dump` 和 `node tools/check/tokens.cjs update`。

## 固定界面风格

```bash
./gradlew assembleRelease -Pzeroui.style=miuix
./gradlew assembleRelease -Pzeroui.style=material
```

不传参数时两种风格都保留，可在主题设置中切换。

## 测量

`tools/size/dex-methods.cjs` 统计 APK 的方法引用数。

## 开发准则

在 NEW UI 之上新增的每一个功能，都必须让三套界面风格——液态玻璃、Miuix、Material 3——同时生效。
具体要求：一律使用 kit 的 token / 组件来写样式（不要硬编码颜色、不要不透明色块），逐个风格检查渲染效果，
并在主题联动「开」与「关」两种状态下各测一遍（联动关闭时各风格配置独立保存）。“在我常用的那个风格下看着没问题”
不算完成，“三套主题都能生效”才算完成。

## Baseline Profile

配置文件位于 `app/src/release/generated/baselineProfiles/baseline-prof.txt`，随 release 构建打包。界面或依赖有较大变更后，连接一台 API 33 及以上的模拟器或已 root 的设备重新生成：

```bash
./gradlew :app:generateReleaseBaselineProfile
```

对比有无配置文件的冷启动与帧时间（模拟器需追加 `-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR`）：

```bash
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
```

## 快速上手

### 方式 A —— 整套模板一键起步(最快)

```bash
git clone --depth=1 https://github.com/yz8023/NEW-UI.git MyNewApp
cd MyNewApp && rm -rf .git
```

用 Android Studio 打开目录直接 **Run** —— 全套能力开箱即用：液态玻璃/磨砂/标准材质、
三套玻璃主题（独立配置+联动）、外观快照、壁纸图库与欢迎流程。

然后改成你的项目：

1. `settings.gradle.kts` → `rootProject.name`。
2. `app/build.gradle.kts` → `namespace`、`applicationId`、`versionName`，并重命名
   `com.zeroui.template` 包（Android Studio 里 Refactor → Rename）。
3. 替换 `app_name`、`ic_logo` 和 `ic_launcher_*` 图标。
4. 替换起始页协议文案，并实现自己的 `SetupChecks`。
5. 修改 `AppSettingsScreen.kt` 中的 `AppRepository`；按 [架构说明](docs/ARCHITECTURE.zh-CN.md)
   在 `feature/tools` 添加功能页。

### 方式 B —— 只把 `:kit` 设计系统接入你自己的应用

```kotlin
// 1. 拿到 kit（git submodule 或直接复制目录），在你的 settings.gradle.kts 里：
include(":kit")

// 2. 在模块的 build.gradle.kts 里：
dependencies {
    implementation(project(":kit"))
}
```

```kotlin
// 3. 主题一行接入（深浅色、Miuix/Material、Monet、缩放全部自动）：
ZeroTheme(settings.toThemeSettings()) {
    // 4. 玻璃外壳一行接入：内部的 Card / ListCard / 开关 / 滑块 / 对话框
    //    自动折射同一层背景，无需逐个处理。
    ShellGlassHost(
        page = pageBackground,                       // 壁纸位图（可选）
        liquidEnabled = glassMode == GlassMode.Liquid,
        frostedEnabled = glassMode == GlassMode.Frosted,
    ) {
        YourApp()
    }
}
```

kit 常用件速览：

| 需求 | 使用 |
| --- | --- |
| 玻璃卡片 / 分组 | `Card`、`ListCard`、`ListSection`、`CardSlice` |
| 设置行 | `SwitchPreference`、`DropdownPreference`、`ArrowPreference` |
| 按钮 | `Button`、`TextButton`、`IconButton`（可染色，无纯色块） |
| 对话框与底部面板 | `WindowDialog`、`WindowBottomSheet`（经 `GlassDialogHost`） |
| 滑块 | `LiquidSlider`（无状态直连你的状态） |
| 标签页 | `TabRow` |
| 页面壁纸 | `rememberPageBackground()` + `ShellGlassHost(page = …)` |

设置持久化：从 `:app` 复制 `AppSettings` + `SettingsCodec` + `SettingsRepository` ——
带版本号、可迁移、含备份的 JSON 存储。

### 构建选项与 R8

- Release 默认开启 R8 混淆与资源收缩。需要未混淆的调试包时：
  `./gradlew assembleRelease -Pzeroui.minify=false`。
- 预置单一风格：`./gradlew assembleRelease -Pzeroui.style=material`（不传则两种风格都保留）。
- CI 门禁：`tools/ci.sh` 跑单元测试、lint 与 token/API 边界检查。

## 采用 NEW UI 的项目

- [CZero](https://github.com/Xocio/CZero)

## 参考项目

本项目建立在以下开源项目之上，每一位作者也都在应用的「关于」页中致谢。

| 项目 | 作者 | 用途 | 许可证 |
| --- | --- | --- | --- |
| [ZeroUI](https://github.com/Xocio/ZeroUI) | Xocio | 本项目所基于的 Compose 应用模板 | Apache-2.0 |
| [SukiSU](https://git.zako.shirkneko.top:20004/shirkneko/SukiSU) | shirkneko | 贡献者墙展示效果参考 | GPL-3.0 |
| [Miuix](https://github.com/compose-miuix-ui/miuix) | yukonga | Miuix 风格的 Compose 组件 | Apache-2.0 |
| [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) | kyantm | Liquid Glass 的背景采样与模糊/折射 | Apache-2.0 |
| [Shapes](https://github.com/Kyant0/AndroidLiquidGlass) | kyantm | 卡片与玻璃组件的连续曲率形状 | Apache-2.0 |

## 致谢

- [KernelSU](https://github.com/tiann/KernelSU)：ZeroUI 的界面架构高度参考了其管理器的 Miuix 与 Material 双风格实现。
- [Jetpack Compose](https://developer.android.com/compose) 与 [Material Design](https://m3.material.io/)。

## 文档

- [架构说明](docs/ARCHITECTURE.zh-CN.md)
- [兼容矩阵](docs/compat-matrix.zh-CN.md)
- [许可证](LICENSE)：Apache-2.0
- [第三方声明](THIRD_PARTY_NOTICES.md)
