#!/bin/sh
set -eu
JAVA_HOME="${JAVA_HOME:-$HOME/tools/jdk-21.0.13.1+2/Contents/Home}"
ANDROID_HOME="${ANDROID_HOME:-$HOME/tools/android-sdk}"
export JAVA_HOME ANDROID_HOME ANDROID_SDK_ROOT="$ANDROID_HOME"
exec ./gradlew --no-daemon :app:testDebugUnitTest "$@"
