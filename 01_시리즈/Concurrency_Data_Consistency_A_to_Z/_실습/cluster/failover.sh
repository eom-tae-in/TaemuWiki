#!/bin/bash
# 25장: 락을 복제하기 전에 원본이 죽으면 어떻게 되는지 봐요. 실습 컨테이너만 건드려요.
#   먼저: docker compose --profile cluster up -d      실행: ./cluster/record.sh failover
NET=concurrency-lab_default; MAIN=concurrency-lab-redis-main-1; COPY=concurrency-lab-redis-copy-1
r() { local c=$1; shift; docker exec $c redis-cli "$@" 2>/dev/null; }
back() {
  docker start $MAIN >/dev/null; docker network connect --alias redis-copy $NET $COPY 2>/dev/null; sleep 1
  r $MAIN FLUSHALL >/dev/null; r $COPY REPLICAOF redis-main 6379 >/dev/null
}
trap back EXIT
back; until r $COPY INFO replication | grep -q 'master_link_status:up'; do sleep 0.3; done
echo "평소"
echo "  A가 원본에서 락: $(r $MAIN SET lock:J1 A NX PX 60000)"
echo "  복제본이 받았나 (WAIT 1 500): $(r $MAIN WAIT 1 500)대, 복제본의 주인: $(r $COPY GET lock:J1)"
r $MAIN DEL lock:J1 >/dev/null; r $MAIN WAIT 1 500 >/dev/null
docker network disconnect $NET $COPY
echo "복제가 밀린 사이"
echo "  A가 원본에서 락: $(r $MAIN SET lock:J1 A NX PX 60000)"
docker kill $MAIN >/dev/null
echo "  원본이 죽음. 복제본이 원본이 됨: $(r $COPY REPLICAOF NO ONE)"
echo "  B가 새 원본에서 락: $(r $COPY SET lock:J1 B NX PX 60000)"
echo "  지금 락의 주인: $(r $COPY GET lock:J1). A도 자기가 주인이라고 믿어요"
