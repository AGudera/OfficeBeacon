#!/usr/bin/env bash
# Host build; generated bindings are platform-neutral, native libraries are not.
set -euo pipefail
cd "$(dirname "$0")"
cargo build --locked --features bindgen
case "$(uname -s)" in
  Linux) lib=target/debug/libofficebeacon_core.so ;;
  Darwin) lib=target/debug/libofficebeacon_core.dylib ;;
  *) echo "Use a Linux or macOS build host" >&2; exit 1 ;;
esac
out="$PWD/target/generated"
mkdir -p "$out/kotlin" "$out/swift"
target/debug/officebeacon-bindgen generate --library "$lib" --language kotlin --no-format --config uniffi.toml --out-dir "$out/kotlin"
target/debug/officebeacon-bindgen generate --library "$lib" --language swift --no-format --config uniffi.toml --out-dir "$out/swift"
printf 'Generated bindings: %s\n' "$out"
