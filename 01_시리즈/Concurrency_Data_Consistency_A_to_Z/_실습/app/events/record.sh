#!/bin/bash
# 8부의 메시지와 캐시 실험을 실행하고 결과를 _실습/기록/app/에 남겨요. 먼저 _실습에서 docker compose --profile events up -d
#   ./events/record.sh             모두      ./events/record.sh PublishWhen     하나만
cd "$(dirname "$0")/.."; export LC_ALL=${LC_ALL:-C.UTF-8}; mkdir -p ../기록/app
for p in ${1:-PublishWhen RelayCrash TwoRelays LateRow Deliveries Reconcile CrashPoints NotOnce KafkaTx KeyOrder SlowConsumer SpringListener Versions MissingEight Poison StaleCache LostNotice Stampede StaleButSafe Answers8}; do
  if ./gradlew -q --console=plain :events:go -Pmain=$p > /tmp/events-$p.txt 2>/tmp/events-$p.err; then
    cp /tmp/events-$p.txt ../기록/app/events-$p.txt; echo "통과 $p"
  else echo "실패 $p"; cat /tmp/events-$p.txt; grep -v 'Picked up' /tmp/events-$p.err | head -14; fi
done
