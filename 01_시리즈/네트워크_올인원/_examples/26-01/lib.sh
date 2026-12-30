# PART 26 실습에서 함께 쓰는 짧은 이름들.  cd _examples/26-01 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
Q="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
dc() { docker compose --progress quiet -f "$Q/compose.yaml" ${MORE_COMPOSE:-} "$@"; }     # MORE_COMPOSE="-f 파일"   내 컴퓨터에만 필요한 설정이 있을 때
# up [파일...]    노드 두 대짜리 클러스터를 켜고, 적은 파일(없으면 bikes.yaml)로 앱을 올려요. 처음에는 이미지를 받느라 몇 분 걸려요
#                 CNI=파일 이 있으면 노드가 준비되기 전에 그 파일로 CNI 플러그인을 넣어요
up() { local n f; docker image inspect netlab-d:1 > /dev/null 2>&1 || docker build -q -t netlab-d:1 "$Q/../25-01" > /dev/null
  docker image inspect shop:1 > /dev/null 2>&1 || docker build -q -t shop:1 "$Q/../25-01/shop" > /dev/null
  dc down -v > /dev/null 2>&1; dc up -d
  [ -z "${CNI:-}" ] || { until k get --raw /readyz > /dev/null 2>&1; do sleep 1; done; for n in 1 2; do docker exec "net26-node$n-1" mount --make-rshared /; done; k apply --server-side -f - < "$CNI" > /dev/null; }
  until [ "$(k get nodes 2> /dev/null | grep -c ' Ready')" = 2 ]; do sleep 1
    docker ps --format '{{.Names}}' | grep -q net26-node1-1 || { echo "노드가 꺼졌어요. 까닭:"; docker logs --tail 2 net26-node1-1 2>&1 | cut -c1-300; return 1; }; done
  for n in 1 2; do docker save shop:1 | docker exec -i net26-node$n-1 ctr -n k8s.io images import - > /dev/null; done
  until k -n kube-system get pods -l k8s-app=kube-dns 2> /dev/null | grep -q 1/1; do sleep 1; done
  for f in "${@:-/ex/26-01/bikes.yaml}"; do k apply -f "$f" > /dev/null; done
  sleep 1; k wait --for=condition=Ready pod --all --timeout=300s > /dev/null; }
down() { dc down -v; }
k()     { docker exec -i net26-node1-1 kubectl "$@"; }                        # k get pods -o wide        클러스터에 물어보거나 부탁해요
node()  { docker exec -i "net26-tool$1-1" "${@:2}"; }                         # node 1 ip route           1번 노드에서 명령을 돌려요
guest() { docker exec -i net26-guest-1 "$@"; }                                # guest curl ...            클러스터 밖의 컴퓨터에서 돌려요
call()  { k exec "$1" -- wget -qO- -T "${3:-3}" "$2"; }                       # call pay http://bikes/    그 Pod 안에서 불러요
ips()   { k get pods -o wide --no-headers "$@" | awk '{printf "%-24s %-12s %s\n", $1, $6, $7}'; }      # ips -l app=bikes          Pod마다의 주소와 노드
ip_of() { k get pod "$1" -o jsonpath='{.status.podIP}'; }                     # ip_of pay
# pods 2 bikes    그 노드에 있는, 그 이름표(app)의 Pod 이름들
pods()  { k get pods -l "app=$2" --field-selector "spec.nodeName=node$1" -o jsonpath='{range .items[*]}{.metadata.name}{"\n"}{end}'; }
# in_net pay ss -ltn    도구가 없는 Pod이라도, 노드의 도구를 그 Pod의 네트워크에서 돌려요
in_net() { local n c p; n=$(k get pod "$1" -o jsonpath='{.spec.nodeName}'); n=${n#node}; c=$(docker exec "net26-node$n-1" crictl ps -q --label "io.kubernetes.pod.name=$1" | head -1)
  p=$(docker exec "net26-node$n-1" crictl inspect -o go-template --template '{{.info.pid}}' "$c"); node "$n" nsenter -n -t "$p" "${@:2}"; }
# alone http://...    2번 노드의 대여 Pod 안에서 불러요. 클러스터에 묻지 않아서, 1번 노드가 멈춰 있어도 돼요
alone() { node 2 sh -c 'exec nsenter -a -t "$(pgrep -f "python3 -u /app.py" | head -1)" wget -qO- -T 2 "$1"' sh "$1"; }
