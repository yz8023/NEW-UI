# 第三方声明

## 依赖

| 项目 | 许可证 | 地址 |
| --- | --- | --- |
| Jetpack Compose、AndroidX | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| Miuix | Apache-2.0 | https://github.com/compose-miuix-ui/miuix |
| Backdrop | Apache-2.0 | https://github.com/Kyant0/AndroidLiquidGlass |
| Shapes | Apache-2.0 | https://github.com/Kyant0/Shapes |
| MaterialKolor | MIT | https://github.com/jordond/MaterialKolor |
| AboutLibraries | Apache-2.0 | https://github.com/mikepenz/AboutLibraries |
| kotlinx.serialization、kotlinx.coroutines | Apache-2.0 | https://github.com/Kotlin |
| yz8023/ui（图标素材、玻璃参数与动效参考） | MIT | https://github.com/yz8023/ui |

## 源文件

以下文件包含第三方代码，按 Apache-2.0 使用，并调整了包名、内部依赖和参数：

- `kit/src/main/java/com/zeroui/kit/effect` 中带 `compose-miuix-ui contributors` 版权头的文件，来自 Miuix。
- `kit/src/main/java/com/zeroui/kit/glass` 中的液态玻璃控件与手势动画，基于 AndroidLiquidGlass 示例。
- `app/src/main/res/drawable/ic_launcher_*` 与 `ic_logo.xml` 中的 Android 机器人图形，来自 Android 项目模板。
- `app/src/main/res/drawable/ic_launcher_foreground_galaxy.xml`、`ic_launcher_foreground_coral.xml`
  及对应 mipmap/颜色资源，来自 [yz8023/ui](https://github.com/yz8023/ui)（MIT，Copyright (c) 2026 yz8023）。

许可证全文：https://www.apache.org/licenses/LICENSE-2.0
