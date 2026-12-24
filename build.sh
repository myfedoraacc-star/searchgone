#!/bin/bash
# Usage: ./build.sh <app folder> <output.apk>
# Needs (Ubuntu 24.04): openjdk-21-jdk-headless aapt apksigner zipalign dalvik-exchange libandroid-23-java
# Signs with $KEYSTORE, created on first use. Keep it: Android only accepts updates signed with the same key.
set -euo pipefail
src=$1 out=$2
sdk=/usr/lib/android-sdk/platforms/android-23/android.jar
key=${KEYSTORE:-$HOME/.searchgone.keystore}
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
mkdir "$tmp/gen" "$tmp/classes"

aapt package -f -M "$src/AndroidManifest.xml" -S "$src/res" -I "$sdk" -J "$tmp/gen" -F "$tmp/app.apk"
find "$src/java" "$tmp/gen" -name '*.java' > "$tmp/sources"
javac -nowarn -source 8 -target 8 -bootclasspath "$sdk" -d "$tmp/classes" @"$tmp/sources"
dalvik-exchange --dex --min-sdk-version=24 --output="$tmp/classes.dex" "$tmp/classes"
(cd "$tmp" && aapt add app.apk classes.dex >/dev/null)
zipalign -f 4 "$tmp/app.apk" "$tmp/aligned.apk"
[ -f "$key" ] || keytool -genkeypair -keystore "$key" -storepass searchgone -alias app -dname CN=SearchGone \
    -keyalg RSA -keysize 2048 -validity 10000
apksigner sign --ks "$key" --ks-pass pass:searchgone --out "$out" "$tmp/aligned.apk"
