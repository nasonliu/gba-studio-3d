#!/usr/bin/env bash
# GBA Studio 3D Android 编译环境变量默认值（可通过外部同名环境变量覆盖，兼容 CI 与本机目录）
export COPYFILE_DISABLE="${COPYFILE_DISABLE:-1}"
export JAVA_HOME="${JAVA_HOME:-/Volumes/MacDevTools/android-env/jdk-17/Contents/Home}"
export ANDROID_HOME="${ANDROID_HOME:-/Volumes/MacDevTools/android-env/sdk}"
export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$ANDROID_HOME}"
export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-$ANDROID_HOME/ndk/26.3.11579264}"
export GRADLE_USER_HOME="${GRADLE_USER_HOME:-/Volumes/MacDevTools/android-env/gradle-home}"
export GBA_BUILD_DIR="${GBA_BUILD_DIR:-/Volumes/MacDevTools/android-env/builds/gba-studio}"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/build-tools/34.0.0:$PATH"
