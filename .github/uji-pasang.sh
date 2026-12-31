#!/usr/bin/env bash
# Memasang APK yang akan diterbitkan seperti di HP pegawai: di atas aplikasi lama, bersih, dan
# sebagai pembaruan dari setiap rilis sebelumnya. Pemakaian: uji-pasang.sh <apk>
set -uo pipefail
apk=$1
app=com.janaka.presensi
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
platform=$(ls -d "$ANDROID_HOME"/platforms/android-* | sort -V | tail -1)
tmp=$(mktemp -d)
gagal() { echo "::error::$1"; exit 1; }
pasang() { adb install "$@" 2>&1 | tr -d '\r' | tail -3; }

adb shell settings put global hide_error_dialogs 1

echo "== Aplikasi lama: ID sama, versionCode 1000000, kunci lain"
cat > "$tmp/AndroidManifest.xml" <<X
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$app"
    android:versionCode="1000000" android:versionName="1.0.0">
  <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="34"/>
  <application android:hasCode="false" android:label="lama"/>
</manifest>
X
"$tools/aapt2" link -o "$tmp/lama.apk" --manifest "$tmp/AndroidManifest.xml" -I "$platform/android.jar" || gagal "APK tiruan gagal dibuat"
keytool -genkeypair -keystore "$tmp/lama.jks" -storepass android -alias lama -keyalg RSA -dname CN=lama 2>/dev/null
"$tools/apksigner" sign --ks "$tmp/lama.jks" --ks-pass pass:android "$tmp/lama.apk"
pasang "$tmp/lama.apk" | grep Success || gagal "APK tiruan gagal dipasang"

mkdir "$tmp/rilis"
gh release download v1.1.0 --repo "${GITHUB_REPOSITORY}" --pattern '*.apk' --dir "$tmp/rilis"
gh release download v1.0.0 --repo "${GITHUB_REPOSITORY}" --pattern '*.apk' --dir "$tmp/rilis"
echo "1.1.0 di atas aplikasi lama: $(pasang -r "$tmp/rilis/JANAKA-Presensi-1.1.0.apk")"
hasil=$(pasang -r "$apk")
echo "Versi ini di atas aplikasi lama: $hasil"
grep -q "VERSION_DOWNGRADE" <<<"$hasil" && gagal "versionCode masih lebih kecil daripada aplikasi lama"
adb uninstall "$app"

echo "== Pasang bersih"
pasang "$apk" | grep Success || gagal "APK tidak dapat dipasang"
adb logcat -c
adb shell am start -W -n "$app/.MainActivity"
sleep 15
[ -n "$(adb shell pidof "$app")" ] || { adb logcat -d -b crash; gagal "Aplikasi berhenti saat dibuka"; }
adb uninstall "$app"

# APK CI ditandatangani kunci sementara, jadi pembaruan hanya dapat diuji pada APK rilis.
cert() { "$tools/apksigner" verify --print-certs "$1" 2>/dev/null | sed -n 's/.*certificate SHA-256 digest: //p' | head -1; }
for lama in "$tmp"/rilis/*.apk; do
  [ "$(cert "$lama")" = "$(cert "$apk")" ] || { echo "Lewati pembaruan: kunci berbeda"; continue; }
  echo "== Pembaruan dari $(basename "$lama")"
  pasang "$lama" | grep Success || gagal "Rilis lama gagal dipasang"
  pasang -r "$apk" | grep Success || gagal "Pembaruan dari $(basename "$lama") gagal"
  adb uninstall "$app"
done
echo "LULUS"
