#!/usr/bin/env bash
# Menjalankan semua layar dengan data contoh, lalu membuka APK rilis yang sudah diperkecil R8.
set -uo pipefail
out=androidApp/build/outputs/apk
app=com.janaka.presensi
mkdir -p layar
adb install -g "$(ls $out/github/debug/*.apk)"
adb install "$(ls $out/androidTest/github/debug/*.apk)"
adb logcat -c
# Animasi sistem tetap menyala, sama seperti HP pengguna.
adb shell am instrument -w "$app.test/$app.WalkRunner" | tee layar/hasil.txt
adb pull "/sdcard/Android/data/$app/files/layar" layar/gambar || true
adb logcat -d -b crash > layar/crash.txt
adb logcat -d -t 3000 > layar/logcat.txt
adb uninstall "$app"

tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
keytool -genkeypair -keystore /tmp/uji.jks -storepass android -alias uji -keyalg RSA -dname CN=uji 2>/dev/null
"$tools/apksigner" sign --ks /tmp/uji.jks --ks-pass pass:android --out /tmp/rilis.apk "$(ls $out/github/release/*.apk)"
adb install -g /tmp/rilis.apk
adb logcat -c
adb shell am start -W -n "$app/.MainActivity"
sleep 15
pid=$(adb shell pidof "$app")
adb exec-out screencap -p > layar/rilis.png
adb logcat -d -b crash | tee layar/crash-rilis.txt

grep -q "^OK (" layar/hasil.txt || { echo "::error::Uji layar gagal"; exit 1; }
[ -n "$pid" ] && ! grep -q "$app" layar/crash-rilis.txt || { echo "::error::APK rilis berhenti saat dibuka"; exit 1; }
