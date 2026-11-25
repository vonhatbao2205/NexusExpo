#!/usr/bin/env bash
set -euo pipefail

root=$(cd "$(dirname "$0")/.." && pwd)
: "${ANDROID_NDK_HOME:?Run inside the project dev shell with the Android NDK installed}"
cd "$root/rust/nexus-core"
module_src="$root/core/routing/src/main"
export RUSTUP_TOOLCHAIN=stable
rustup target add aarch64-linux-android x86_64-linux-android
staging=$(mktemp -d)
trap 'rm -rf "$staging"' EXIT

cargo ndk -t arm64-v8a -t x86_64 --platform 26 -o "$staging/jniLibs" build --locked --release --lib
# Release stripping removes the metadata bindgen reads. Generate from the same crate on the host.
cargo build --locked --lib --target-dir target
cargo run --locked --features bindgen --bin uniffi-bindgen -- generate \
    --library target/debug/libnexus_core.so --language kotlin --no-format --out-dir "$staging/java"
for abi in arm64-v8a x86_64; do
    install -Dm644 "$staging/jniLibs/$abi/libnexus_core.so" "$module_src/jniLibs/$abi/libnexus_core.so"
done
binding=uniffi/nexus_core/nexus_core.kt
install -Dm644 "$staging/java/$binding" "$module_src/java/$binding"
