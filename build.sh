#!/usr/bin/env bash
# KEYFORGE · CloudPhone2K 一键构建 APK (Linux / macOS)
# 产出: app/build/outputs/apk/release/app-release-unsigned.apk
#       app/build/outputs/apk/debug/app-debug.apk (可直接装)
set -e
cd "$(dirname "$0")"

BUILD_TYPE="${1:-debug}"
GRADLE_VER="8.2"
AGP_SDK="android-34"

# 1) 确保 JDK 17
if ! java -version 2>&1 | grep -q '"17'; then
  echo "[!] 需要 JDK 17。请安装: sudo apt install openjdk-17-jdk  (macOS: brew install temurin@17)"
  exit 1
fi

# 2) 确保 Android SDK
SDK="${ANDROID_HOME:-$HOME/android-sdk}"
if [ ! -d "$SDK/platforms/$AGP_SDK" ]; then
  echo "[*] 下载 Android cmdline-tools -> $SDK"
  mkdir -p "$SDK/cmdline-tools"
  TMP=$(mktemp -d)
  curl -L -o "$TMP/clt.zip" "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
  unzip -q "$TMP/clt.zip" -d "$TMP"
  mv "$TMP/cmdline-tools" "$SDK/cmdline-tools/latest"
  export ANDROID_HOME="$SDK"
  yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --licenses >/dev/null 2>&1 || true
  "$SDK/cmdline-tools/latest/bin/sdkmanager" "platform-tools" "platforms;android-34" "build-tools;34.0.0"
fi
export ANDROID_HOME="$SDK"
[ -f "$SDK/platforms/$AGP_SDK/android.jar" ] || { echo "[!] SDK 未就绪"; exit 1; }

# 3) 生成 gradle wrapper (若缺失)
if [ ! -f "./gradlew" ]; then
  echo "[*] 拉取 Gradle $GRADLE_VER 并生成 wrapper"
  TMP2=$(mktemp -d)
  curl -L -o "$TMP2/g.zip" "https://services.gradle.org/distributions/gradle-$GRADLE_VER-bin.zip"
  unzip -q "$TMP2/g.zip" -d "$TMP2"
  "$TMP2/gradle-$GRADLE_VER/bin/gradle" wrapper --gradle-version "$GRADLE_VER"
fi

# 4) 构建
chmod +x gradlew
echo "[*] ./gradlew assemble$(echo $BUILD_TYPE | sed 's/.*/\u&/')"
./gradlew "assemble$(echo $BUILD_TYPE | sed 's/.*/\u&/')" --no-daemon

echo ""
echo "[✓] APK 输出："
find app/build/outputs/apk -name "*.apk" -exec ls -la {} \;
