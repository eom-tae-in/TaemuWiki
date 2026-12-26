#!/usr/bin/env bash
# 채우고 합치고 검사한 뒤, 고칠 것만 보여 줘요. bash _설계문서/도구/chk.sh [부 번호]
cd "$(dirname "$0")/../.." || exit 2
[ -z "$1" ] || python3 _설계문서/도구/tidy.py "$1"
python3 _설계문서/도구/tables.py check || exit 1      # 부록의 표가 실습 파일과 같은가
python3 _설계문서/도구/adr.py || exit 1               # 결정문의 칸과 증거
python3 _설계문서/도구/road.py > /dev/null || exit 1  # 로드맵의 목차, 실습과 관련 장
python3 _설계문서/도구/tail.py > /dev/null || exit 1  # 검증 기록의 상태표와 출처
python3 -I _설계문서/as_book.py all 2>&1 | grep -v -E '없는 식별자 \[\[|^  AS|^아직|All_in_One: (표|코드)'
