#!/usr/bin/env bash
# Membuka APK rilis yang sudah diperkecil R8 dan memastikan tidak berhenti.
set -uo pipefail
out=androidApp/build/outputs/apk
app=com.janaka.presensi
mkdir -p layar
# Peluncur emulator yang lambat memunculkan dialog yang menutupi aplikasi.
adb shell settings put global hide_error_dialogs 1
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
keytool -genkeypair -keystore /tmp/uji.jks -storepass android -alias uji -keyalg RSA -dname CN=uji 2>/dev/null
"$tools/apksigner" sign --ks /tmp/uji.jks --ks-pass pass:android --out /tmp/rilis.apk "$(ls $out/github/release/*.apk)"
bash .github/uji-pasang.sh /tmp/rilis.apk || exit 1
# Rilis terakhir memakai kunci asli, jadi hanya di sini pembaruan antarversi benar-benar teruji.
gh release download --repo "$GITHUB_REPOSITORY" --pattern '*.apk' --dir /tmp/terbit
bash .github/uji-pasang.sh "$(ls /tmp/terbit/*.apk)" || exit 1
adb install -g /tmp/rilis.apk
adb logcat -c
adb shell am start -W -n "$app/.MainActivity"
sleep 15
pid=$(adb shell pidof "$app")
adb exec-out screencap -p > layar/rilis.png
adb logcat -d -b crash | tee layar/crash-rilis.txt

[ -n "$pid" ] && ! grep -q "$app" layar/crash-rilis.txt || { echo "::error::APK rilis berhenti saat dibuka"; exit 1; }
