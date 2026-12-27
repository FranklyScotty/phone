#!/usr/bin/env bash
# Builds crossbar.apk with the plain Android SDK tools (no Gradle, no libraries).
#   build.sh [VERSION]
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
JAR=$(ls "$SDK"/platforms/android-*/android.jar | sort -V | tail -1)
BT=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)
echo "Using $JAR and $BT"
rm -rf out && mkdir -p out/classes out/dex
"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -o out/app.apk -I "$JAR" --manifest AndroidManifest.xml -A assets out/res.zip \
  --min-sdk-version 33 --target-sdk-version 36 --version-code "${1:-1}" --version-name "1.${1:-1}"
javac --release 17 -encoding UTF-8 -cp "$JAR" -d out/classes src/*.java
"$BT/d8" --release --min-api 33 --lib "$JAR" --output out/dex $(find out/classes -name '*.class')
(cd out/dex && zip -q ../app.apk classes.dex)
"$BT/zipalign" -f 4 out/app.apk out/aligned.apk
# Same key every build, so updates install over the old version.
"$BT/apksigner" sign --ks key.p12 --ks-pass pass:android --out crossbar.apk out/aligned.apk
"$BT/apksigner" verify crossbar.apk && ls -l crossbar.apk
