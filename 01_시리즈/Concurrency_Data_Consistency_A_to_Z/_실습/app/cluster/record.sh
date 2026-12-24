#!/bin/bash
# 7부의 여러 서버 실험을 실행하고 결과를 _실습/기록/app/에 남겨요. 먼저 _실습에서 docker compose --profile cluster up -d
#   ./cluster/record.sh             모두      ./cluster/record.sh TwoServers     하나만
cd "$(dirname "$0")/.."; export LC_ALL=${LC_ALL:-C.UTF-8}; mkdir -p ../기록/app
for p in ${1:-TwoServers FrozenServer ReadReplica WrongRelease ShortLease LockOrNot Fencing TokenCases WhoseClock FeeTable Charging LateCharge ThreePods SlowTick SkipLocked Answers7}; do
  if ./gradlew -q --console=plain :cluster:go -Pmain=$p > /tmp/clusterj-$p.txt 2>/tmp/clusterj-$p.err; then
    cp /tmp/clusterj-$p.txt ../기록/app/cluster-$p.txt; echo "통과 $p"
  else echo "실패 $p"; cat /tmp/clusterj-$p.txt; grep -v 'Picked up' /tmp/clusterj-$p.err | head -12; fi
done
