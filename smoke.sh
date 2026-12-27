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

# A wallpaper, through Android's photo picker
python3 - <<'P'
import struct, zlib
w, h = 1200, 900
rows = b''.join(b'\0' + b''.join(bytes((40 + 180 * y // h, 90 + 60 * x // w, 200 - 150 * y // h)) if (x - 600) ** 2 + (y - 450) ** 2 > 40000 else b'\xff\xdc\x78' for x in range(w)) for y in range(h))
part = lambda t, d: struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
open('test.png', 'wb').write(b'\x89PNG\r\n\x1a\n' + part(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 2, 0, 0, 0)) + part(b'IDAT', zlib.compress(rows)) + part(b'IEND', b''))
P
adb push test.png /sdcard/Pictures/test.png
adb shell content call --uri content://media --method scan_volume --arg external_primary || true
adb shell am start -W -n my.crossbar.home/.HomeActivity
sleep 1
for k in 1 2 3; do adb shell input keyevent DPAD_LEFT; done
for k in 1 2 3 4 5 6 7; do adb shell input keyevent DPAD_DOWN; done
sleep 1
adb exec-out screencap -p > shots/4.png
adb shell input keyevent ENTER
sleep 8
adb exec-out screencap -p > shots/5.png
adb shell uiautomator dump /sdcard/ui.xml || true
adb pull /sdcard/ui.xml shots/ui.xml || true
XY=$(python3 - <<'P'
import re
s = open('shots/ui.xml').read()
m = re.search(r'content-desc="(?:Photo|Image|Media)[^"]*taken[^"]*"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s)
if m:
    a, b, c, d = map(int, m.groups())
    print((a + c) // 2, (b + d) // 2)
P
)
if [ -n "$XY" ]; then adb shell input tap $XY; else echo "no photo found in the picker"; fi
sleep 6
adb exec-out screencap -p > shots/6.png

# A tab of one's own. tap: the middle of what has this text or description
tap() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null && adb pull /sdcard/ui.xml shots/ui.xml >/dev/null
  XY=$(python3 - "$1" <<'P'
import re, sys
s = open('shots/ui.xml').read()
t = re.escape(sys.argv[1])
m = re.search(r'<node[^>]*?(?:text|content-desc)="' + t + r'"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s, re.I)
if not m: sys.exit('not on the screen: ' + sys.argv[1])
a, b, c, d = map(int, m.groups())
print((a + c) // 2, (b + d) // 2)
P
)
  adb shell input tap $XY
  sleep 2
}
adb shell input keyevent DPAD_DOWN; adb shell input keyevent DPAD_DOWN; sleep 1; adb shell input keyevent DPAD_UP; sleep 1
adb shell input keyevent ENTER; sleep 2
adb exec-out screencap -p > shots/7.png
tap "Add a tab"
adb shell input text Work; sleep 1
tap Next
adb exec-out screencap -p > shots/8.png
tap Briefcase
tap Calendar
tap Contacts
adb exec-out screencap -p > shots/9.png
tap Done
sleep 1
adb exec-out screencap -p > shots/10.png
adb shell uiautomator dump /sdcard/ui.xml >/dev/null && adb pull /sdcard/ui.xml shots/ui.xml >/dev/null
grep -q 'content-desc="Work, Calendar"' shots/ui.xml || { echo "the new tab is not there"; exit 1; }
# It is still there after a restart
adb shell am force-stop my.crossbar.home
adb shell am start -W -n my.crossbar.home/.HomeActivity
sleep 6
for k in 1 2 3 4 5 6 7 8 9; do adb shell input keyevent DPAD_RIGHT; done
sleep 2
adb exec-out screencap -p > shots/11.png
adb shell uiautomator dump /sdcard/ui.xml >/dev/null && adb pull /sdcard/ui.xml shots/ui.xml >/dev/null
grep -q 'content-desc="Work, Calendar"' shots/ui.xml || { echo "the new tab was lost"; exit 1; }
adb logcat -d > shots/log.txt
if grep -E 'FATAL EXCEPTION|E Crossbar' -A25 shots/log.txt | grep -E 'crossbar|Crossbar' ; then echo "it crashed"; exit 1; fi
adb shell pidof my.crossbar.home
