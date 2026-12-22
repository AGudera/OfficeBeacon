#!/usr/bin/env bash
# Usage: ANDROID_JAR=/path/android.jar BUILD_TOOLS=/path/build-tools/35.0.0 ECJ=/path/ecj.jar SIGNING_KEYSTORE=/path/key.p12 SIGNING_ALIAS=alias ./build-local.sh
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:?}" "${BUILD_TOOLS:?}" "${ECJ:?}" "${SIGNING_KEYSTORE:?}" "${SIGNING_ALIAS:?}" "${SIGNING_STOREPASS:?}" "${SIGNING_KEYPASS:?}"
rm -rf build/local
mkdir -p build/local/{gen,classes,dex}
"$BUILD_TOOLS/aapt2" compile --dir app/src/main/res -o build/local/res.zip
"$BUILD_TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest app/src/main/AndroidManifest.xml --java build/local/gen -o build/local/base.apk build/local/res.zip
java -jar "$ECJ" -source 8 -target 8 -classpath "$ANDROID_JAR" -d build/local/classes $(find app/src/main/java build/local/gen -name '*.java')
"$BUILD_TOOLS/d8" --min-api 31 --lib "$ANDROID_JAR" --output build/local/dex $(find build/local/classes -name '*.class')
(cd build/local/dex && zip -q ../base.apk classes.dex)
"$BUILD_TOOLS/zipalign" -f -p 4 build/local/base.apk build/local/aligned.apk
"$BUILD_TOOLS/apksigner" sign --ks "$SIGNING_KEYSTORE" --ks-pass env:SIGNING_STOREPASS --key-pass env:SIGNING_KEYPASS --ks-key-alias "$SIGNING_ALIAS" --out build/local/OfficeBeacon.apk build/local/aligned.apk
"$BUILD_TOOLS/apksigner" verify --verbose --print-certs build/local/OfficeBeacon.apk
