#!/usr/bin/env bash
# =============================================================================
# NEW-UI kit 接入体检:逐项检查并给出修复提示
# 用法: bash tools/compat/doctor.sh /path/to/目标项目   (缺省为当前目录)
# =============================================================================
set -uo pipefail
TARGET="${1:-.}"
ok(){ printf '\033[1;32m✔\033[0m %s\n' "$*"; }
no(){ printf '\033[1;31m✘ %s\033[0m\n' "$*"; BAD=1; }
warn(){ printf '\033[1;33m⚠\033[0m %s\n' "$*"; }
hint(){ printf '    修复: %s\n' "$*"; }
BAD=0
[ -d "$TARGET" ] || { no "目录不存在: $TARGET"; exit 1; }
TARGET="$(cd "$TARGET" && pwd)"
echo "── NEW-UI kit 体检: $TARGET ──"

# 1 kit 模块
if [ -f "$TARGET/kit/build.gradle.kts" ]; then
  ok "kit/ 模块在位"
  V=$(grep -o 'VERSION: String = "[^"]*"' "$TARGET"/kit/src/main/java/com/zeroui/kit/theme/KitVersion.kt 2>/dev/null | cut -d'"' -f2)
  [ -n "${V:-}" ] && ok "引擎版本 KitVersion.VERSION = $V" || no "KitVersion.kt 缺失(请重新 integrate)"
else
  no "kit/ 模块缺失"; hint "bash tools/compat/integrate.sh $TARGET"
fi
# 2 settings
if grep -q 'include(":kit")' "$TARGET/settings.gradle.kts" 2>/dev/null || grep -q 'include(":kit")' "$TARGET/settings.gradle" 2>/dev/null; then
  ok "settings 包含 :kit"
else no "settings 没有 include(\":kit\")"; hint "bash tools/compat/integrate.sh $TARGET"; fi
# 3 catalog
CAT="$TARGET/gradle/libs.versions.toml"
if [ -f "$CAT" ]; then
  miss=0; for k in compose-bom miuix-ui miuix-preference miuix-blur miuix-nav miuix-icons materialkolor-utilities kyant-backdrop kyant-shapes androidx-navigationevent-compose; do
    grep -qE "^$k = " "$CAT" || { no "catalog 缺少别名 $k"; miss=1; }
  done
  [ "$miss" = 0 ] && ok "catalog 关键别名齐全"
else no "没有 gradle/libs.versions.toml"; hint "bash tools/compat/integrate.sh $TARGET"; fi
# 4 主模块依赖
DEP=$(grep -rl 'project(":kit")' "$TARGET" --include=build.gradle.kts 2>/dev/null | head -1)
[ -n "$DEP" ] && ok "主模块已依赖 :kit ($(basename "$(dirname "$DEP")"))" || { no "主模块没有 implementation(project(\":kit\"))"; hint "bash tools/compat/integrate.sh $TARGET"; }
# 5 接线代码
WIRED=$(grep -rl 'ZeroTheme(' "$TARGET" --include=*.kt 2>/dev/null | grep -v "^$TARGET/kit/" | head -1)
[ -n "$WIRED" ] && ok "已接线 ZeroTheme (${WIRED#$TARGET/})" || { no "没找到 ZeroTheme( 接线"; hint "见 docs/UI-INTEGRATION.md 场景二的最小样例"; }
CTRL=$(grep -rl 'LocalAppController' "$TARGET" --include=*.kt 2>/dev/null | grep -v "^$TARGET/kit/" | head -1)
[ -n "$CTRL" ] && ok "已提供 LocalAppController" || warn "未见 LocalAppController(非必需,但设置页需要)"

[ "$BAD" = 0 ] && printf '\033[1;32m全部通过 ✔ 可以 ./gradlew :app:assembleDebug\033[0m\n' || printf '\033[1;31m存在未通过项,按提示修复后重跑\033[0m\n'
exit $BAD
