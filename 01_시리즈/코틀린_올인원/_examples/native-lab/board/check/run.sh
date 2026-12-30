#!/bin/sh
# 화면 없이 main.swift만 맥에서 돌려 본다. 실행: board/check/run.sh
set -e
cd "$(dirname "$0")/.."
export DEVELOPER_DIR="${DEVELOPER_DIR:-/Applications/Xcode.app/Contents/Developer}"
out="$PWD/build/check"
xcodebuild -project iosApp/CafeApp.xcodeproj -target CafeApp -configuration Debug -sdk macosx ARCHS=arm64 \
    CODE_SIGNING_ALLOWED=NO SYMROOT="$out" OBJROOT="$out/objects" build -quiet
products="$out/Debug"
set -- -I "$products"
for map in "$products"/*/module.modulemap; do set -- "$@" -Xcc "-fmodule-map-file=$map"; done
xcrun swiftc -swift-version 6 -target arm64-apple-macos15 "$@" check/main.swift "$products/libCafe.a" -lc++ -o "$out/check"
"$out/check"
