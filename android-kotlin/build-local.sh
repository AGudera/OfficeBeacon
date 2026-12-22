#!/usr/bin/env bash
# Build the Android migration candidate with Rust, Kotlin and Android SDK tools.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:?}" "${BUILD_TOOLS:?}" "${NDK_LLVM:?}" "${KOTLIN_COMPILER_CP:?}" "${KOTLIN_STDLIB:?}" "${COROUTINES_JAR:?}" "${JNA_AAR:?}" "${SIGNING_KEYSTORE:?}" "${SIGNING_ALIAS:?}" "${SIGNING_STOREPASS:?}" "${SIGNING_KEYPASS:?}"
# All paths must be absolute. No signing material is stored here.
work="$PWD/build/local"
mkdir -p "$work"
(cd ../core && ./build-bindings.sh &&
 CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$NDK_LLVM/bin/aarch64-linux-android31-clang" \
 CC_aarch64_linux_android="$NDK_LLVM/bin/aarch64-linux-android31-clang" \
 AR_aarch64_linux_android="$NDK_LLVM/bin/llvm-ar" CARGO_PROFILE_RELEASE_STRIP=true \
 cargo rustc --locked --target aarch64-linux-android --release --lib -- -C link-arg=-Wl,-z,max-page-size=16384)
rm -rf "$work";mkdir -p "$work/dex"
unzip -p "$JNA_AAR" classes.jar > "$work/jna.jar"
java -cp "$KOTLIN_COMPILER_CP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
 -no-stdlib -no-reflect -jvm-target 1.8 \
 -classpath "$ANDROID_JAR:$KOTLIN_STDLIB:$COROUTINES_JAR:$work/jna.jar" \
 -d "$work/app.jar" $(find app/src/main/kotlin ../android/migration-kotlin/src/main/kotlin ../core/target/generated/kotlin -name '*.kt')
"$BUILD_TOOLS/aapt2" compile --dir app/src/main/res -o "$work/res.zip"
"$BUILD_TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest app/src/main/AndroidManifest.xml -o "$work/base.apk" "$work/res.zip"
"$BUILD_TOOLS/d8" --min-api 31 --lib "$ANDROID_JAR" --output "$work/dex" "$work/app.jar" "$KOTLIN_STDLIB" "$COROUTINES_JAR" "$work/jna.jar"
mkdir -p "$work/dex/lib/arm64-v8a"
cp ../core/target/aarch64-linux-android/release/libofficebeacon_core.so "$work/dex/lib/arm64-v8a/"
unzip -p "$JNA_AAR" jni/arm64-v8a/libjnidispatch.so > "$work/dex/lib/arm64-v8a/libjnidispatch.so"
test -s "$work/dex/lib/arm64-v8a/libjnidispatch.so"
(cd "$work/dex" && zip -q -r ../base.apk classes*.dex lib)
"$BUILD_TOOLS/zipalign" -f -p 4 "$work/base.apk" "$work/aligned.apk"
"$BUILD_TOOLS/apksigner" sign --ks "$SIGNING_KEYSTORE" --ks-pass env:SIGNING_STOREPASS --key-pass env:SIGNING_KEYPASS --ks-key-alias "$SIGNING_ALIAS" --out "$work/OfficeBeacon-0.1.4-dev.apk" "$work/aligned.apk"
"$BUILD_TOOLS/apksigner" verify --verbose --print-certs "$work/OfficeBeacon-0.1.4-dev.apk"
"$BUILD_TOOLS/aapt" dump badging "$work/OfficeBeacon-0.1.4-dev.apk"
