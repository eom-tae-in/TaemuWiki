#!/bin/bash
# 7부의 실험을 실행하고 결과를 _실습/기록/app/에 남겨요. 먼저 _실습에서 docker compose --profile cluster up -d
#   ./cluster/record.sh             모두      ./cluster/record.sh quorum     하나만
cd "$(dirname "$0")/.."; export LC_ALL=${LC_ALL:-C.UTF-8}; mkdir -p 기록/app
for p in ${1:-quorum failover}; do
  if ./cluster/$p.sh > /tmp/cluster-$p.txt 2>/tmp/cluster-$p.err; then cp /tmp/cluster-$p.txt 기록/app/cluster-$p.txt; echo "통과 $p"
  else echo "실패 $p"; cat /tmp/cluster-$p.txt /tmp/cluster-$p.err; fi
done
