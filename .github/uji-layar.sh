#!/usr/bin/env bash
# Menjalankan semua layar dengan data contoh.
set -uo pipefail
out=androidApp/build/outputs/apk
app=com.janaka.presensi
mkdir -p layar
# Peluncur emulator yang lambat memunculkan dialog yang menutupi aplikasi.
adb shell settings put global hide_error_dialogs 1
adb install -g "$(ls $out/github/debug/*.apk)"
adb install "$(ls $out/androidTest/github/debug/*.apk)"
adb logcat -c
# Animasi sistem tetap menyala, sama seperti HP pengguna.
adb shell am instrument -w -e tema "${1:-LIGHT}" "$app.test/$app.WalkRunner" | tee layar/hasil.txt
adb pull "/sdcard/Android/data/$app/files/layar" layar/gambar || true
adb logcat -d -b crash > layar/crash.txt
adb logcat -d -t 3000 > layar/logcat.txt

grep -q "^OK (" layar/hasil.txt || { echo "::error::Uji layar gagal"; exit 1; }
