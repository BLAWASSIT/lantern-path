#!/usr/bin/env bash
# Installs the debug APK on a running emulator, opens the game and saves screenshots.
set -x
OUT=smoke
mkdir -p "$OUT"
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am start -n com.lanternpath.game/.MainActivity
sleep 12
adb exec-out screencap -p > "$OUT/1-home.png"

# Tap the first button whose text starts with "Play"
tap_text() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null
  adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null
  b=$(grep -o "text=\"$1[^\"]*\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$OUT/ui.xml" | head -1 | grep -o 'bounds="[^"]*"' | grep -o '[0-9]*' | tr '\n' ' ')
  set -- $b
  [ -n "$4" ] && adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}
# Consent form may show on first run in some regions; dismiss with back.
tap_text "Play" || { adb shell input keyevent 4; sleep 2; tap_text "Play"; }
sleep 4
adb exec-out screencap -p > "$OUT/2-level1.png"

# Drag across the board a few times so the line shows
W=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | cut -dx -f1)
H=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | cut -dx -f2)
adb shell input swipe $((W/2)) $((H/2)) $((W/4)) $((H/2)) 400
sleep 1
adb exec-out screencap -p > "$OUT/3-drag.png"
tap_text "Hint"
sleep 3
adb exec-out screencap -p > "$OUT/4-hint.png"

adb logcat -d > "$OUT/logcat.txt"
if grep -q "FATAL EXCEPTION" "$OUT/logcat.txt"; then
  grep -A30 "FATAL EXCEPTION" "$OUT/logcat.txt"
  exit 1
fi
exit 0
