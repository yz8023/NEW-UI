# AGENTS.md — AI 助手必读(拉取 / 参考 / 套用本仓库之前)

本仓库 = **NEW-UI**:一个完整的 Compose UI 引擎(`kit/`,200+ 文件)+ 模板应用(`app/`)。
它的外观是几百个工程决定**精确实现**出来的(玻璃渲染链、磨砂/液态调参、miuix 组件体系、
主题接线、全局染色、动效曲线……),**不在任何文字描述里,也无法靠想象复原**。

## ⛔ 第一条铁律

用户说"参考 / 学习 / 套用 / 基于这个项目"时,**禁止凭训练印象画一个"像的"**。
没有 kit 源码支撑的模仿,产出一定是"标准 Material 3 + 半透明色块",用户一定会拒收。
唯一正确路径:把 `kit/` 当**依赖**接入目标项目(见场景路由),或严格按本文件的步骤机械执行。

## 第一步:明确目的(用户的表述通常很模糊,动手前必须先问)

如果用户没有给出明确目的(或没有给你类似"场景 B 已确认"的指令),
**先停下来,把下面的问题原样抛给用户,等回答后再继续**:

> 你希望怎样使用 NEW-UI?请选一个:
>
> **A. 以 NEW-UI 为基础开发新项目** —— fork 本模板,业务代码写进 `app/`,`kit/` 不动
>
> **B. 把 NEW-UI 的 UI 套进我的现有项目** —— 只换界面,业务逻辑不动(最常见)
>
> **C. 只参考部分视觉元素** —— 请说明具体哪些(玻璃卡片 / 全局染色 / 滑杆 / 设置页 / 快照系统…)
>
> **D. 其他** —— 请描述
>
> (选 B / C 时,请同时给出目标项目的仓库地址或本地路径)

目的未确认之前:**不写代码、不建分支、不做"先试试看"的模仿实现**。

## 第二步:按场景执行

### 场景 A —— 以本仓库为基础开发(用户选 A)
见 `docs/UI-INTEGRATION.md` 场景一。要点:
- 业务只写在 `app/`;不要改 `kit/` 内部签名;
- UI 更新跟进:`git merge upstream/main` 或 `bash tools/compat/integrate.sh . --update`;
- 提交前跑门禁:`bash tools/ci.sh`。

### 场景 B —— 把 UI 套进现有项目(用户选 B)
1. **前置核对**目标项目工具链:AGP ≥ 9.2.1、Kotlin 2.4.20、Compose BOM 2026.09.00、
   compileSdk 37、JDK 21、minSdk ≥ 24(KSP 等插件随 Kotlin 配套升级)。
   不满足先升级目标项目,验收 `./gradlew help` 通过。
2. **一键接入**(幂等,可重复跑做更新):
   `bash tools/compat/integrate.sh <目标项目路径>`
3. **接线**:入口 `MaterialTheme(...)` 整体替换为
   `ZeroTheme(ThemeSettings(...)) { ... }`,最小样例见 `docs/UI-INTEGRATION.md` 场景二。
4. **逐屏组件替换**(见下方映射表);表面色引用改用 `MiuixTheme.colorScheme.*`。
5. **验收(缺一不可,完成了的定义是验收全过,不是"看起来像")**:
   - `bash tools/compat/doctor.sh <目标项目路径>` 全绿;
   - `./gradlew :app:assembleDebug` 编译通过;
   - 业务屏幕不再 `import androidx.compose.material3.*`(kit 内部除外)。

### 场景 C —— 只参考部分元素(用户选 C)
指出对应的 kit 源文件(玻璃卡片 `kit/components/Card.kt`、全局染色 `kit/theme/GlobalDye.kt`、
滑杆 `kit/components/LiveScaleSlider.kt`、设置组件 `kit/components/`…),
和用户确认是**整模块接入**还是**视觉对齐**;仍然禁止无源码的凭印象复刻。

## 组件映射表(Material 3 → kit)

| Material 3 | kit(`com.zeroui.kit.components`) |
|---|---|
| Card | `ListCard` |
| Button / TextButton / OutlinedButton | `TextButton(variant = …)` |
| Switch | `SwitchPreference`(列表行) |
| Slider | `Slider`(kit 版,勿自绘) |
| AlertDialog / ModalBottomSheet | `WindowDialog` / `ManagedDialog` |
| Scaffold + TopAppBar | kit 页面骨架(照 kit 默认 TopBar 样式) |
| `colorScheme.*` | `MiuixTheme.colorScheme.*` |

## 间距与配色规范(1:1 复刻的底线,违反 = 返工)

**1:1 复刻的含义**:套用 NEW-UI = 像素级使用 kit 的默认值,不是"画一个感觉像的"。
除非文档明确说明,禁止重设颜色、圆角、内边距、字号、阴影、动效参数。

**间距(解决"按钮与边框、文字与边框没有距离")**
- 按钮一律用 kit 的 `Button` / `TextButton`(自带 insideMargin 内边距)——
  **禁止** `Box + border` 自绘按钮、禁止裸 Text 加边框;
- 页面水平边距 12dp(kit 页面骨架默认);卡片内容外边距 16dp;
- 卡片内相邻元素(图标↔文字↔按钮)间距 ≥ 12dp;文字与所在容器边缘 ≥ 12dp;
- 列表行用 `SwitchPreference` / `ArrowPreference` 等现成行组件,不要手搓行布局。

**配色(解决"主题色按钮又深又突兀")**
- **浅色主题下,大面积填充(主按钮、选中态背景)禁止用深 primary 直铺**——
  那会在浅色界面上投下一块高对比深色。kit ≥ v2.3 的 `Button/TextButton` Primary
  变体已自动柔化:浅色= `primaryContainer + onPrimaryContainer`(柔和同族浅底+深字),深色= `primary + onPrimary`;
- 深 primary 只用于**小面积强调**:图标、链接、选中描边、小徽标;
- 需要大面积主题色氛围时开启**全局染色**( surfaces 带色、低饱和),而不是把 primary 铺满;
- 自绘任何选中态时,照同一规则:`primaryContainer/onPrimaryContainer`(浅)或 `primary/onPrimary`(深)。

## 红线(违反 = 返工)

1. **不自创**颜色 / 圆角 / 阴影 / 模糊 / 动效参数——一律用 kit 默认值与 `GlassTuning` 通道。
2. 不在业务代码里引入 Material 3 组件"补位";缺组件先查 `kit/components/`,再问用户。
3. 不改 `kit/` 内部实现;确需改:单独 commit + 说明理由,并跑 `bash tools/ci.sh`。
4. kit 行为与预期不符:先查 `docs/UI-INTEGRATION.md`「常见问题」,再回报,不要盲改。
5. 每个里程碑一个可回滚 commit(工具链升级 / kit 接入 / 主题接线 / 每屏替换)。
