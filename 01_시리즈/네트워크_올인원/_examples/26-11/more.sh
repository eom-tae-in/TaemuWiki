# 26-11에서 더 쓰는 짧은 이름들.  cd _examples/26-11 && . ./more.sh && ride_up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-01/lib.sh"
W=/ex/26-11
# ride_up    클러스터를 켜고, 스프링 앱의 이미지를 두 노드에 넣고, 앱 셋을 올려요
ride_up() { local n; up; docker build -q -t ride:1 "$Q/../26-11/app" > /dev/null; docker save ride:1 -o /tmp/ride.tar
  for n in 1 2; do docker exec -i "net26-node$n-1" ctr -n k8s.io images import - < /tmp/ride.tar > /dev/null & done; wait
  k apply -f $W/ride.yaml > /dev/null; settle; }
# settle    앱이 정말 답할 때까지 기다려요
settle() { k rollout status deploy/ride --timeout=100s > /dev/null; until load 1 20 | grep -qv 실패 && [ -z "$(load 1 20 | sed -n 2p)" ]; do :; done; }
load() { k exec -i pay -- python3 - ride "$@" < "$Q/../26-11/load.py"; }      # load 초 초당_건수 [keep]
# with ready.yaml    그 설정을 더해요. 앞 실험에서 실패한 연결의 기록이 노드에 2분쯤 남아 다음 결과를 흐려서, 그 기록을 지워요
with() { k patch deploy ride --patch-file "$W/$1" > /dev/null; settle; forget; }
forget() { node 1 conntrack -D -p tcp -s "$(ip_of pay)" > /dev/null 2>&1; }
# stale    노드 1의 연결 추적에 남은 정산의 연결을, 받는 Pod이 살아 있는지로 나눠 세요
stale() { local live; live=$(k get pods -l app=ride -o jsonpath='{.items[*].status.podIP}'); node 1 conntrack -L -p tcp -s "$(ip_of pay)" --dport 80 2> /dev/null |
  awk -v live=" $live " '{n = 0; for (i = 1; i <= NF; i++) if ($i ~ /^src=/ && ++n == 2) ip = substr($i, 5); print $4, (index(live, " " ip " ") ? "살아 있는 Pod" : "없어진 Pod")}' | sort | uniq -c; }
# put hasty.yaml    기다리지 않고 더하기만 해요.  who    앱마다 준비됐는지와 다시 켠 횟수
put() { k patch deploy ride --patch-file "$W/$1" > /dev/null; }
who() { k get pods -l app=ride; }
# deploy 초 [keep]    초당 100번씩 부르는 동안 새 판으로 바꿔요. 걸린 시간과 실패를 봐요
deploy() { load "$1" 100 ${2:-} & local l=$! t; sleep 2; t=$(date +%s.%N); k rollout restart deploy/ride > /dev/null; k rollout status deploy/ride > /dev/null; printf '교체에 걸린 시간 %.0f초\n' "$(echo "$(date +%s.%N) - $t" | bc)"; wait $l; }
