#!/bin/bash
# 코루틴 프로그램을 실행하고 결과를 _실습/기록/app/에 남겨요.  예: ./kotlin/record.sh Counting
cd "$(dirname "$0")/.."; export LC_ALL=${LC_ALL:-C.UTF-8}; mkdir -p ../기록/app
for p in ${1:-Counting Family Stopping Answers11 Rent}; do
  if ./gradlew -q --console=plain :kotlin:lab -Pmain=$p > /tmp/kotlin-$p.txt 2>/tmp/kotlin-$p.err; then
    cp /tmp/kotlin-$p.txt ../기록/app/kotlin-$p.txt; echo "통과 $p"
  else echo "실패 $p"; grep -v 'Picked up' /tmp/kotlin-$p.err | head -20; fi
done
