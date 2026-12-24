#!/bin/bash
# 45-06이 읽는 기록(golden/kmp-pitfalls.txt)을 다시 만든다. 모듈을 고쳤으면 실행한다.
set -uo pipefail
cd "$(dirname "$0")"

record() {
    echo "## $1"
    ../../gradlew -p . "$1" --console=plain -q </dev/null 2>&1 | grep "^e: " | sed "s|file://.*/broken/||"
    [ "${PIPESTATUS[0]}" = 0 ] && echo "컴파일됨"
}

{
    record :many-expects:compileKotlinJvm
    record :many-expects:compileKotlinJs
    record :io-in-common:compileKotlinJvm
    record :io-in-common:compileKotlinJs
} > ../../golden/kmp-pitfalls.txt
