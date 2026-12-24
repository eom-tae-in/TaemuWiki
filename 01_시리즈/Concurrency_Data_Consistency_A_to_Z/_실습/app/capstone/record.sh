#!/bin/bash
# 37~39장의 실험을 실행하고 결과를 _실습/기록/app/에 남겨요. 먼저 _실습에서 docker compose --profile events up -d
#   ./capstone/record.sh             모두      ./capstone/record.sh EveryCrash     하나만
cd "$(dirname "$0")/.."; export LC_ALL=${LC_ALL:-C.UTF-8}; mkdir -p ../기록/app
for p in ${1:-EveryCrash Night LightsKt BadDay MapTakesAll Seats CouponsKt Transfer Answers10}; do
  if ./gradlew -q --console=plain :capstone:go -Pmain=$p > /tmp/capstone-$p.txt 2>/tmp/capstone-$p.err; then
    cp /tmp/capstone-$p.txt ../기록/app/capstone-$p.txt; echo "통과 $p"
  else echo "실패 $p"; cat /tmp/capstone-$p.txt; grep -v 'Picked up' /tmp/capstone-$p.err | head -14; fi
done
