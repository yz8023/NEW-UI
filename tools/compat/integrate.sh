#!/usr/bin/env bash
# =============================================================================
# NEW-UI kit 一键接入 / 一键更新(小白友好:照抄命令即可)
#
# 用法:
#   bash tools/compat/integrate.sh /path/to/目标项目            # 首次接入
#   bash tools/compat/integrate.sh /path/to/目标项目 --update   # 更新 kit 到本仓库版本
#
# 全部步骤幂等,重复执行安全。完成后请运行 doctor.sh 验证:
#   bash tools/compat/doctor.sh /path/to/目标项目
# =============================================================================
set -euo pipefail

SRC="$(cd "$(dirname "$0")/../.." && pwd)"
TARGET="${1:-}"
KIT_VERSION=$(grep -o 'VERSION: String = "[^"]*"' "$SRC/kit/src/main/java/com/zeroui/kit/theme/KitVersion.kt" | cut -d'"' -f2)

say()  { printf '\033[1;32m[OK]\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33m[!]\033[0m %s\n' "$*"; }
die()  { printf '\033[1;31m[X] %s\033[0m\n' "$*" >&2; exit 1; }

[ -n "$TARGET" ] || die "用法: bash tools/compat/integrate.sh /path/to/目标项目 [--update]"
[ -d "$TARGET" ] || die "目标目录不存在: $TARGET"
TARGET="$(cd "$TARGET" && pwd)"
[ -f "$SRC/kit/build.gradle.kts" ] || die "本仓库缺少 kit/ 模块"

SETTINGS="$TARGET/settings.gradle.kts"; [ -f "$SETTINGS" ] || SETTINGS="$TARGET/settings.gradle"
[ -f "$SETTINGS" ] || die "目标项目没有 settings.gradle(.kts)"
[ -f "$TARGET/gradle/libs.versions.toml" ] || die "目标项目缺少 gradle/libs.versions.toml"
command -v python3 >/dev/null || die "需要 python3"

# 主模块:优先 app/,其次任何含 src/main + build.gradle.kts 的目录
APPMOD=""
for cand in "$TARGET/app" "$TARGET/androidApp" "$TARGET/application" "$TARGET"/*/; do
  if [ -f "$cand/build.gradle.kts" ] && [ -d "$cand/src/main" ]; then APPMOD="$cand"; break; fi
done
[ -n "$APPMOD" ] || die "找不到主模块(需含 src/main 与 build.gradle.kts)"

echo "── NEW-UI kit v$KIT_VERSION 接入 ${TARGET##*/} ──"

# 1. kit/ 模块整体拷贝(旧目录直接替换,build/ 不带)
rm -rf "$TARGET/kit"
mkdir -p "$TARGET/kit"
(cd "$SRC/kit" && tar cf - --exclude=build .) | (cd "$TARGET/kit" && tar xf -)
say "kit/ 已拷贝(引擎 $KIT_VERSION)"

# 2. settings 增加 include(":kit")
if grep -q 'include(":kit")' "$SETTINGS"; then
  say "settings 已有 :kit"
else
  printf '\ninclude(":kit") // NEW-UI kit\n' >> "$SETTINGS"
  say "settings.gradle: include(\":kit\") 已加"
fi

# 3. 根构建文件:插件 apply false(若无根 build 文件则跳过并提示)
ROOTBUILD="$TARGET/build.gradle.kts"; [ -f "$ROOTBUILD" ] || ROOTBUILD="$TARGET/build.gradle"
if [ -f "$ROOTBUILD" ]; then
  for line in 'alias(libs.plugins.android.library) apply false' 'alias(libs.plugins.kotlin.compose) apply false'; do
    if grep -qF "$line" "$ROOTBUILD"; then continue; fi
    if grep -q '^plugins {' "$ROOTBUILD"; then
      python3 - "$ROOTBUILD" "$line" <<'PY'
import sys
p, line = sys.argv[1], sys.argv[2]
s = open(p).read()
i = s.index('plugins {')          # 在 plugins { ... } 首个 '}' 前插入
j = s.index('}', i)
s = s[:j] + '    ' + line + ' // NEW-UI kit\n' + s[j:]
open(p, 'w').write(s)
PY
    else
      printf 'plugins {\n    %s // NEW-UI kit\n}\n' "$line" >> "$ROOTBUILD"
    fi
  done
  say "根构建插件声明就绪"
else
  warn "无根 build 文件:请自行声明 android-library / kotlin-compose 插件(apply false)"
fi

# 4. catalog 合并:缺失别名按段插入,已有别名沿用目标项目版本
python3 - "$TARGET/gradle/libs.versions.toml" <<'PY'
import sys, re
p = sys.argv[1]
s = open(p).read()
VERSIONS = {
 'compileSdk':'37','minSdk':'24','agp':'9.2.1','kotlin':'2.4.20','coreKtx':'1.19.0',
 'activityCompose':'1.13.0','composeBom':'2026.09.00','material3':'1.5.0-alpha29',
 'miuix':'0.9.4','materialKolor':'5.0.1','backdrop':'2.0.0','shapes':'1.2.0',
 'navigationEvent':'1.1.2','junit':'4.13.2','robolectric':'4.17',
}
LIBS = {
 'androidx-core-ktx':'{ group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }',
 'androidx-activity-compose':'{ group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }',
 'androidx-navigationevent-compose':'{ group = "androidx.navigationevent", name = "navigationevent-compose-android", version.ref = "navigationEvent" }',
 'compose-bom':'{ group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }',
 'compose-ui':'{ group = "androidx.compose.ui", name = "ui" }',
 'compose-ui-graphics':'{ group = "androidx.compose.ui", name = "ui-graphics" }',
 'compose-material3':'{ group = "androidx.compose.material3", name = "material3", version.ref = "material3" }',
 'miuix-ui':'{ group = "top.yukonga.miuix.kmp", name = "miuix-ui-android", version.ref = "miuix" }',
 'miuix-preference':'{ group = "top.yukonga.miuix.kmp", name = "miuix-preference-android", version.ref = "miuix" }',
 'miuix-icons':'{ group = "top.yukonga.miuix.kmp", name = "miuix-icons-android", version.ref = "miuix" }',
 'miuix-blur':'{ group = "top.yukonga.miuix.kmp", name = "miuix-blur-android", version.ref = "miuix" }',
 'miuix-nav':'{ group = "top.yukonga.miuix.kmp", name = "miuix-nav-android", version.ref = "miuix" }',
 'materialkolor-utilities':'{ group = "com.materialkolor", name = "material-color-utilities", version.ref = "materialKolor" }',
 'kyant-backdrop':'{ group = "io.github.kyant0", name = "backdrop", version.ref = "backdrop" }',
 'kyant-shapes':'{ group = "io.github.kyant0", name = "shapes", version.ref = "shapes" }',
 'compose-ui-test-junit4':'{ group = "androidx.compose.ui", name = "ui-test-junit4" }',
 'compose-ui-test-manifest':'{ group = "androidx.compose.ui", name = "ui-test-manifest" }',
 'robolectric':'{ group = "org.robolectric", name = "robolectric", version.ref = "robolectric" }',
 'junit':'{ group = "junit", name = "junit", version.ref = "junit" }',
}
PLUGINS = {
 'android-library':'{ id = "com.android.library", version.ref = "agp" }',
 'kotlin-compose':'{ id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }',
}
def insert(section, entries, kind):
    global s
    m = re.search(r'^\[' + section + r'\]\s*$', s, re.M)
    if not m:
        s += f'\n[{section}]\n' + ''.join(f'{k} = {v}\n' for k, v in entries.items())
        return len(entries)
    at = m.end()
    add = 0
    body_end = len(s)
    nxt = re.search(r'^\[\w[\w-]*\]\s*$', s[at:], re.M)
    if nxt: body_end = at + nxt.start()
    lines = []
    for k, v in entries.items():
        if not re.search(r'^' + re.escape(k) + r' = ', s, re.M):
            tag = ' # NEW-UI kit' if kind != 'version' else ' # NEW-UI kit'
            lines.append(f'{k} = {v}{tag}\n')
            add += 1
    if lines:
        s = s[:body_end] + ''.join(lines) + s[body_end:]
    return add
a = sum([
  insert('versions', {k: f'"{v}"' for k, v in VERSIONS.items()}, 'version'),
  insert('libraries', LIBS, 'lib'),
  insert('plugins', PLUGINS, 'plugin'),
])
open(p, 'w').write(s)
print(f'[OK] catalog 补齐 {a} 个别名(已有的沿用你的版本)')
PY

# 5. 主模块依赖 implementation(project(":kit"))
APPBUILD="$APPMOD/build.gradle.kts"
if grep -q 'project(":kit")' "$APPBUILD"; then
  say "主模块已依赖 :kit"
else
  printf '\ndependencies {\n    implementation(project(":kit")) // NEW-UI kit\n}\n' >> "$APPBUILD"
  say "主模块 build.gradle.kts 已加 implementation(project(\":kit\"))"
fi

cat <<'NEXT'

完成!接下来三步:
  1) 验证:   bash tools/compat/doctor.sh <目标项目>
  2) 接线:   在应用入口 setContent { ZeroTheme(settings.toThemeSettings()) { ... } }
              (完整样例见 docs/UI-INTEGRATION.md 场景二)
  3) 构建:   ./gradlew :app:assembleDebug
NEXT
echo "── 接入流程结束 ──"
