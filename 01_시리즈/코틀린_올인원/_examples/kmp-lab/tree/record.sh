#!/bin/bash
# 시각화 V29가 읽는 기록(golden/kmp-source-sets.txt)을 다시 만든다. 타깃을 고쳤으면 실행한다.
set -euo pipefail
cd "$(dirname "$0")"
../../gradlew -p . sourceSetTree --console=plain -q </dev/null > ../../golden/kmp-source-sets.txt
