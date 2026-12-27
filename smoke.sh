#!/usr/bin/env bash
# On the emulator of the build: installs the app, uses it a little, and fails if it crashed.
set -eu
adb install -r crossbar.apk
adb logcat -c
adb shell cmd package set-home-activity my.crossbar.home/.HomeActivity
adb shell am start -W -n my.crossbar.home/.HomeActivity
sleep 12
mkdir -p shots
adb exec-out screencap -p > shots/1.png
for k in DPAD_RIGHT DPAD_DOWN DPAD_DOWN; do adb shell input keyevent $k; sleep 1; done
adb exec-out screencap -p > shots/2.png
adb shell input keyevent BUTTON_X; sleep 1; adb shell input text se; sleep 3
adb exec-out screencap -p > shots/3.png
adb shell input keyevent BUTTON_B; sleep 1
adb logcat -d > shots/log.txt
if grep -E 'FATAL EXCEPTION|E Crossbar' -A25 shots/log.txt | grep -E 'crossbar|Crossbar' ; then echo "it crashed"; exit 1; fi
adb shell pidof my.crossbar.home
