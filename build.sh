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

VERSION_NAME="$(sed -n 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"\([^"]*\)".*/\1/p' app/build.gradle.kts | head -n1)"
if [ -z "$VERSION_NAME" ]; then
  echo "Не удалось определить versionName из app/build.gradle.kts" >&2
  exit 1
fi
APK_NAME="NerfPrice-$VERSION_NAME.apk"
UNSIGNED_NAME="NerfPrice-$VERSION_NAME-unsigned.apk"

OUT="app/build/outputs/apk/release"
if [ -f "$OUT/app-release.apk" ]; then
  cp "$OUT/app-release.apk" "$APK_NAME"
  echo "Готово: $APK_NAME"
  ls -lh "$APK_NAME"
elif [ -f "$OUT/app-release-unsigned.apk" ]; then
  cp "$OUT/app-release-unsigned.apk" "$UNSIGNED_NAME"
  echo "keystore.properties не найден — собран неподписанный APK: $UNSIGNED_NAME"
  ls -lh "$UNSIGNED_NAME"
else
  echo "Не найден выходной APK в $OUT" >&2
  exit 1
fi
