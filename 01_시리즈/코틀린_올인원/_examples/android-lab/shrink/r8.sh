#!/bin/bash
# 사용: ./r8.sh <JDK 17 폴더> <build-tools 폴더> <kotlin-stdlib.jar> <규칙 파일>
# 먼저 ../../gradlew -p .. :shrink:classes 로 컴파일한다.
set -e
jdk=$1 tools=$2 stdlib=$3 rules=$4
here=$(cd "$(dirname "$0")" && pwd)
out="$here/build/shrunk.jar"
"$jdk/bin/java" -cp "$tools/lib/d8.jar" com.android.tools.r8.R8 --release --classfile \
    --lib "$jdk" --output "$out" --pg-conf "$rules" \
    "$here"/build/classes/kotlin/main/cafe/*.class "$stdlib"
unzip -l "$out" | grep 'class$'
"$jdk/bin/java" -cp "$out" cafe.ShopKt Discount
