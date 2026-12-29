#!/usr/bin/env bash
# Yerel kütüphaneleri derler ve çekirdeğin kaynaklarına koyar.
# Yayınlanan tek hedef Windows x64; mac dosyaları yalnızca geliştirme/test içindir.
set -euo pipefail
cd "$(dirname "$0")"; source ../env.sh
OUT=../core/src/main/resources/miip/native; DEV=../core/build/dev-natives
mkdir -p "$OUT" "$DEV"
cargo zigbuild --release --target x86_64-pc-windows-gnu
cp target/x86_64-pc-windows-gnu/release/miip.dll "$OUT/miip-win-x64.dll"
if [ "$(uname)" = Darwin ]; then
  for a in aarch64 x86_64; do
    cargo build --release --target $a-apple-darwin
    cp target/$a-apple-darwin/release/libmiip.dylib "$DEV/miip-mac-$a.dylib"
  done
fi
ls -la "$OUT" "$DEV"
