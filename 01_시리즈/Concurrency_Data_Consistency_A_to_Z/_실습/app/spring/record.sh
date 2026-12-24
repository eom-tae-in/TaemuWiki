#!/bin/bash
# 5부의 스프링 실험을 두 DB에서 실행하고 결과를 _실습/기록/app/에 남겨요. 먼저 _실습에서 docker compose up -d mysql postgres
#   ./spring/record.sh             모두      ./spring/record.sh SelfCall     하나만
cd "$(dirname "$0")/.."; export LC_ALL=${LC_ALL:-C.UTF-8}; mkdir -p ../기록/app
for p in ${1:-SelfCall RollbackRules WhichConnection NeedTwo AsyncEdge LockThenCommit UntilResponse TwoProcesses HoldTime VersionCheck LockModes BulkUpdate WhichIsBetter ErrorNames RetryPlace Answers5}; do
  if ./gradlew -q --console=plain :spring:go -Pmain=$p > /tmp/spring-$p.txt 2>/tmp/spring-$p.err; then
    cp /tmp/spring-$p.txt ../기록/app/spring-$p.txt; echo "통과 $p"
  else echo "실패 $p"; cat /tmp/spring-$p.txt; grep -v 'Picked up' /tmp/spring-$p.err | head -12; fi
done
