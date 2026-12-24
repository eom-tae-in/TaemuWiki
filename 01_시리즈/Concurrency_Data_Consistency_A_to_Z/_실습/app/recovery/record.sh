#!/bin/bash
# 9부의 복구와 검증 실험을 실행하고 결과를 _실습/기록/app/에 남겨요. 먼저 _실습에서 docker compose --profile events up -d
#   ./recovery/record.sh             모두      ./recovery/record.sh SameTimeout     하나만
cd "$(dirname "$0")/.."; export LC_ALL=${LC_ALL:-C.UTF-8}; mkdir -p ../기록/app
for p in ${1:-SameTimeout SendTwice UnlockCases OldRelease RideSaga TwoPhase DayClose Repair RebuildWallet WhoIsRightKt TenThousand SleepOrLatch EveryOrderKt ManyInputsKt WhichTestCatches ThreeLoads WhereStuck HiddenStall HotRow RetryStorm WhoBlocks OldestWaiting Answers9}; do
  if ./gradlew -q --console=plain :recovery:go -Pmain=$p > /tmp/recovery-$p.txt 2>/tmp/recovery-$p.err; then
    cp /tmp/recovery-$p.txt ../기록/app/recovery-$p.txt; echo "통과 $p"
  else echo "실패 $p"; cat /tmp/recovery-$p.txt; grep -v 'Picked up' /tmp/recovery-$p.err | head -14; fi
done
