#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
BUILD_OUT="$ROOT_DIR/build"
ANDROID_SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"

# Auto-detect latest build-tools >= 30
if [[ -d "$ANDROID_SDK/build-tools" ]]; then
    BUILD_TOOLS="$(ls -d "$ANDROID_SDK"/build-tools/* 2>/dev/null | sort -V | tail -n 1)"
else
    echo "ERROR: Android build-tools not found under $ANDROID_SDK"
    exit 1
fi

# Prefer android-35, fallback to android-34 or android-33
PLATFORM_JAR=""
for api in 35 34 33; do
    if [[ -f "$ANDROID_SDK/platforms/android-$api/android.jar" ]]; then
        PLATFORM_JAR="$ANDROID_SDK/platforms/android-$api/android.jar"
        break
    fi
done
if [[ -z "$PLATFORM_JAR" ]]; then
    PLATFORM_JAR="$(ls "$ANDROID_SDK"/platforms/android-*/android.jar 2>/dev/null | sort -V | tail -n 1 || true)"
fi
if [[ -z "$PLATFORM_JAR" ]] || [[ ! -f "$PLATFORM_JAR" ]]; then
    echo "ERROR: Android platform android.jar not found under $ANDROID_SDK/platforms"
    exit 1
fi

echo "==> Using build-tools: $BUILD_TOOLS"
echo "==> Using platform:    $PLATFORM_JAR"

rm -rf "$BUILD_OUT"
mkdir -p "$BUILD_OUT/res_flat" "$BUILD_OUT/gen" "$BUILD_OUT/classes" "$BUILD_OUT/dex"

# 1. Compile Android resources
"$BUILD_TOOLS/aapt2" compile --dir "$ROOT_DIR/res" -o "$BUILD_OUT/res_flat/resources.zip"

# 2. Link resources & generate R.java + unaligned APK (minSdk 23 = Android 6.0.1)
"$BUILD_TOOLS/aapt2" link \
    -o "$BUILD_OUT/unaligned.apk" \
    -I "$PLATFORM_JAR" \
    --manifest "$ROOT_DIR/AndroidManifest.xml" \
    --java "$BUILD_OUT/gen" \
    --min-sdk-version 23 \
    --target-sdk-version 33 \
    --version-code 12 \
    --version-name "1.7.0" \
    --auto-add-overlay \
    -A "$ROOT_DIR/assets" \
    "$BUILD_OUT/res_flat/resources.zip"

# 3. Compile pure Java sources (Java 8 bytecode, UTF-8 for Thai strings)
find "$ROOT_DIR/src" "$BUILD_OUT/gen" -name "*.java" > "$BUILD_OUT/sources.txt"
javac \
    --release 8 \
    -encoding UTF-8 \
    -classpath "$PLATFORM_JAR" \
    -d "$BUILD_OUT/classes" \
    @"$BUILD_OUT/sources.txt"

# 4. Compile bytecode to DEX (min-api 23 = Android 6.0.1)
"$BUILD_TOOLS/d8" \
    --release \
    --min-api 23 \
    --lib "$PLATFORM_JAR" \
    --output "$BUILD_OUT/dex" \
    $(find "$BUILD_OUT/classes" -name "*.class")

# 5. Package classes.dex into APK (pure Java, ZERO native .so libs -> works on x86 & ARM)
(
    cd "$BUILD_OUT/dex"
    zip -q -u "$BUILD_OUT/unaligned.apk" classes.dex
)

# 6. Zipalign APK
"$BUILD_TOOLS/zipalign" -f 4 "$BUILD_OUT/unaligned.apk" "$BUILD_OUT/aligned.apk"

# 7. Sign APK with persistent keystore (from CARHOME_KEYSTORE_B64 secret if provided)
KEYSTORE="$ROOT_DIR/carhome-release.keystore"
if [[ -n "${CARHOME_KEYSTORE_B64:-}" ]]; then
    KEYSTORE="$ROOT_DIR/carhome-release.p12"
    echo "$CARHOME_KEYSTORE_B64" | base64 -d > "$KEYSTORE"
    SIGN_ALIAS_ARGS=()
else
    if [[ ! -f "$KEYSTORE" ]]; then
        keytool -genkeypair -v \
            -keystore "$KEYSTORE" \
            -alias carhome \
            -keyalg RSA -keysize 2048 -validity 10000 \
            -storepass carhome123 -keypass carhome123 \
            -dname "CN=CarHome Launcher, OU=Personal, O=DadCar, L=Bangkok, C=TH" > /dev/null 2>&1
    fi
    SIGN_ALIAS_ARGS=(--ks-key-alias carhome --key-pass pass:carhome123)
fi

FINAL_APK="$ROOT_DIR/CarHome-DadCar-v1.7.0-android6+.apk"
"$BUILD_TOOLS/apksigner" sign \
    --ks "$KEYSTORE" \
    --ks-pass pass:carhome123 \
    "${SIGN_ALIAS_ARGS[@]}" \
    --v1-signing-enabled true \
    --v2-signing-enabled true \
    --out "$FINAL_APK" \
    "$BUILD_OUT/aligned.apk"

echo "==> Verifying bundled Prompt fonts and Let's Encrypt roots..."
unzip -l "$FINAL_APK" | grep -q "assets/fonts/Prompt-Bold.ttf"
unzip -l "$FINAL_APK" | grep -q "assets/fonts/Prompt-Medium.ttf"
unzip -l "$FINAL_APK" | grep -q "assets/certs/isrgrootx1.pem"

echo "==> Verifying APK signature..."
"$BUILD_TOOLS/apksigner" verify --verbose "$FINAL_APK"

echo "==> Build complete!"
ls -lh "$FINAL_APK"
