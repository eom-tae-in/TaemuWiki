#!/bin/bash
# 36장의 설계 비교를 실행하고 결과를 _실습/기록/app/에 남겨요. 먼저 _실습에서 docker compose up -d
#   ./design/record.sh             모두      ./design/record.sh OneOrTwo     하나만
cd "$(dirname "$0")/.."; export LC_ALL=${LC_ALL:-C.UTF-8}; mkdir -p ../기록/app
for p in ${1:-OneOrTwo AdminSql WithoutOne}; do
  if ./gradlew -q --console=plain :design:go -Pmain=$p > /tmp/design-$p.txt 2>/tmp/design-$p.err; then
    cp /tmp/design-$p.txt ../기록/app/design-$p.txt; echo "통과 $p"
  else echo "실패 $p"; cat /tmp/design-$p.txt; grep -v 'Picked up' /tmp/design-$p.err | head -14; fi
done
