# 26-13에서 더 쓰는 짧은 이름들.  cd _examples/26-13 && . ./more.sh && open_up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-04/more.sh"; . "$Q/../26-10/more.sh"
# with calico    open_up은 Flannel로 켜요. with를 쓰면 Calico나 Cilium으로 같은 것을 켜요
#                Cilium은 프로그램이 연결을 맺는 순간에도 주소를 바꿔요. cgroup v1을 쓰는 컴퓨터에서는 그것이 밖의 손님에게까지 걸려서, ONLY_HOST로 노드에서만 하게 해요
with() { ONLY_HOST=${ONLY_HOST-1} "$1" /ex/26-01/bikes.yaml $W/echo.yaml; until [ "$(guest curl -s -o /dev/null -m 2 -w '%{http_code}' http://172.28.89.12:30081/)" = 200 ]; do sleep 1; done; }
# only two-a    echo의 Pod을 하나만 남겨요. 어느 Pod이 답할지 정해 두려고요
only() { k delete $(k get pods -l app=echo -o name | grep -v "/$1$") > /dev/null; sleep 2; }
# front    앱 앞에 프록시(Traefik)를 둬요
front() { k apply -f /ex/26-08/controller.yaml -f $W/front.yaml > /dev/null; k -n front rollout status deploy/traefik > /dev/null; until web 1 | grep -q 상대; do sleep 1; done; }
# pace    세 길을 번갈아 400번씩 불러 걸린 시간의 가운데 값을 견줘요
pace() { guest python3 -I /ex/26-13/pace.py 400 "앱이 있는 노드로=172.28.89.12:30081" "다른 노드로=172.28.89.11:30081" "프록시를 거쳐=172.28.89.11:30080"; }
# path 명령…    그 명령이 만든 첫 패킷(SYN)이 두 노드의 어느 카드를 지났는지 이어 적어요.   path guest curl -s http://172.28.89.11:30081/
path() { local n d; d=$(mktemp -d)
  { echo "172.28.89.100 손님"; echo "172.28.89.11 노드1"; echo "172.28.89.12 노드2"; echo "${NAMES:-}"; k get pods -A -o jsonpath='{range .items[*]}{.status.podIP}{" "}{.metadata.name}{"\n"}{end}' | grep -v 172.28 | sed -E 's/ traefik.*/ 프록시/; s/-[0-9a-z]{8,10}-[0-9a-z]{5}$//'; } > "$d/names"
  for n in 1 2; do node $n timeout 4 tcpdump -nn -l -tt -i any '(tcp[13] == 2 and (port 80 or port 8080 or port 8081 or portrange 30000-32767)) or udp port 8472' > "$d/$n" 2> /dev/null & done
  sleep 1.5; "$@" > /dev/null; wait; python3 -I "$Q/../26-13/trace.py" "$d/1" "$d/2" "$d/names"; rm -rf "$d"; }
# proxied    프록시를 거쳐 부르는 명령이에요.   path proxied
proxied() { guest curl -s --connect-to ::172.28.89.11:30080 http://api.example.com/; }
