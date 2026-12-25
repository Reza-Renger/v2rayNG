#!/bin/bash
# Builds the official Psiphon client (psiphon-tunnel-core) for Android into psiphon-libs/<abi>/.
# Needs Go and NDK_HOME.
set -o errexit
set -o pipefail
set -o nounset

PSIPHON_REV="97c7eb11de4e7f5ebb3cfe7ee4c823764ca6aa21" # v2.0.44
API=24

__dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUT="$__dir/psiphon-libs"
if [[ ! -d "$NDK_HOME" ]]; then
  echo "Android NDK: NDK_HOME not found. please set env \$NDK_HOME"
  exit 1
fi
TOOLS="$NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
git init -q "$TMP"
git -C "$TMP" fetch -q --depth 1 https://github.com/Psiphon-Labs/psiphon-tunnel-core.git "$PSIPHON_REV"
git -C "$TMP" checkout -q FETCH_HEAD
cd "$TMP/ConsoleClient"

build() { # abi, GOARCH, compiler prefix
  mkdir -p "$OUT/$1"
  # Named like a library, so the installer unpacks it as an executable file.
  # -checklinkname=0 is what the upstream Android build uses for one of its dependencies.
  CGO_ENABLED=1 GOOS=android GOARCH="$2" GOARM=7 CC="$TOOLS/$3$API-clang" \
    go build -trimpath -buildmode=pie \
    -ldflags "-s -w -checklinkname=0 -extldflags=-Wl,-z,max-page-size=16384,-z,common-page-size=16384" \
    -o "$OUT/$1/libpsiphon.so" .
  ls -l "$OUT/$1/libpsiphon.so"
}

build arm64-v8a arm64 aarch64-linux-android
build armeabi-v7a arm armv7a-linux-androideabi
build x86_64 amd64 x86_64-linux-android
