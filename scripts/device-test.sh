#!/usr/bin/env bash
# Runs the on-device smoke test on a connected emulator and collects screenshots.
# Usage: scripts/device-test.sh <night: yes|no> <font scale>
set -u
NIGHT="${1:-no}"
FONT="${2:-1.0}"
PKG=com.saroswatroy.nudge
OUT=device-results
mkdir -p "$OUT/shots"

adb wait-for-device
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell settings put system font_scale "$FONT"
adb shell cmd uimode night "$NIGHT" >/dev/null 2>&1 || true
sleep 3

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

adb logcat -c
adb shell am instrument -w -e notClass "$PKG.ShowcaseTest,$PKG.SkyGalleryTest" "$PKG.test/androidx.test.runner.AndroidJUnitRunner" | tee "$OUT/instrument.txt"

for f in $(adb shell run-as "$PKG" ls files/shots 2>/dev/null | tr -d '\r'); do
  adb exec-out run-as "$PKG" cat "files/shots/$f" > "$OUT/shots/$f"
  echo "SHOT $f $(base64 -w0 "$OUT/shots/$f")"
done
adb logcat -d -b crash > "$OUT/crash.txt" 2>/dev/null || true
adb shell getprop ro.build.version.release > "$OUT/android-version.txt"
adb shell wm size >> "$OUT/android-version.txt"
adb shell wm density >> "$OUT/android-version.txt"

grep -q "^OK (" "$OUT/instrument.txt"
