# 26-10에서 더 쓰는 짧은 이름들.  cd _examples/26-10 && . ./more.sh && open_up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-01/lib.sh"
W=/ex/26-10
# open_up    클러스터를 켜고 echo 앱을 올려요. 노드 1에 하나(one), 노드 2에 둘(two-a, two-b)이에요
open_up() { up /ex/26-01/bikes.yaml $W/echo.yaml; until [ "$(guest curl -s -o /dev/null -m 2 -w '%{http_code}' http://172.28.89.12:30081/)" = 200 ]; do sleep 1; done; }
# out 2 [횟수]    클러스터 밖의 컴퓨터가 2번 노드의 문으로 불러요. 같은 답은 묶어 세요
out() { local i; for i in $(seq "${2:-12}"); do guest curl -s -m 2 "http://172.28.89.1$1:30081/" || echo "답이 없어요 (curl $?)"; done | sort | uniq -c; }
# policy external Local [서비스 이름공간]    서비스(없으면 echo)의 트래픽 정책을 바꾸고 규칙이 적힐 때까지 기다려요
policy() { k -n "${4:-default}" patch svc "${3:-echo}" -p "{\"spec\":{\"$1TrafficPolicy\":\"$2\"}}" > /dev/null; sleep 2; }
# as_is on|off    켜면 노드 1이 다른 노드로 넘길 때 보낸 주소를 안 바꿔요. 무슨 일이 생기는지 보려는 실험용이에요
as_is() { local r="POSTROUTING -s 172.28.89.100 -d 10.42.1.0/24 -j ACCEPT"; if [ "$1" = on ]; then node 1 iptables -t nat -I $r; else node 1 iptables -t nat -D $r; fi 2> /dev/null; }
# reply    손님이 노드 1을 한 번 부르고, 처음 오간 패킷 둘의 "보낸 곳 > 받는 곳"을 봐요
reply() { guest sh -c 'timeout 3 tcpdump -nn -l -i eth0 "tcp and (port 30081 or port 8080)" 2> /dev/null & sleep 1; curl -s -o /dev/null -m 1 http://172.28.89.11:30081/; wait' |
  awk '!p && $5 == "172.28.89.11.30081:" {p = $3} p && index($0, p) && n++ < 2 {print $3, $4, $5, $7}'; }
# health    서비스가 노드마다 연 확인용 문에 물어봐요. 로드밸런서가 하는 일이에요
health() { local n p; p=$(k get svc echo -o jsonpath='{.spec.healthCheckNodePort}'); for n in 1 2; do echo "노드 $n: $(guest curl -s -i -m 2 "http://172.28.89.1$n:$p/healthz" | grep -i -E '^HTTP|Weight' | tr -d '\r' | tr '\n' ' ')"; done; }
# back    지운 앱을 되돌려요 (정책도 파일에 적힌 처음 값으로 돌아가요)
back() { k apply -f $W/echo.yaml > /dev/null; k wait --for=condition=Ready pod/one > /dev/null; sleep 1; }
# front    앞에 프록시를 둬요.  web 1 [curl 옵션]    프록시를 거쳐 불러요
front() { k apply -f /ex/26-08/controller.yaml -f $W/front.yaml > /dev/null; k -n front rollout status deploy/traefik > /dev/null; until web 1 | grep -q one; do sleep 1; done; }
web() { guest curl -s -m 2 "${@:2}" --connect-to "::172.28.89.1$1:30080" http://api.example.com/ || echo "답이 없어요 (curl $?)"; }
# inside pay http://echo/ [횟수]    Pod 안에서 불러요
inside() { local i; for i in $(seq "${3:-12}"); do call "$1" "$2" 2 2>&1; done | sort | uniq -c; }
