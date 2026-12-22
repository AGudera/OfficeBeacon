#!/usr/bin/env bash
# Requires kotlinc 2.1, JNA 5.14, org.json 20240303, Rust toolchain.
# Optional ANDROID_JAR includes the Android adapter in the compilation check.
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${JNA_JAR:?}" "${JSON_JAR:?}"
: "${KOTLINC:=kotlinc}"
core="$PWD/core"
"$core/build-bindings.sh"
cp="$JNA_JAR:$JSON_JAR"
sources=(
  "$core/target/generated/kotlin/de/gudera/officebeacon/core/officebeacon_core.kt"
  "android/migration-kotlin/src/main/kotlin/de/gudera/officebeacon/migration/LegacySnapshot.kt"
  "android/migration-kotlin/src/main/kotlin/de/gudera/officebeacon/migration/KotlinTimeEngine.kt"
  "android/migration-kotlin/tests/HostSmoke.kt"
)
if [[ -n "${ANDROID_JAR:-}" ]]; then
  cp="$cp:$ANDROID_JAR"
  sources+=("android/migration-kotlin/src/main/kotlin/de/gudera/officebeacon/migration/AndroidLegacyBridge.kt")
fi
out="$core/target/officebeacon-host-smoke.jar"
"$KOTLINC" -jvm-target 1.8 -classpath "$cp" -include-runtime -d "$out" "${sources[@]}"
java -Djna.library.path="$core/target/debug" -cp "$out:$JNA_JAR:$JSON_JAR" de.gudera.officebeacon.migration.HostSmokeKt
