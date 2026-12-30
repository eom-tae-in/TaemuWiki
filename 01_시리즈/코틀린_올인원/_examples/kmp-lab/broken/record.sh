#!/bin/bash
# 시각화 V30과 노트가 읽는 오류 기록(golden/kmp-errors.txt)을 다시 만든다. 모듈을 고쳤으면 실행한다.
set -uo pipefail
cd "$(dirname "$0")"

record() {
    echo "## $1"
    ../../gradlew -p . "$1" --console=plain -q </dev/null 2>&1 | sed -n '/^e: /,/^FAILURE/p' | sed "s|file://.*/broken/||; /^FAILURE/d; /^$/d"
    [ "${PIPESTATUS[0]}" = 0 ] && echo "컴파일됨"
}

{
    record :no-actual:compileKotlinJvm
    record :no-actual:compileKotlinJs
    record :wrong-shape:compileKotlinJvm
    record :java-in-common:compileKotlinJvm
    record :java-in-common:compileCommonMainKotlinMetadata
    record :java-in-common:compileKotlinJs
} > ../../golden/kmp-errors.txt
