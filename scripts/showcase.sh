#!/usr/bin/env bash
# Captures store screenshots on a Pixel 10 Pro XL-sized emulator in dark theme.
set -u
PKG=com.saroswatroy.nudge
OUT=showcase
mkdir -p "$OUT"

adb wait-for-device
adb shell wm density 480
adb shell cmd uimode night yes
adb shell settings put system font_scale 1.0
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true

# Clean status bar: real current time, full signal and battery, no clutter.
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm "$(date -u +%H%M)"
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false -e powersave false
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 -e fully true
adb shell am broadcast -a com.android.systemui.demo -e command network -e mobile hide
adb shell am broadcast -a com.android.systemui.demo -e command network -e airplane hide
adb shell am broadcast -a com.android.systemui.demo -e command network -e satellite hide
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false
adb shell am broadcast -a com.android.systemui.demo -e command status -e volume hide -e bluetooth hide -e location hide -e alarm hide -e sync hide -e tty hide -e eri hide -e mute hide -e speakerphone hide -e zen hide
sleep 3

adb shell am instrument -w -e class "$PKG.ShowcaseTest,$PKG.SkyGalleryTest" "$PKG.test/androidx.test.runner.AndroidJUnitRunner" | tee "$OUT/instrument.txt"

for f in $(adb shell run-as "$PKG" ls files/showcase 2>/dev/null | tr -d '\r'); do
  adb exec-out run-as "$PKG" cat "files/showcase/$f" > "$OUT/$f"
done
adb shell wm size > "$OUT/device.txt"
adb shell wm density >> "$OUT/device.txt"
adb shell getprop ro.build.version.release >> "$OUT/device.txt"
ls -la "$OUT"
grep -q "^OK (" "$OUT/instrument.txt"
