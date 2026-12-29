#!/bin/bash
# 대본마다 초기 데이터로 되돌린 뒤 두 세션을 실행해요
cd "$(dirname "$0")"
for f in "${@:-t3 t3_wrong t3_index t7 mvcc levels skew deadlock}"; do for n in $f; do
  docker exec -i cs-pg psql -X -q -U postgres -d lab < schema.sql 2>/dev/null
  python3 play.py $n.txt > $n.out 2>&1; done; done
