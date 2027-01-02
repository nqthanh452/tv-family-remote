#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to Android SDK}"
: "${ZXING_JAR:?Set ZXING_JAR to ZXing Core 3.5.3 jar}"
: "${WEBSOCKET_JAR:?Set WEBSOCKET_JAR to Java-WebSocket 1.5.7 jar}"
: "${SLF4J_JAR:?Set SLF4J_JAR to slf4j-api 2.0.6 jar}"
: "${SIGNING_KEYSTORE:?Set SIGNING_KEYSTORE to your local debug test keystore}"
: "${SIGNING_STOREPASS:?Set SIGNING_STOREPASS}"; : "${SIGNING_ALIAS:?Set SIGNING_ALIAS}"; : "${SIGNING_KEYPASS:?Set SIGNING_KEYPASS}"
BT="${ANDROID_BUILD_TOOLS:-$ANDROID_HOME/build-tools/34.0.0}"
PLATFORM="$ANDROID_HOME/platforms/android-34/android.jar"
OUT="$(pwd)/build/local"; mkdir -p "$OUT/classes" "$OUT/dex"
# No device credentials are packed into the APK; provision TLS PKCS12 separately into app-private files.
"$BT/aapt2" link -o "$OUT/unsigned-res.apk" -I "$PLATFORM" --manifest app/src/main/AndroidManifest.xml -A ../docs --debug-mode
javac -encoding UTF-8 --release 8 -cp "$PLATFORM:$ZXING_JAR:$WEBSOCKET_JAR:$SLF4J_JAR" -d "$OUT/classes" app/src/main/java/vn/familytv/remote/*.java
jar cf "$OUT/classes.jar" -C "$OUT/classes" .
"$BT/d8" --lib "$PLATFORM" --min-api 26 --output "$OUT/dex" "$OUT/classes.jar" "$ZXING_JAR" "$WEBSOCKET_JAR" "$SLF4J_JAR"
cp "$OUT/unsigned-res.apk" "$OUT/unaligned.apk"
(cd "$OUT/dex"; zip -q "$OUT/unaligned.apk" classes*.dex)
"$BT/zipalign" -f -p 4 "$OUT/unaligned.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign --ks "$SIGNING_KEYSTORE" --ks-pass env:SIGNING_STOREPASS --ks-key-alias "$SIGNING_ALIAS" --key-pass env:SIGNING_KEYPASS --out "$OUT/TV-Family-Receiver.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify --verbose "$OUT/TV-Family-Receiver.apk"
"$BT/aapt2" dump badging "$OUT/TV-Family-Receiver.apk" | head -8
ls -lh "$OUT/TV-Family-Receiver.apk"
