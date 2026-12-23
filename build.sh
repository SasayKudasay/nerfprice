#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

TOOLCHAIN="${ANDROID_TOOLCHAIN:-$HOME/opencode-android/.toolchain}"

if [ -z "${JAVA_HOME:-}" ] && [ -d "$TOOLCHAIN/jdk" ]; then
  export JAVA_HOME="$TOOLCHAIN/jdk"
fi
if [ -z "${ANDROID_HOME:-}" ] && [ -d "$TOOLCHAIN/android-sdk" ]; then
  export ANDROID_HOME="$TOOLCHAIN/android-sdk"
fi
if [ -n "${ANDROID_HOME:-}" ]; then
  export ANDROID_SDK_ROOT="$ANDROID_HOME"
fi
if [ -n "${JAVA_HOME:-}" ]; then
  export PATH="$JAVA_HOME/bin:$PATH"
fi
if [ -n "${ANDROID_HOME:-}" ]; then
  export PATH="$ANDROID_HOME/platform-tools:$PATH"
fi

if [ -n "${GRADLE_BIN:-}" ]; then
  GRADLE="$GRADLE_BIN"
elif [ -x "$TOOLCHAIN/gradle/gradle-8.9/bin/gradle" ]; then
  GRADLE="$TOOLCHAIN/gradle/gradle-8.9/bin/gradle"
else
  GRADLE="./gradlew"
fi

if [ -n "${ANDROID_HOME:-}" ] && { [ ! -f local.properties ] || ! grep -q '^sdk.dir=' local.properties; }; then
  echo "sdk.dir=$ANDROID_HOME" > local.properties
fi

"$GRADLE" assembleRelease --console=plain

OUT="app/build/outputs/apk/release"
if [ -f "$OUT/app-release.apk" ]; then
  cp "$OUT/app-release.apk" NerfPrice.apk
  echo "Готово: NerfPrice.apk"
  ls -lh NerfPrice.apk
elif [ -f "$OUT/app-release-unsigned.apk" ]; then
  cp "$OUT/app-release-unsigned.apk" NerfPrice-unsigned.apk
  echo "keystore.properties не найден — собран неподписанный APK: NerfPrice-unsigned.apk"
  ls -lh NerfPrice-unsigned.apk
else
  echo "Не найден выходной APK в $OUT" >&2
  exit 1
fi
