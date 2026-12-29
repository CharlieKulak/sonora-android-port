#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-$ANDROID_HOME/ndk/27.2.12479018}"

NDK_BIN="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
NDK_SYSROOT="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/sysroot"
NDK_CLANG_INC="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/lib/clang/18/include"

if [ ! -d "$ROOT/vendor/sonora-core" ]; then
    echo "Cloning sonora-core at pinned revision..."
    git clone --filter=blob:none https://github.com/sonorahq/sonora-core.git "$ROOT/vendor/sonora-core"
    git -C "$ROOT/vendor/sonora-core" checkout ad1bc91c4de6e159dd2fd2fbc5faf226b9d7759b
fi

echo "==> Building libsonora_core.so (aarch64-linux-android, API 26)..."
(
    cd "$ROOT/vendor/sonora-core"
    export CC_aarch64_linux_android="$NDK_BIN/aarch64-linux-android26-clang"
    export CXX_aarch64_linux_android="$NDK_BIN/aarch64-linux-android26-clang++"
    export AR_aarch64_linux_android="$NDK_BIN/llvm-ar"
    export RANLIB_aarch64_linux_android="$NDK_BIN/llvm-ranlib"
    export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$NDK_BIN/aarch64-linux-android26-clang"
    export CARGO_TARGET_AARCH64_LINUX_ANDROID_AR="$NDK_BIN/llvm-ar"
    export BINDGEN_EXTRA_CLANG_ARGS="--sysroot=$NDK_SYSROOT -isystem $NDK_CLANG_INC"
    cargo build --release --locked -p mobile --target aarch64-linux-android

    SO="$ROOT/vendor/sonora-core/target/aarch64-linux-android/release/libsonora_core.so"
    mkdir -p "$ROOT/android/app/src/main/jniLibs/arm64-v8a"
    cp "$SO" "$ROOT/android/app/src/main/jniLibs/arm64-v8a/libsonora_core.so"
    "$NDK_BIN/llvm-strip" --strip-unneeded "$ROOT/android/app/src/main/jniLibs/arm64-v8a/libsonora_core.so"

    echo "==> Generating Kotlin UniFFI bindings..."
    cargo run --locked -q -p uniffi-bindgen -- generate \
        --library "$SO" \
        --language kotlin \
        --no-format \
        --out-dir "$ROOT/android/app/src/main/java"
)

echo "==> Building signed arm64 APK..."
if [ ! -f "$ROOT/android/sonora-sideload.jks" ]; then
    echo "Generating local sideload signing keystore..."
    keytool -genkeypair -v \
        -keystore "$ROOT/android/sonora-sideload.jks" \
        -alias sonora -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass "${SONORA_KEYSTORE_PASS:-sonora-android}" \
        -keypass "${SONORA_KEY_PASS:-sonora-android}" \
        -dname "CN=Sonora Android Port, OU=Community, O=Sonora, L=Earth, ST=NA, C=US"
fi
GRADLE_BIN="${GRADLE_BIN:-gradle}"
if ! command -v "$GRADLE_BIN" >/dev/null 2>&1 && [ -x /tmp/gradle/gradle-8.11.1/bin/gradle ]; then
    GRADLE_BIN=/tmp/gradle/gradle-8.11.1/bin/gradle
fi

(
    cd "$ROOT/android"
    "$GRADLE_BIN" assembleRelease testReleaseUnitTest --no-daemon
)

cp "$ROOT/android/app/build/outputs/apk/release/app-release.apk" "$ROOT/sonora-0.55.2-arm64-v8a.apk"
echo "==> Done: $ROOT/sonora-0.55.2-arm64-v8a.apk"
