#!/usr/bin/env bash
# 채우고 합치고 검사한 뒤, 고칠 것만 보여 줘요. bash _설계문서/도구/chk.sh [부 번호]
cd "$(dirname "$0")/../.." || exit 2
[ -z "$1" ] || python3 _설계문서/도구/tidy.py "$1"
python3 -I _설계문서/sa_book.py all 2>&1 | grep -v -E '없는 식별자 \[\[|^  SA|^아직|All_in_One: (표|코드)'
