#!/bin/bash
# 6부의 요청 실험을 두 DB에서 실행하고 결과를 _실습/기록/app/에 남겨요. 먼저 _실습에서 docker compose up -d mysql postgres
#   ./request/record.sh             모두      ./request/record.sh SameOrNew     하나만
cd "$(dirname "$0")/.."; export LC_ALL=${LC_ALL:-C.UTF-8}; mkdir -p ../기록/app
for p in ${1:-SameOrNew KeyScope KeyText ForgottenKey LostAck LateCommit KeyApart CrashAfterReserve LateWorker RefusedAgain Amplify Storm Wasted SlowNeighbor Answers6}; do
  if ./gradlew -q --console=plain :request:go -Pmain=$p > /tmp/request-$p.txt 2>/tmp/request-$p.err; then
    cp /tmp/request-$p.txt ../기록/app/request-$p.txt; echo "통과 $p"
  else echo "실패 $p"; cat /tmp/request-$p.txt; grep -v 'Picked up' /tmp/request-$p.err | head -12; fi
done
