#!/bin/bash
# 合并版构建脚本：工具箱(Compose) + 浩航启动器 -> 单个 APK
set -e
cd "$(dirname "$0")"

# 签名口令从环境变量或 local.properties 读取（不要写进仓库）
KS_PASS="${KS_PASS:-$(sed -n 's/^keystore\.pass=//p' local.properties 2>/dev/null)}"
[ -n "$KS_PASS" ] || { echo "缺少签名口令：设置环境变量 KS_PASS，或在 local.properties 里加 keystore.pass=你的口令"; exit 1; }

BT="${ANDROID_BUILD_TOOLS:-/opt/android-sdk/build-tools/36.0.0}"
GRADLE="${GRADLE_BIN:-/opt/gradle/gradle-8.13/bin/gradle}"
JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-arm64}" ANDROID_HOME="${ANDROID_HOME:-/opt/android-sdk}" \
"$GRADLE" :app:assembleRelease --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx3072m -Dfile.encoding=UTF-8" -x lintVitalAnalyzeRelease

KS=keystore/liyue-release.jks; [ -f "$KS" ] || KS="$HOME/liyue/keystore/liyue-release.jks"
[ -f "$KS" ] || { echo "找不到签名文件 $KS（keystore 不在仓库里，需要自己放）"; exit 1; }
"$BT/apksigner" sign --ks "$KS" --ks-key-alias "${KS_ALIAS:-liyue}" \
  --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" \
  --out /tmp/haohang-merged.apk app/build/outputs/apk/release/app-release-unsigned.apk
"$BT/apksigner" verify --print-certs /tmp/haohang-merged.apk | head -2
echo "产物: /tmp/haohang-merged.apk"
