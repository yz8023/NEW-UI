# 构建指南(给套用本模板的项目)

这套模板对构建环境要求很高,以下是硬性要求和常见失败对照。

## 硬性要求

| 项 | 要求 | 说明 |
|---|---|---|
| JDK | **21**(唯一支持版本) | AGP 9.x 强制;JDK 17 及以下直接失败 |
| Android SDK | compileSdk 37(+platform-tools、build-tools 36) | 预览版 SDK,需接受 license:`yes | sdkmanager --licenses` |
| Gradle | wrapper 9.4.1(首次自动下载 ~130MB) | 国内网络建议配代理或预下载放 `~/.gradle/wrapper/dists` |
| Node | ≥18 | `tools/check/tokens.cjs` 门禁用 |
| 内存 | Gradle ≥2GB 堆 | 仓库 gradle.properties 的 `-Xmx1536m` 是低内存沙箱值,真机建议调大 |

## 最容易炸的三个机制

1. **依赖校验锁(verification-metadata.xml,6209 行)**:所有依赖的 SHA-256 被钉死。换镜像源(阿里云等)必然报 hash 校验失败。要么直连 Google Maven(需代理),要么用 `--write-verification-metadata` 重新生成后提交。
2. **configuration-cache(默认开启)**:环境变量/JDK/SDK 路径一变,全量重配置,大量任务重跑,看起来像"构建坏了"。本地折腾时加 `org.gradle.configuration-cache=false`。
3. **前沿版本组合**:AGP 9.2.1 + Kotlin 2.4.20 + material3 1.5.0-alpha29 + compileSdk 37 全是 bleeding edge,互相之间有严格版本窗口;升级任何一项都可能需要同步升级其余全部。

## 常见报错对照

| 报错 | 原因 | 处理 |
|---|---|---|
| `Unsupported class file major version` / AGP 要求 JDK | JDK 版本不对 | 用 JDK 21,`JAVA_HOME` 指对 |
| `Could not resolve` + timeout | wrapper/依赖下载被墙 | 代理,或预置 wrapper dist |
| `Dependency verification failed` | 用了镜像源 | 见上,别换源 |
| `Failed to install the following SDK components` | license 未接受 / SDK 版本缺 | `sdkmanager --licenses`;装 platforms;android-37 |
| kotlin daemon OOM / `OutOfMemoryError` | 内存不足 | gradle.properties 调大 jvmargs;减少 `--max-workers` |
| `node: command not found`(ci.sh) | Node 缺失 | 装 Node ≥18 |
| R8 编译慢/失败 | fullMode + alpha 库 | 固定组合,勿单升一项 |

## 一条龙命令

```bash
export JAVA_HOME=<jdk21> GRADLE_USER_HOME=<缓存目录>
bash tools/ci.sh     # 与 CI 相同的完整门禁
```

单独出包:`./gradlew :app:assembleRelease`(R8 开);快速验证:`./gradlew :app:assembleDebug -Pzeroui.minify=false`。
