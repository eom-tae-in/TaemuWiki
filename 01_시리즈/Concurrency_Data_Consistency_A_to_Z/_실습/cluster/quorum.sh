#!/bin/bash
# 24장: 세 대 가운데 한 대를 네트워크에서 떼어 놓고, 양쪽에 쓰고 읽어 봐요. 실습 컨테이너만 건드려요.
#   먼저: docker compose --profile cluster up -d      실행: ./cluster/record.sh quorum
NET=concurrency-lab_default
node() { echo concurrency-lab-etcd$1-1; }
# #region ask
ctl() { docker exec "$(node $1)" etcdctl --command-timeout=2s "${@:2}" \
          2>/dev/null || echo "실패"; }
put() { ctl $1 put gate "$2"; }
get() { ctl $1 get gate --print-value-only --consistency=$2; }
# #endregion
back() { docker network connect --alias etcd3 $NET "$(node 3)" 2>/dev/null; docker unpause "$(node 2)" "$(node 3)" >/dev/null 2>&1; }
trap back EXIT
echo "셋이 이어져 있을 때"
echo "  첫째에 '열림' 쓰기: $(put 1 열림)"
echo "  셋째에서 읽기: $(get 3 l)"
docker network disconnect $NET "$(node 3)"; sleep 4
echo "셋째만 떨어졌을 때"
echo "  첫째에 '닫힘' 쓰기(과반 쪽): $(put 1 닫힘)"
echo "  셋째에 쓰기(혼자): $(put 3 열림)"
echo "  셋째에서 최신 값 읽기: $(get 3 l)"
echo "  셋째에서 가진 값 그냥 읽기: $(get 3 s)"
back; sleep 5
echo "다시 이어졌을 때"
echo "  셋째에서 읽기: $(get 3 l)"
docker pause "$(node 2)" "$(node 3)" >/dev/null; sleep 4
echo "둘이 멈췄을 때"
echo "  첫째에 쓰기: $(put 1 열림)"
