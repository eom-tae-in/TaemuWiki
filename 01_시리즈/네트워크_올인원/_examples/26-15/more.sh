# 26-15에서 쓰는 짧은 이름들.  cd _examples/26-15 && . ./more.sh && trip_up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-13/more.sh"; . "$Q/../20-12/trip.sh"
export COMPOSE_FILE="$Q/../20-12/compose.yaml:$Q/../26-15/edge.yaml"; T='Authorization: Bearer mina-7f3a'; NAMES='172.28.89.50 로드밸런서'
# trip_up    클러스터를 켜고 게이트웨이와 앱을 올린 뒤, 앞쪽의 여섯 자리를 켜요
trip_up() { docker compose down > /dev/null 2>&1; (cd "$Q/../20-12" && certs); up /ex/26-15/trip.yaml; docker compose up -d 2> /dev/null; until ask -o /dev/null -H "$T" 2> /dev/null | grep -q '상태 200'; do sleep 1; done; }
trip_down() { docker compose down 2> /dev/null; down; }
# logs 3s    네 곳의 기록에서 마지막 요청들을 모아요
logs() { sleep 0.5; { docker compose logs --no-log-prefix --since "${1:-3s}" cdn-nginx lb-nginx 2>&1; k logs -l app=gw --since "${1:-3s}"; k logs -l app=bikes --since "${1:-3s}"; } | grep -E '^(cdn|lb|gw|app) ' | grep -v '  probe  '; }
# afresh    문들이 쥐고 있는 뒤쪽 연결을 놓게 해요. 다음 요청이 처음부터 새로 맺어요
afresh() { docker compose exec -T lb-nginx nginx -s reload 2> /dev/null; k exec deploy/gw -- nginx -s reload 2> /dev/null; sleep 1; }
# whose    게이트웨이가 적은 마지막 오류
whose() { k logs -l app=gw --since "${1:-10s}" 2>&1 | grep -o 'upstream.*while [a-z ]*' | sort | uniq -c; }
# wall on|off    노드 사이의 봉투를 막거나 열어요
wall() { local n a=-I; [ "$1" = off ] && a=-D; for n in 1 2; do node $n iptables $a INPUT -p udp --dport 8472 -j DROP; done 2> /dev/null; }
# freeze / thaw    앱 둘을 멈춰 세우고, 다시 움직이게 해요
each_app() { local p; for p in $(k get pods -l app=bikes -o jsonpath='{.items[*].metadata.name}'); do node 2 kill "$1" "$(docker exec net26-node2-1 crictl inspect -o go-template --template '{{.info.pid}}' "$(docker exec net26-node2-1 crictl ps -q --label "io.kubernetes.pod.name=$p" | head -1)")"; done; }
freeze() { each_app -STOP; }
thaw() { each_app -CONT; }
