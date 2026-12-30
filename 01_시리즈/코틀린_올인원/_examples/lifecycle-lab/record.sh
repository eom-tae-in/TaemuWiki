#!/bin/bash
# 시각화 V31이 읽는 기록(golden/gradle-lifecycle.txt)을 다시 만든다. 빌드 파일을 고쳤으면 실행한다.
set -euo pipefail
cd "$(dirname "$0")"
rm -rf .gradle

record() {
    echo "## $1"
    ../gradlew -p . :app:pack "$2" --console=plain -q </dev/null | grep -E '^(①|②|③)'
}

{
    record first --no-configuration-cache
    record cache-stored --configuration-cache
    record cache-reused --configuration-cache
} > ../golden/gradle-lifecycle.txt
