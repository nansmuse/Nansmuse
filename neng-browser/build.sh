#!/bin/bash
# Build Neng Browser APK (multi-akun, profil WebView misah) tanpa Gradle.
# Toolchain dipinjam ti vault-apk (JDK 17 + build-tools 34).
set -euo pipefail
cd "$(dirname "$0")"
TOOLCHAIN="$PWD/../vault-apk/toolchain"
export JAVA_HOME="$TOOLCHAIN/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$TOOLCHAIN/sdk/build-tools/34.0.0"
ANDROID_JAR="$TOOLCHAIN/sdk/platforms/android-34/android.jar"
OUT="$PWD/build"
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/gen"

"$BT/aapt2" compile --dir app/res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/browser-unsigned.apk" -I "$ANDROID_JAR" \
  --manifest app/AndroidManifest.xml "$OUT/res.zip" \
  --java "$OUT/gen" --min-sdk-version 28 --target-sdk-version 34

"$JAVA_HOME/bin/javac" -encoding UTF-8 --release 8 -cp "$ANDROID_JAR" \
  -d "$OUT/classes" $(find app/src "$OUT/gen" -name '*.java')

"$BT/d8" --lib "$ANDROID_JAR" --min-api 28 --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')

cd "$OUT/dex" && zip -q ../browser-unsigned.apk classes.dex && cd "$OLDPWD"

if [ ! -f debug.keystore ]; then
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore debug.keystore \
    -storepass android -keypass android -alias androiddebugkey \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=NengBrowser,C=ID"
fi

"$BT/zipalign" -f 4 "$OUT/browser-unsigned.apk" "$OUT/browser-aligned.apk"
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android \
  --key-pass pass:android --out NengBrowser-1.3.0.apk "$OUT/browser-aligned.apk"
"$BT/apksigner" verify --verbose NengBrowser-1.3.0.apk
"$BT/aapt2" dump badging NengBrowser-1.3.0.apk | head -5 || true
ls -la NengBrowser-1.3.0.apk
sha256sum NengBrowser-1.3.0.apk
