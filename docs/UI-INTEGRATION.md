# NEW-UI 接入指南(小白友好版)

NEW-UI 分两层,更新和复用都围绕这个分层:

```
kit/    ← UI 引擎(主题、玻璃卡片、设置组件、动效、全局染色……)
app/    ← 业务层(演示页面、设置页、快照数据、你的业务代码写在这里)
tools/  ← 质量门禁(tokens 检查、public API 检查、兼容性脚本)
```

引擎版本由 `kit/src/main/java/com/zeroui/kit/theme/KitVersion.kt` 标记,
`tools/compat/doctor.sh` 会读出来给你核对。

---

## 场景一:以 NEW-UI 为基础开发自己的项目(推荐)

fork / clone 本仓库,把你的业务写进 `app/`,`kit/` 不要动。

**UI 有更新/修了 bug,怎么一键跟进?**

方法 A(git 同步,推荐):
```bash
git remote add upstream https://github.com/yz8023/NEW-UI.git
git fetch upstream
git merge upstream/main          # kit/ 下的更新会自动进来
bash tools/compat/doctor.sh .    # 体检确认没接坏
```

方法 B(只换 UI 引擎,不碰业务代码):从 Release 下载源码,覆盖本仓库的
`kit/` 与 `tools/` 目录,然后:
```bash
bash tools/compat/integrate.sh . --update
bash tools/compat/doctor.sh .
```

**约定(避免合并冲突):**
- 业务代码只写在 `app/` 里;别改 `kit/` 内部的函数签名。
- 设置项要加字段时:在 `app` 的 `AppSettings` 加字段,并在
  `toThemeSettings()` 映射到 kit 的 `ThemeSettings`(漏映射 = 滑杆不生效,血泪教训)。
- 提交前跑一次门禁:`bash tools/ci.sh`(单测+lint+tokens+API 全查)。

---

## 场景二:把其他项目套用这套 UI

### A. 轻量级:主题 + 全部 UI 组件(现有项目保留自己的业务)

一条命令接入(幂等,重复跑安全):
```bash
bash tools/compat/integrate.sh /path/to/你的项目
bash tools/compat/doctor.sh /path/to/你的项目
```

脚本做的事:拷贝 `kit/` → `settings.gradle.kts` 加 `include(":kit")` →
根构建文件声明插件 → `gradle/libs.versions.toml` 补齐全部依赖别名
(**你已有的别名沿用你的版本,不会被覆盖**)→ 主模块加
`implementation(project(":kit"))`。

最小接线样例(只依赖 kit,可直接编译):
```kotlin
import com.zeroui.kit.theme.*

setContent {
    ZeroTheme(
        ThemeSettings(
            darkMode = DarkMode.System,      // 跟随系统深色
            glassMode = GlassMode.Frosted,   // 磨砂玻璃
            glassPrimaryMix = 0.12f,         // 主题染色混入玻璃(0..1)
        ),
    ) {
        // 这里开始,kit 的组件随便用:
        ListCard { Text("你好,NEW-UI") }
    }
}
```

### B. 完整外观系统(设置页 / 外观快照 / 全局染色 / 图标风格)

推荐直接 fork 整个模板,把你的页面替换演示内容——外观数据层
(`data/AppSettings`、快照存储、设置页)和几百条文案是一体的。
只想要数据层时按清单拷:

```
app/src/main/java/com/zeroui/template/data/          # AppSettings / SettingsRepository / 快照 / 取色
app/src/main/java/com/zeroui/template/feature/settings/   # 设置页 + AppController
app/src/main/res/values*/strings.xml                 # 三语文案(按需合并)
```

拷完同样跑 `doctor.sh`,并把 `MainActivity` 的接线照抄
(见 `app/src/main/java/com/zeroui/template/MainActivity.kt` 的 `setContent`)。

---

## 修了 bug 想推给所有用这套 UI 的项目?

1. 修复写在 `kit/` 里(能进 kit 的别放 app);
2. `KitVersion.VERSION` 升一位;
3. 跑 `bash tools/ci.sh` 全绿后发 Release;
4. 其他项目执行 `bash tools/compat/integrate.sh <项目> --update` 即完成补充和修复,
   `doctor.sh` 全绿即收工。

## 常见问题

- **tokens/api 门禁是什么?** `tools/check/tokens.cjs` 防止 UI 常量越界,
  `tools/api/api.cjs` 盯 kit 对外 API 变化;接入自己项目后可不跑,但在本仓库内改动 kit 必须跑。
- **为什么图标/开关染色了卡片没染色?** 卡片材质分三路(实心/磨砂/液态),
  染色在 `kit/components/Card.kt` 的每个分支各自处理——新材质记得也接 `tuning.primaryMix`。
- **minSdk?** kit 需要 24;主项目 compileSdk 37、JDK 21。
