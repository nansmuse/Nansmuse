#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
TC="$HOME/workspace/vault-apk/toolchain"
export JAVA_HOME="$TC/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$TC/sdk/build-tools/34.0.0"
ANDROID_JAR="$TC/sdk/platforms/android-34/android.jar"
OUT="$PWD/build"
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/dex"
"$BT/aapt2" compile --dir app/res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/unsigned.apk" -I "$ANDROID_JAR" \
  --manifest app/AndroidManifest.xml -A app/assets "$OUT/res.zip" \
  --java "$OUT/gen" --min-sdk-version 24 --target-sdk-version 33
"$JAVA_HOME/bin/javac" -encoding UTF-8 --release 8 -cp "$ANDROID_JAR" \
  -d "$OUT/classes" $(find app/src "$OUT/gen" -name '*.java')
"$BT/d8" --lib "$ANDROID_JAR" --min-api 24 --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')
cd "$OUT/dex" && zip -q ../unsigned.apk classes.dex && cd "$OLDPWD"
if [ ! -f debug.keystore ]; then
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore debug.keystore \
    -storepass android -keypass android -alias androiddebugkey \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Affiliate,C=ID"
fi
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android \
  --key-pass pass:android --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --out Affiliate-Prompt-Studio-4.3.7.apk "$OUT/aligned.apk"
"$BT/apksigner" verify --verbose Affiliate-Prompt-Studio-4.3.7.apk
"$BT/aapt2" dump badging Affiliate-Prompt-Studio-4.3.7.apk | sed -n '1,6p'
unzip -l Affiliate-Prompt-Studio-4.3.7.apk
ls -la Affiliate-Prompt-Studio-4.3.7.apk
sha256sum Affiliate-Prompt-Studio-4.3.7.apk
