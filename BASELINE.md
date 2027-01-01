# 重构基线(v2.26 / d3e5680 / 2026-12-10)

| 指标 | 值 | 采集方式 |
|---|---|---|
| 主源码 LOC | 27,573 行(app+kit main)/ 106 个 kt 文件 | wc -l |
| 测试 LOC | 1,155 行 / 21 文件 / 74 @Test | wc -l+grep |
| 测试通过率 | 74/74(100%,v2.26 全量门禁) | testDebugUnitTest |
| 公共 API | kit/api/kit.api:100 类 / 804 行,门禁强制一致 | api dump/check |
| 字符串资源 | app 564 条 + kit 33 条 ×3 语言,parity 门禁 | grep+parity |
| 全量门禁耗时 | 7m48s(冷环境,max-workers=1,R8) | v2.26 构建记录 |

## 门禁命令(重构全程每批后必跑)
```
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 GRADLE_USER_HOME=/opt/gradle-home \
./gradlew testDebugUnitTest :app:assembleRelease lintDebug --max-workers=1 --no-daemon \
-Dorg.gradle.jvmargs="-Xmx1536m -XX:+UseSerialGC -XX:MaxMetaspaceSize=768m" \
-Pkotlin.compiler.execution.strategy=in-process
# + tokens check / api check / 三语 parity
```

## 行为等价判据
- 现有 74 测试全绿(禁删禁改断言)
- 公开 API 签名不变(kit.api diff 为空)
- 产物体积/版本行为不变(aapt 校验)
