#!/usr/bin/env bash
# Runs the screen tests on the emulator that is already running.
# Sets a location, because Discover needs one, and turns the network off, so no test can call a paid API.
set -euo pipefail
cd "$(dirname "$0")"

SERIAL=$(adb devices | awk '/^emulator-[0-9]+\tdevice$/ { print $1; exit }')
if [ -z "$SERIAL" ]; then
  echo "Start an emulator first. These tests clear the app's data, so they don't run on a phone." >&2
  exit 1
fi
export ANDROID_SERIAL="$SERIAL"

restore() { adb shell svc wifi enable; adb shell svc data enable; }
trap restore EXIT
adb shell svc wifi disable
adb shell svc data disable

adb shell settings put secure location_mode 3
# Android only keeps a location that arrives while something is listening, so keep sending it.
( while true; do adb emu geo fix -122.4484 37.8029 > /dev/null 2>&1 || true; sleep 2; done ) &
GEO=$!
trap 'kill $GEO 2> /dev/null || true; restore' EXIT

./gradlew :app:connectedDebugAndroidTest --stacktrace
